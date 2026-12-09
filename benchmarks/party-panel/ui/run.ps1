param(
    [string] $Repository = (Join-Path $PSScriptRoot '..\..\..'),
    [string] $DependencyCache = (Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'),
    [string] $ClasspathFile,
    [int] $Forks = 6,
    [int] $Warmup = 6000,
    [int] $Updates = 12000,
    [string] $PairBase,
    [string] $PairHead,
    [switch] $CheckOnly,
    [string] $Output = (Join-Path $PSScriptRoot 'raw.csv')
)
$ErrorActionPreference = 'Stop'
if ($Forks -lt 1 -or $Warmup -lt 1 -or $Updates -lt 1) { throw 'Run counts must be positive.' }
$revisions = [ordered]@{
    '056b0cf' = '056b0cf7d9d8b338f9b7cb5efc15a1e4606962df'
    'e08da8e' = 'e08da8eb0bcc8eee32e5a6680fa8029ae7435079'
    'b826793' = 'b8267932b1d53bf35f8901b6949f2ebe8134c4ea'
}
$orders = @(
    '056b0cf,e08da8e,b826793', 'e08da8e,b826793,056b0cf', 'b826793,056b0cf,e08da8e',
    'b826793,e08da8e,056b0cf', '056b0cf,b826793,e08da8e', 'e08da8e,056b0cf,b826793'
)
$baseRevision = '056b0cf'
if ($PairBase -or $PairHead) {
    if (-not ($PairBase -and $PairHead)) { throw 'Supply both -PairBase and -PairHead.' }
    $before = git -C $Repository rev-parse --verify "$PairBase^{commit}"
    if ($LASTEXITCODE -ne 0) { throw "Missing base $PairBase" }
    $after = git -C $Repository rev-parse --verify "$PairHead^{commit}"
    if ($LASTEXITCODE -ne 0) { throw "Missing head $PairHead" }
    $baseRevision = $before.Substring(0, 7)
    $headRevision = $after.Substring(0, 7)
    $revisions = [ordered]@{ $baseRevision = $before; $headRevision = $after }
    $orders = @("$baseRevision,$headRevision", "$headRevision,$baseRevision")
}
$compiled = @{}
$runDir = Join-Path ([System.IO.Path]::GetTempPath()) ('party-panel-ui-bench-' + [Guid]::NewGuid())
$null = New-Item -ItemType Directory -Path $runDir
$logConfig = Join-Path $runDir 'logback.xml'
Set-Content -LiteralPath $logConfig -Value '<configuration><root level="OFF"/></configuration>' -Encoding utf8NoBOM
$jars = if ($ClasspathFile) {
    Get-Content -LiteralPath $ClasspathFile
} else {
    Get-Content -LiteralPath (Join-Path $PSScriptRoot 'classpath.txt') | ForEach-Object {
        $path = Join-Path $DependencyCache $_
        if (-not (Test-Path -LiteralPath $path)) { throw "Missing cached dependency: $_" }
        $path
    }
}
$lombok = $jars | Where-Object { $_ -like '*lombok-1.18.20.jar' } | Select-Object -First 1
foreach ($required in 'client-1.13.9.jar', 'runelite-api-1.13.9.jar', 'lombok-1.18.20.jar') {
    if (-not ($jars | Where-Object { (Split-Path -Leaf $_) -eq $required })) { throw "Missing cached dependency: $required" }
}
function Write-ArgumentFile($path, $arguments) {
    # Java argument files avoid the Windows command-line length limit.
    $quoted = $arguments | ForEach-Object { '"' + ([string] $_).Replace('\', '/') + '"' }
    Set-Content -LiteralPath $path -Value $quoted -Encoding utf8NoBOM
}
function Invoke-Fixture($revision, $modeArgs) {
    $javaArgs = Join-Path $runDir ('java-' + $revision + '.args')
    Write-ArgumentFile $javaArgs (@('-Xms384m', '-Xmx384m', '-XX:+UseG1GC', '-Djava.awt.headless=true', "-Dlogback.configurationFile=$logConfig",
        '-classpath', $compiled[$revision], 'thestonedturtle.partypanel.UiBenchmark', $revision) + $modeArgs)
    $out = @(& java "@$javaArgs")
    if ($LASTEXITCODE -ne 0) { throw "Benchmark failed for $revision (exit $LASTEXITCODE): $out" }
    return $out
}
foreach ($revision in $revisions.Keys) {
    $root = Join-Path $runDir $revision
    $classes = Join-Path $root 'classes'
    $null = New-Item -ItemType Directory -Path $classes -Force
    $archive = Join-Path $root 'source.zip'
    & git -C $Repository archive --format=zip -o $archive $revisions[$revision] src/main
    if ($LASTEXITCODE -ne 0) { throw "Could not export $revision" }
    Expand-Archive -LiteralPath $archive -DestinationPath $root
    $dispatch = if ($revision -eq $baseRevision) { 'UpstreamDispatch.java' } else { 'IncrementalDispatch.java' }
    $dispatchPath = Join-Path $root 'Dispatch.java'
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot $dispatch) -Destination $dispatchPath
    $classpath = (@($classes, (Join-Path $root 'src/main/resources')) + $jars) -join [IO.Path]::PathSeparator
    $compiled[$revision] = $classpath
    $sources = @(Get-ChildItem -Path (Join-Path $root 'src/main/java') -Recurse -File -Filter '*.java' | Select-Object -ExpandProperty FullName)
    $compileArgs = Join-Path $root 'javac.args'
    Write-ArgumentFile $compileArgs (@('-encoding', 'UTF-8', '-processorpath', $lombok, '-classpath', $classpath, '-d', $classes) +
        $sources + @($dispatchPath, (Join-Path $PSScriptRoot 'UiBenchmark.java')))
    & javac "@$compileArgs"
    if ($LASTEXITCODE -ne 0) { throw "Compilation failed for $revision" }
    Invoke-Fixture $revision @('check') | Write-Host
}
if ($CheckOnly) { return }
$header = 'fork,order,revision,warmup,updates,elapsed_ns,edt_cpu_ns,edt_alloc_bytes,process_gc,validation_label_adds,validation_label_removes,validation_energy_changes,warmed_sprite_ids'
Set-Content -LiteralPath $Output -Value $header -Encoding ascii
for ($fork = 1; $fork -le $Forks; $fork++) {
    $order = $orders[($fork - 1) % $orders.Count] -split ','
    for ($position = 0; $position -lt $order.Count; $position++) {
        $revision = $order[$position]
        $result = @(Invoke-Fixture $revision @("$Warmup", "$Updates") | Where-Object { $_ -like 'RESULT,*' })
        if ($result.Count -ne 1) { throw "Missing result for $revision" }
        $row = "$fork,$($position + 1)," + $result[0].Substring(7)
        Add-Content -LiteralPath $Output -Value $row -Encoding ascii
        Write-Host $row
    }
}
