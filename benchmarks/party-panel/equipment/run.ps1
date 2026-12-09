param(
    [int]$WarmupCycles = 1200,
    [int]$MeasuredCycles = 5000,
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Output = (Join-Path $PSScriptRoot 'results.csv'),
    [switch]$CheckOnly
)
$ErrorActionPreference='Stop'
$refs = 'a304a21','4b15980'
$orders = '01','10','01','10','01','10'
$records=@()
$csv=$Output
if (!$CheckOnly -and (Test-Path -LiteralPath $csv)) {throw "$csv already exists; supply a new -Output path for a separate run."}
foreach ($round in 0..($orders.Count-1)) {
    foreach ($index in $orders[$round].ToCharArray()) {
        $ref=$refs[[int]::Parse([string]$index)]
        $jvmArgs = Join-Path $PSScriptRoot "build/$ref/run.args"
        if ($CheckOnly) {
            & (Join-Path $Jdk 'bin/java.exe') "@$jvmArgs" check
            if ($LASTEXITCODE) {throw "Functional failure on $ref"}
            continue
        }
        $output = & (Join-Path $Jdk 'bin/java.exe') "@$jvmArgs" $WarmupCycles $MeasuredCycles
        if ($LASTEXITCODE) {throw "Benchmark failure on $ref"}
        $result = $output | Where-Object { $_ -like 'RESULT,*' }
        if (!$result) {throw "No result on $ref"}
        $values = $result.Split(',')
        $records += [pscustomobject][ordered]@{round=($round+1);revision=$ref;warmup_cycles=$values[2];measured_cycles=$values[3];wall_us_per_update=$values[4];edt_cpu_us_per_update=$values[5];edt_bytes_per_update=$values[6];cached_item_image_lookups=$values[7];client_image_callbacks=$values[8]}
        $records | Export-Csv -LiteralPath $csv -NoTypeInformation
        Write-Output "ROUND $($round+1) $result"
    }
    if ($CheckOnly) {break}
}
