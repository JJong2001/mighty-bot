param(
    [string]$Results = 'engine/build/test-results/test',
    [string]$Output = 'engine/build/bid-comparison.csv',
    [switch]$Partial,
    [ValidateSet('e3b52e4','4266031','e5d9664')]
    [string]$Baseline = 'e3b52e4'
)
$ErrorActionPreference = 'Stop'

# Some parameterized methods share display names. Preserve their multiplicity.
function Get-IndexedCases($Rows) {
    $index = [Collections.Generic.Dictionary[string,object]]::new()
    $counts = [Collections.Generic.Dictionary[string,int]]::new()
    foreach ($row in $Rows) {
        $key = "$($row.Class)|$($row.Display)"
        $counts[$key] = 1 + $counts[$key]
        $index.Add("$key|$($counts[$key])", $row)
    }
    return $index
}

$reference = Import-Csv "$PSScriptRoot/$Baseline.csv" -Encoding UTF8
$before = Get-IndexedCases $reference
$expected = @{e3b52e4=1923; '4266031'=1928; e5d9664=1934}[$Baseline]
$passes = @{e3b52e4=1913; '4266031'=1922; e5d9664=1933}[$Baseline]
if ($before.Count -ne $expected -or @($reference | Where-Object Status -eq PASS).Count -ne $passes) {
    throw 'Invalid reference suite'
}
$rows = foreach ($file in Get-ChildItem $Results -Filter 'TEST-*.xml') {
    $suite = [xml](Get-Content $file.FullName -Raw -Encoding UTF8)
    foreach ($case in $suite.testsuite.testcase) {
        $status = if ($case.SelectSingleNode('failure|error')) { 'FAIL' }
                  elseif ($case.SelectSingleNode('skipped')) { 'SKIP' } else { 'PASS' }
        [pscustomobject]@{Class=$case.classname; Display=$case.name; Status=$status}
    }
}
if (!$rows) { throw 'No results' }
# Only remap reviewed renames of previously failing tests. Never remap a pass.
$renames = if ($Baseline -eq 'e3b52e4') { Import-Csv "$PSScriptRoot/renamed.csv" -Encoding UTF8 }
foreach ($rename in $renames) {
    $old = @($reference | Where-Object { $_.Class -ceq $rename.Class -and $_.Display -ceq $rename.Old })
    if ($old.Count -ne 1 -or $old[0].Status -ne 'FAIL') { throw 'Invalid rename' }
    $sameClass = @($rows | Where-Object Class -CEQ $rename.Class)
    if ($sameClass.Display -ccontains $rename.Old) { continue }
    $current = @($sameClass | Where-Object Display -CEQ $rename.New)
    if ($current.Count -eq 1) { $current[0].Display = $rename.Old }
}
$after = Get-IndexedCases $rows
$diff = foreach ($key in $before.Keys) {
    $old = $before[$key].Status
    $new = if ($after.ContainsKey($key)) { $after[$key].Status }
           elseif ($Partial) { 'UNTESTED' } else { 'MISSING' }
    [pscustomobject]@{Case=$key; Before=$old; After=$new}
}
foreach ($key in $after.Keys) {
    if (!$before.ContainsKey($key)) {
        $diff += [pscustomobject]@{Case=$key; Before='NEW'; After=$after[$key].Status}
    }
}
$diff | Export-Csv $Output -NoTypeInformation -Encoding UTF8
$diff | Group-Object Before,After | Select-Object Name,Count
$alerts = @($diff | Where-Object {
    $_.After -in 'SKIP','MISSING' -or ($_.Before -ne 'FAIL' -and $_.After -eq 'FAIL')
})
if ($alerts.Count) {
    $alerts | Format-List
    throw 'Regression or lost coverage'
}
