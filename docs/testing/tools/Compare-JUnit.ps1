
param(
  [Parameter(Mandatory)][string]$Results,
  [Parameter(Mandatory)][string]$Output,
  [string]$PriorResults,
  [Parameter(Mandatory)][string]$Revision,
  [datetime]$NotBeforeUtc = [datetime]::MinValue,
  [string]$PriorRevision = '',
  [switch]$EnforceBaseline
)
$ErrorActionPreference = 'Stop'
if ($EnforceBaseline -and (!$PriorResults -or !$PriorRevision -or $NotBeforeUtc -eq [datetime]::MinValue)) {
  throw 'Enforcing requires a pinned prior revision, prior results, and a fresh run cutoff.'
}

function Read-Results([string]$Directory, [datetime]$NotBefore) {
  $rows = [System.Collections.Generic.List[object]]::new()
  $xmlFiles = @(Get-ChildItem -LiteralPath $Directory -File -Filter 'TEST-*.xml')
  if ($xmlFiles.Count -eq 0) { throw "No JUnit XML in $Directory" }
  $expected = 0
  foreach ($file in $xmlFiles) {
    if ($file.LastWriteTimeUtc -lt $NotBefore.ToUniversalTime()) { throw "Stale XML: $($file.Name)" }
    [xml]$doc = Get-Content -LiteralPath $file.FullName -Raw -Encoding UTF8
    $s = $doc.testsuite
    $expected += [int]$s.tests
    foreach ($t in $s.SelectNodes('./testcase')) {
      $failure = $t.SelectSingleNode('./failure | ./error')
      $skip = $t.SelectSingleNode('./skipped')
      $result = 'PASS'
      if ($null -ne $skip) { $result = 'SKIP' }
      if ($null -ne $failure) {
        $result = if (($failure.type + ' ' + $failure.message) -match 'TimeoutException|timed out|execution timed out') { 'TIMEOUT' }
            elseif ($failure.type -match 'AssertionFailedError|AssertionError|ComparisonFailure|MultipleFailuresError') { 'ASSERTION' }
            else { 'ERROR' }
      }
      $cls = [string]$t.classname
      $method = ''
      if ($t.name -match '^([A-Za-z_$][\w$]*)\(') { $method = $Matches[1] }
      elseif ($failure) {
        $re = 'at\s+'+[regex]::Escape($cls)+'\.(?:lambda\$)?([A-Za-z_][\w]*)(?:\$\d+)?\('
        $found = [regex]::Match($failure.InnerText,$re)
        if ($found.Success) { $method = $found.Groups[1].Value }
      }
      $rows.Add([pscustomobject][ordered]@{
        class=$cls; name=[string]$t.name; method_hint=$method; outcome=$result; seconds=[string]$t.time;
        error_type=[string]$failure.type; message=[string]$failure.message; suite=$file.Name
      })
    }
  }
  if ($rows.Count -ne $expected) { throw "JUnit case mismatch: $($rows.Count) vs XML header $expected" }
  return ,$rows.ToArray()
}

$now = Read-Results $Results $NotBeforeUtc
$prev = if ($PriorResults) { Read-Results $PriorResults ([datetime]::MinValue) } else { @() }
New-Item -ItemType Directory -Force -Path $Output | Out-Null

function Key($r) { $r.class + [char]31 + $r.name }
$both = @{}
foreach ($case in $prev) {
  $k = Key $case
  if (!$both.ContainsKey($k)) { $both[$k] = @{old=@();new=@()} }
  $both[$k].old += $case
}
foreach ($case in $now) {
  $k = Key $case
  if (!$both.ContainsKey($k)) { $both[$k] = @{old=@();new=@()} }
  $both[$k].new += $case
}
$delta = @(
  foreach ($k in ($both.Keys | Sort-Object)) {
    $pair = $both[$k]; $a = @($pair.old); $b = @($pair.new)
    $identity = $k.Split([char]31)
    $before = ($a.outcome | Sort-Object) -join '|'
    $after = ($b.outcome | Sort-Object) -join '|'
    $kind = if ($a.Count -gt 1 -or $b.Count -gt 1) { 'DISPLAY_COLLISION_GROUP' }
      elseif (!$a.Count) { 'ADDED_OR_RENAMED' }
      elseif (!$b.Count) { 'REMOVED_OR_RENAMED' }
      elseif ($before -eq 'PASS' -and $after -in @('ASSERTION','ERROR','TIMEOUT')) { 'NEW_FAILURE' }
      elseif ($before -in @('ASSERTION','ERROR','TIMEOUT') -and $after -eq 'PASS') { 'RECOVERED' }
      elseif ($before -in @('ASSERTION','ERROR','TIMEOUT') -and $after -in @('ASSERTION','ERROR','TIMEOUT')) { 'STILL_FAILS' }
      elseif ($before -eq $after) { 'UNCHANGED' }
      else { 'OTHER_CHANGE' }
    [pscustomobject][ordered]@{
      class=$identity[0]; name=$identity[1]; prior_count=$a.Count; count=$b.Count;
      prior_outcomes=$before; outcomes=$after; comparison=$kind;
      prior_message=($a.message -join ' | '); message=($b.message -join ' | ')
    }
  }
)
$now | Export-Csv -LiteralPath (Join-Path $Output 'runs.csv') -NoTypeInformation -Encoding utf8BOM
if ($PriorResults) { $delta | Export-Csv -LiteralPath (Join-Path $Output 'delta.csv') -NoTypeInformation -Encoding utf8BOM }
$totals=[ordered]@{}
foreach($kind in 'PASS','ASSERTION','ERROR','TIMEOUT','SKIP') {
  $totals[$kind] = @($now | Where-Object outcome -eq $kind).Count
}
[pscustomobject][ordered]@{
  revision=$Revision; prior_revision=$PriorRevision; executions=$now.Count; outcomes=$totals;
  summed_case_seconds=[Math]::Round(($now | ForEach-Object {[double]$_.seconds} | Measure-Object -Sum).Sum,2);
  comparison=if ($PriorResults) { @($delta|Group-Object comparison|Select-Object Name,Count) } else { @() }
} | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $Output 'summary.json') -Encoding utf8

# A red baseline is evidence, not a passing test run. This optional preflight
# compares like-for-like suites without rewriting or silently refreshing it.
if ($EnforceBaseline) {
  $negative = 'ASSERTION|ERROR|TIMEOUT'
  $blockers = @($delta | Where-Object {
    $row = $_
    $newBad = $row.outcomes -match $negative
    $oldBad = $row.prior_outcomes -match $negative
    $row.comparison -eq 'REMOVED_OR_RENAMED' -or
      ($row.outcomes -match 'SKIP' -and $row.outcomes -cne $row.prior_outcomes) -or
      ($row.comparison -eq 'DISPLAY_COLLISION_GROUP' -and ($newBad -or $oldBad -or
        $row.prior_count -ne $row.count -or $row.outcomes -cne $row.prior_outcomes)) -or
      ($newBad -and ($row.comparison -ne 'STILL_FAILS' -or
        $row.outcomes -cne $row.prior_outcomes -or $row.message -cne $row.prior_message))
  })
  if ($blockers.Count) {
    $blockers | Export-Csv -LiteralPath (Join-Path $Output 'gate-blockers.csv') -NoTypeInformation -Encoding utf8BOM
    throw "Baseline preflight found $($blockers.Count) new or changed failure / missing or ambiguous result groups. See gate-blockers.csv."
  }
  # Overwrite a previous failed preflight's report with an empty, current result.
  'class,name,comparison' | Set-Content -LiteralPath (Join-Path $Output 'gate-blockers.csv') -Encoding utf8
  Write-Output 'No new failures or missing results against this pinned baseline. Known raw test failures remain visible.'
}