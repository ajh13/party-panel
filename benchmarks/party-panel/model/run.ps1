param(
    [string] $Repository = (Join-Path $PSScriptRoot '..\..\..'),
    [string] $GradleCache = (Join-Path $env:USERPROFILE '.gradle\caches\modules-2\files-2.1'),
    [string] $ClasspathFile,
    [string[]] $Revisions = @('056b0cf', 'e08da8e', 'b826793'),
    [int] $Forks = 5,
    [int] $Warmup = 300000,
    [int] $Operations = 250000,
    [int] $Samples = 7,
    [string] $Output = (Join-Path $PSScriptRoot 'raw.csv')
)
$ErrorActionPreference = 'Stop'
if ($Warmup % 2 -ne 0 -or $Operations % 2 -ne 0) { throw 'Use even iteration counts for the checksum.' }
$Repository = (Resolve-Path $Repository).Path
$tempArea = Join-Path ([IO.Path]::GetTempPath()) ('party-model-' + [guid]::NewGuid())
[void][IO.Directory]::CreateDirectory($tempArea)
$logger = Join-Path $tempArea 'logback.xml'
[IO.File]::WriteAllText($logger, '<configuration><root level="OFF"/></configuration>')
$jars = if ($ClasspathFile) {
    Get-Content -LiteralPath $ClasspathFile
} else {
    Get-ChildItem $GradleCache -Recurse -Filter '*.jar' | Where-Object {
        $_.FullName -notmatch '[\\/]net\.runelite[\\/](client|runelite-api|jshell|injected-client)[\\/](?!1\.13\.9[\\/])' -and
        $_.FullName -notmatch '[\\/]org\.projectlombok[\\/]lombok[\\/](?!1\.18\.20[\\/])'
    } | ForEach-Object FullName
}
$lombok = $jars | Where-Object { $_ -like '*lombok-1.18.20.jar' } | Select-Object -First 1
if (!$lombok -or !($jars -like '*client-1.13.9.jar') -or !($jars -like '*javassist*.jar')) {
    throw 'Expected RuneLite 1.13.9, Lombok 1.18.20 and Javassist from the local Gradle cache.'
}
$classPaths = @{}
foreach ($revision in $revisions) {
    $dir = Join-Path $tempArea $revision
    $archive = Join-Path $tempArea ($revision + '.zip')
    git -C $Repository archive --format=zip --output=$archive $revision src/main/java src/main/resources
    if ($LASTEXITCODE) { throw "git archive failed for $revision" }
    Expand-Archive -LiteralPath $archive -DestinationPath $dir
    $classes = Join-Path $dir 'classes'
    [void][IO.Directory]::CreateDirectory($classes)
    $invocation = if ($revision -eq '056b0cf') {
        'player.updateMemberInfo(member, manager);'
    } else {
        'player.updateMemberInfo(member, manager, delta);'
    }
    $adapter = Join-Path $dir 'RevisionUpdate.java'
    [IO.File]::WriteAllText($adapter, @"
import thestonedturtle.partypanel.data.PartyPlayer;
import net.runelite.client.game.ItemManager;
import net.runelite.client.party.PartyMember;
import net.runelite.client.party.messages.PartyData;
final class RevisionUpdate {
    static void apply(PartyPlayer player, PartyMember member, ItemManager manager, PartyData delta) {
        $invocation
    }
}
"@)
    $cp = (@($classes, (Join-Path $dir 'src/main/resources')) + $jars) -join [IO.Path]::PathSeparator
    $sources = @(Get-ChildItem (Join-Path $dir 'src/main/java') -Recurse -Filter '*.java' | ForEach-Object FullName)
    javac -encoding UTF-8 -classpath $cp -processorpath $lombok -d $classes $sources $adapter (Join-Path $PSScriptRoot 'ModelEnergyBenchmark.java')
    if ($LASTEXITCODE) { throw "javac failed for $revision" }
    $classPaths[$revision] = $cp
}
$jvmArgs = @('-Xms256m', '-Xmx256m', '-XX:+UseSerialGC', '-Xbatch', '-XX:ActiveProcessorCount=2',
    '-XX:CompileCommand=dontinline,RevisionUpdate.apply', "-Dlogback.configurationFile=$logger", '-Djava.awt.headless=true')
$rows = [Collections.Generic.List[string]]::new()
$rows.Add('revision,fork,sample,operations,nanos,thread_bytes,metadata_lookups,checksum')
for ($fork = 1; $fork -le $Forks; $fork++) {
    for ($position = 0; $position -lt $revisions.Count; $position++) {
        $revision = $revisions[($position + $fork - 1) % $revisions.Count]
        $outputLines = @(java @jvmArgs -cp $classPaths[$revision] ModelEnergyBenchmark $revision $fork $Warmup $Operations $Samples)
        if ($LASTEXITCODE) { throw "JVM failed for $revision fork $fork" }
        $measurements = @($outputLines | Where-Object { $_ -like 'RESULT,*' })
        if ($measurements.Count -ne $Samples) { throw "Incomplete data for $revision fork $fork" }
        foreach ($line in $measurements) { $rows.Add($line.Substring(7)) }
        Write-Host "Completed $revision fork $fork"
    }
}
[IO.File]::WriteAllLines($Output, $rows)
Write-Host "Wrote $Output"
