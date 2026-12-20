# Run from the repository root after :testFull. PowerShell 5.1 and 7.
param([string]$Results = 'engine/build/test-results/test',
      [string]$Output = 'engine/build/audit-report')
$ErrorActionPreference = 'Stop'
$baseline = Import-Csv "$PSScriptRoot/../final-integration/triage-40.csv" -Encoding UTF8
if ($baseline.Count -ne 40) { throw 'Expected 40 baseline failures' }
$all = foreach ($file in Get-ChildItem $Results -Filter 'TEST-*.xml') {
    $suite = [xml](Get-Content $file.FullName -Raw -Encoding UTF8)
    foreach ($case in $suite.testsuite.testcase) {
        $failure = $case.SelectSingleNode('failure|error')
        $status = if ($failure) { 'FAIL' } elseif ($case.SelectSingleNode('skipped')) { 'SKIP' } else { 'PASS' }
        [pscustomobject]@{
            Class = $case.classname
            Display = $case.name
            Status = $status
            Message = if ($failure) { $failure.GetAttribute('message') } else { '' }
            Trace = if ($failure) { $failure.InnerText } else { '' }
            Baseline = ''
        }
    }
}
if (!$all) { throw 'Missing test results' }
$comparison = foreach ($row in $baseline) {
    $display = $row.실행명
    # JUnit parameter value includes the two allowed leads after adjudication.
    if ($row.번호 -eq '13' -and $display -ceq '[4] "CA CQ C5", "CA"') {
        $display = '[4] "CA CQ C5", "CA|C5"'
    }
    $matching = @($all | Where-Object { $_.Class -ceq $row.클래스 -and $_.Display -ceq $display })
    $free = @($matching | Where-Object { !$_.Baseline })
    $case = $free | Where-Object { $_.Status -eq 'FAIL' -and $_.Trace.Contains('.' + $row.메서드 + '(') } | Select-Object -First 1
    if (!$case) { $case = $free | Sort-Object Status | Select-Object -First 1 }
    if ($case) { $case.Baseline = $row.번호 }
    [pscustomobject]@{
        ID = $row.번호
        Group = $row.분류
        Current = if ($case) { $case.Status } else { 'MISSING' }
        SameDisplayCount = $matching.Count
        Class = $row.클래스
        Method = $row.메서드
        Display = $row.실행명
        CurrentDisplay = $display
        Check = $row.확인사항
        CurrentMessage = $case.Message
    }
}
New-Item -ItemType Directory -Path $Output -Force | Out-Null
$comparison | Export-Csv "$Output/comparison.csv" -NoTypeInformation -Encoding UTF8
$all | Select-Object Class,Display,Status,Baseline,Message | Export-Csv "$Output/all.csv" -NoTypeInformation -Encoding UTF8
$all | Group-Object Status | Select-Object Name,Count
$comparison | Group-Object Current | Select-Object Name,Count
$all | Where-Object { $_.Status -eq 'FAIL' -and !$_.Baseline } | Select-Object Class,Display
if ($all.Count -ne 1923 -or $comparison.Current -contains 'MISSING') {
    throw 'Suite count or case identities changed. Review before comparing.'
}
