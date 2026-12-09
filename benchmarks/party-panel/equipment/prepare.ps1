param(
    [string]$Repository = (Join-Path $PSScriptRoot '..\..\..'),
    [string]$ClasspathFile,
    [string]$Jdk = $env:JAVA_HOME
)
$ErrorActionPreference = 'Stop'
$Repository = (Resolve-Path $Repository).Path
$build = Join-Path $PSScriptRoot 'build'
New-Item -Type Directory -Path $build -Force | Out-Null
if (!$ClasspathFile) { $ClasspathFile = Join-Path $Repository 'build/party-panel-benchmark-classpath.txt' }
$runtimeJars = @(Get-Content -LiteralPath $ClasspathFile)
$lombok = $runtimeJars | Where-Object { $_ -like '*lombok-1.18.20.jar' } | Select-Object -First 1
$runtime = ($runtimeJars -join ';')
function Write-JavaArgs($destination, $arguments) {
    $arguments | ForEach-Object { '"' + $_.Replace('\','/') + '"' } | Set-Content -Encoding utf8NoBOM -LiteralPath $destination
}
foreach ($ref in 'a304a21','4b15980') {
    $revision = Join-Path $build $ref
    $classes = Join-Path $revision 'classes'
    New-Item -ItemType Directory -Path $classes -Force | Out-Null
    $archive = Join-Path $revision 'src.zip'
    & git -C $Repository archive --format=zip --output=$archive $ref src/main
    if ($LASTEXITCODE) {throw "Cannot export $ref"}
    Expand-Archive -LiteralPath $archive -DestinationPath $revision -Force
    $sources = Get-ChildItem (Join-Path $revision 'src/main/java') -Filter '*.java' -Recurse | Sort-Object FullName | Select-Object -ExpandProperty FullName
    $compile = Join-Path $revision 'javac.args'
    Write-JavaArgs $compile (@('-encoding','UTF-8','-source','8','-target','8','-cp',"$runtime;$lombok",'-processorpath',$lombok,'-d',$classes) + $sources)
    & (Join-Path $Jdk 'bin/javac.exe') "@$compile"
    if ($LASTEXITCODE) {throw "Failed to compile $ref"}
    Copy-Item (Join-Path $revision 'src/main/resources/*') $classes -Recurse -Force
    $harness = Join-Path $build 'harness'
    New-Item -ItemType Directory -Path $harness -Force | Out-Null
    Write-JavaArgs (Join-Path $revision 'run.args') @('-Djava.awt.headless=true',"-Dlogback.configurationFile=$(Join-Path $PSScriptRoot '../tabs/logback.xml')",'-Xms512m','-Xmx512m','-XX:+UseG1GC','-cp',"$harness;$classes;$runtime",'EquipmentBenchmark',$ref)
}
$compileHarness=Join-Path $build 'harness.args'
Write-JavaArgs $compileHarness @('-encoding','UTF-8','-proc:none','-cp',"$build/4b15980/classes;$runtime",'-d',$harness,(Join-Path $PSScriptRoot 'EquipmentBenchmark.java'),(Join-Path $PSScriptRoot 'EquipmentSmoke.java'))
& (Join-Path $Jdk 'bin/javac.exe') "@$compileHarness"
if ($LASTEXITCODE) {throw 'Failed to compile shared harness'}
Write-JavaArgs (Join-Path $build 'smoke.args') @('-Djava.awt.headless=true',"-Dlogback.configurationFile=$(Join-Path $PSScriptRoot '../tabs/logback.xml')",'-cp',"$harness;$build/4b15980/classes;$runtime",'EquipmentSmoke')
