param(
  [Parameter(Mandatory)][string]$Results,
  [Parameter(Mandatory)][string]$Output,
  [string]$PriorResults,
  [Parameter(Mandatory)][string]$Revision,
  [datetime]$NotBeforeUtc = [datetime]::MinValue,
  [string]$PriorRevision = '',
  [switch]$EnforceBaseline,
  [string]$SuiteId = '',
  [string]$RecoveryLedger = '',
  [switch]$RecordRecoveries
)
$ErrorActionPreference = 'Stop'
if ($EnforceBaseline -and (!$PriorResults -or !$PriorRevision -or $NotBeforeUtc -eq [datetime]::MinValue)) {
  throw 'Enforcing requires prior XML, a pinned prior revision, and a fresh run cutoff.'
}
if ($RecoveryLedger -and (!$EnforceBaseline -or !$SuiteId)) {
  throw 'A recovery ledger requires enforcement and an explicit suite ID.'
}
if ($RecordRecoveries -and !$RecoveryLedger) { throw '-RecordRecoveries requires -RecoveryLedger.' }

function FailureSite([string]$Trace) {
  $methods = [regex]::Matches($Trace, '(?m)^\s*at\s+(?:[^\s]*/)?(mighty\.[\w.$<>]+)\(')
  return ($methods | Select-Object -First 4 | ForEach-Object { $_.Groups[1].Value }) -join ' > '
}

function Read-Results([string]$Directory, [datetime]$NotBefore) {
  $rows = [System.Collections.Generic.List[object]]::new()
  $xmlFiles = @(Get-ChildItem -LiteralPath $Directory -File -Filter 'TEST-*.xml')
  if ($xmlFiles.Count -eq 0) { throw "No JUnit XML in $Directory" }
  foreach ($file in $xmlFiles) {
    if ($NotBefore -ne [datetime]::MinValue -and $file.LastWriteTimeUtc -lt $NotBefore.ToUniversalTime()) {
      throw "Stale XML: $($file.Name)"
    }
    [xml]$doc = Get-Content -LiteralPath $file.FullName -Raw -Encoding UTF8
    $s = $doc.SelectSingleNode('/testsuite')
    if (!$s -or !$s.HasAttribute('tests')) { throw "Invalid JUnit XML: $($file.Name)" }
    $cases = @($s.SelectNodes('./testcase'))
    if ($cases.Count -ne [int]$s.GetAttribute('tests')) { throw "JUnit case/header mismatch: $($file.Name)" }
    if ([int]$s.GetAttribute('failures') + [int]$s.GetAttribute('errors') -ne
        $s.SelectNodes('./testcase[failure or error]').Count -or
        [int]$s.GetAttribute('skipped') -ne $s.SelectNodes('./testcase[skipped]').Count) {
      throw "JUnit outcome/header mismatch: $($file.Name)"
    }
    foreach ($t in $cases) {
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
      if (!$cls -or !$t.name) { throw "Missing JUnit identity: $($file.Name)" }
      if ($t.name -match '^([A-Za-z_$][\w$]*)\(') { $method = $Matches[1] }
      elseif ($failure) {
        $re = 'at\s+'+[regex]::Escape($cls)+'\.(?:lambda\$)?([A-Za-z_][\w]*)(?:\$\d+)?\('
        $found = [regex]::Match($failure.InnerText,$re)
        if ($found.Success) { $method = $found.Groups[1].Value }
      }
      $rows.Add([pscustomobject][ordered]@{
        class=$cls; name=[string]$t.name; method_hint=$method; outcome=$result; seconds=[string]$t.time;
        error_type=[string]$failure.type; message=[string]$failure.message;
        failure_site=(FailureSite $failure.InnerText); suite=$file.Name
      })
    }
  }
  if ($rows.Count -eq 0) { throw "No executed test identities in $Directory" }
  return ,$rows.ToArray()
}

function Key($r) { $r.class + [char]31 + $r.name }
function IsFailure([string]$status) { return $status -in @('ASSERTION','ERROR','TIMEOUT') }
function EqualFailure($a,$b) {
  return $a.outcome -ceq $b.outcome -and $a.error_type -ceq $b.error_type -and
    $a.message -ceq $b.message -and $a.failure_site -ceq $b.failure_site
}

$now = Read-Results $Results $NotBeforeUtc
$prev = if ($PriorResults) { Read-Results $PriorResults ([datetime]::MinValue) } else { @() }
New-Item -ItemType Directory -Force -Path $Output | Out-Null
$protected = [System.Collections.Generic.Dictionary[string,object]]::new([StringComparer]::Ordinal)
if ($RecoveryLedger -and (Test-Path -LiteralPath $RecoveryLedger)) {
  $ledger = Get-Content -LiteralPath $RecoveryLedger -Raw -Encoding UTF8 | ConvertFrom-Json
  if ($ledger.schema -ne 1 -or $ledger.baseline_revision -cne $PriorRevision -or $ledger.suite_id -cne $SuiteId) {
    throw 'Recovery ledger belongs to a different baseline, suite, or version.'
  }
  foreach ($r in @($ledger.recovered | Where-Object { $_ })) {
    if (!$r.class -or !$r.name -or !$r.first_pass_revision -or !$protected.TryAdd((Key $r),$r)) {
      throw 'Invalid or repeated protected identity in recovery ledger.'
    }
  }
}

$both = [System.Collections.Generic.Dictionary[string,object]]::new([StringComparer]::Ordinal)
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
foreach ($k in $protected.Keys) {
  if (!$both.ContainsKey($k) -or $both[$k].old.Count -ne 1 -or -not (IsFailure $both[$k].old[0].outcome)) {
    throw 'A recovery ledger identity is not a unique failed case in the pinned baseline.'
  }
}

$delta = @(
  foreach ($k in ($both.Keys | Sort-Object -CaseSensitive)) {
    $pair = $both[$k]; $a = @($pair.old); $b = @($pair.new)
    $identity = $k.Split([char]31)
    $before = ($a.outcome | Sort-Object) -join '|'
    $after = ($b.outcome | Sort-Object) -join '|'
    $isProtected = $protected.ContainsKey($k)
    $block = $false
    $legacy = 'UNCHANGED'
    $event = if ($a.Count -gt 1 -or $b.Count -gt 1) {
      $legacy = 'DISPLAY_COLLISION_GROUP'
      $block = ($a.Count -ne $b.Count -or $before -cne $after -or $before -match 'ASSERTION|ERROR|TIMEOUT' -or
        $after -match 'ASSERTION|ERROR|TIMEOUT' -or $isProtected)
      'COLLISION_AMBIGUOUS'
    } elseif (!$a.Count) {
      $legacy = 'ADDED_OR_RENAMED'
      $block = (IsFailure $after) -or $after -eq 'SKIP'
      if (IsFailure $after) { 'ADDED_FAILURE' } elseif ($after -eq 'SKIP') { 'NEWLY_SKIPPED' } else { 'ADDED_PASS' }
    } elseif (!$b.Count) {
      $legacy = 'REMOVED_OR_RENAMED'; $block = $true; 'MISSING'
    } elseif ($after -eq 'SKIP' -and $before -ne 'SKIP') {
      $legacy = 'OTHER_CHANGE'; $block = $true; 'NEWLY_SKIPPED'
    } elseif ((IsFailure $after) -and $isProtected) {
      $legacy = 'NEW_FAILURE'; $block = $true; 'REGRESSION_AFTER_RECOVERY'
    } elseif (IsFailure $after) {
      if (!(IsFailure $before)) {
        $legacy = 'NEW_FAILURE'; $block = $true; 'NEW_FAILURE'
      } elseif (EqualFailure $a[0] $b[0]) {
        $legacy = 'STILL_FAILS'; 'SAME_FAILURE'
      } else {
        $legacy = 'STILL_FAILS'; $block = $true; 'CHANGED_FAILURE'
      }
    } elseif ((IsFailure $before) -and $after -eq 'PASS') {
      $legacy = 'RECOVERED'; 'RECOVERED'
    } elseif ($before -ne $after) {
      $legacy = 'OTHER_CHANGE'; 'OTHER_CHANGE'
    } else { 'UNCHANGED' }

    [pscustomobject][ordered]@{
      class=$identity[0]; name=$identity[1]; prior_count=$a.Count; count=$b.Count;
      prior_outcomes=$before; outcomes=$after; comparison=$legacy; event=$event; blocking=$block;
      recovery_protected=$isProtected;
      prior_type=($a.error_type -join ' | '); error_type=($b.error_type -join ' | ');
      prior_site=($a.failure_site -join ' | '); failure_site=($b.failure_site -join ' | ');
      prior_message=($a.message -join ' | '); message=($b.message -join ' | ')
    }
  }
)
$blockers = @($delta | Where-Object blocking)
$now | Export-Csv -LiteralPath (Join-Path $Output 'runs.csv') -NoTypeInformation -Encoding utf8BOM
if ($PriorResults) { $delta | Export-Csv -LiteralPath (Join-Path $Output 'delta.csv') -NoTypeInformation -Encoding utf8BOM }
$totals=[ordered]@{}
foreach($kind in 'PASS','ASSERTION','ERROR','TIMEOUT','SKIP') {
  $totals[$kind] = @($now | Where-Object outcome -eq $kind).Count
}
[pscustomobject][ordered]@{
  revision=$Revision; prior_revision=$PriorRevision; suite_id=$SuiteId; executions=$now.Count; outcomes=$totals;
  summed_case_seconds=[Math]::Round(($now | ForEach-Object {[double]$_.seconds} | Measure-Object -Sum).Sum,2);
  comparison=if ($PriorResults) { @($delta|Group-Object comparison|Select-Object Name,Count) } else { @() };
  events=if ($PriorResults) { @($delta|Group-Object event|Select-Object Name,Count) } else { @() };
  gate_blocker_groups=if ($PriorResults) { $blockers.Count } else { $null }
} | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath (Join-Path $Output 'summary.json') -Encoding utf8

if ($EnforceBaseline) {
  if ($blockers.Count) {
    $blockers | Export-Csv -LiteralPath (Join-Path $Output 'gate-blockers.csv') -NoTypeInformation -Encoding utf8BOM
    throw "Baseline preflight found $($blockers.Count) new, changed, missing, skipped or ambiguous result groups. See gate-blockers.csv."
  }
  'class,name,event' | Set-Content -LiteralPath (Join-Path $Output 'gate-blockers.csv') -Encoding utf8
  if ($RecordRecoveries) {
    foreach ($r in @($delta | Where-Object event -eq 'RECOVERED')) {
      $id = Key $r
      if (!$protected.ContainsKey($id)) {
        $protected[$id] = [pscustomobject]@{class=$r.class;name=$r.name;first_pass_revision=$Revision}
      }
    }
    [pscustomobject]@{
      schema=1;baseline_revision=$PriorRevision;suite_id=$SuiteId;
      recovered=@($protected.Values | Sort-Object class,name)
    } | ConvertTo-Json -Depth 5 | Set-Content -LiteralPath $RecoveryLedger -Encoding utf8
  }
  Write-Output 'No new failures or missing results against this pinned baseline. Known raw test failures remain visible.'
}
