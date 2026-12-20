param(
    [string]$Results = 'engine/build/test-results/test',
    [string]$Output = 'engine/build/bid-comparison.csv',
    [switch]$Partial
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

$before = Get-IndexedCases (Import-Csv "$PSScriptRoot/e3b52e4.csv" -Encoding UTF8)
if ($before.Count -ne 1923) { throw 'Invalid reference suite' }
$rows = foreach ($file in Get-ChildItem $Results -Filter 'TEST-*.xml') {
    $suite = [xml](Get-Content $file.FullName -Raw -Encoding UTF8)
    foreach ($case in $suite.testsuite.testcase) {
        $status = if ($case.SelectSingleNode('failure|error')) { 'FAIL' }
                  elseif ($case.SelectSingleNode('skipped')) { 'SKIP' } else { 'PASS' }
        [pscustomobject]@{Class=$case.classname; Display=$case.name; Status=$status}
    }
}
if (!$rows) { throw 'No results' }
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
    $_.Before -ne 'FAIL' -and $_.After -in 'FAIL','SKIP','MISSING'
})
if ($alerts.Count) {
    $alerts | Format-List
    throw 'Regression or lost coverage'
}
