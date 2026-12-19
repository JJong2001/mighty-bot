param([Parameter(Mandatory)][string]$Scratch)
$ErrorActionPreference = 'Stop'
$compare = Join-Path $PSScriptRoot 'Compare-JUnit.ps1'
$root = Join-Path $Scratch ('comparison-selftest-' + [guid]::NewGuid())
$prior = Join-Path $root 'prior'
$current = Join-Path $root 'current'
New-Item -ItemType Directory -Force -Path $prior,$current | Out-Null
$ledger = Join-Path $root 'recovery.json'

function Case([string]$name,[string]$status='PASS',[string]$msg='original') {
  $node = switch ($status) {
    'PASS' { '' }
    'SKIP' { '<skipped/>' }
    'ASSERTION' { "<failure type='java.lang.AssertionError' message='$msg'/>" }
    'ERROR' { "<failure type='java.lang.IllegalArgumentException' message='$msg'/>" }
  }
  return "<testcase classname='mighty.ReplayTest' name='$name' time='0.01'>$node</testcase>"
}
function Save([string]$target,[string[]]$cases) {
  $fail = @($cases | Where-Object { $_ -match '<failure' }).Count
  $skip = @($cases | Where-Object { $_ -match '<skipped' }).Count
  "<testsuite tests='$($cases.Count)' failures='$fail' errors='0' skipped='$skip'>$($cases -join '')</testsuite>" |
    Set-Content -LiteralPath (Join-Path $target 'TEST-replay.xml')
}
function Invoke-GateSelfTest([string]$label,[bool]$expectBlock,[switch]$record) {
  $out = Join-Path $root $label
  $blocked = $false
  try {
    $opts = @{Results=$current;PriorResults=$prior;Output=$out;Revision=$label;PriorRevision='pin';
      NotBeforeUtc=[DateTime]::UtcNow.AddMinutes(-1);SuiteId='synthetic';RecoveryLedger=$ledger;
      EnforceBaseline=$true;RecordRecoveries=$record.IsPresent}
    & $compare @opts | Out-Null
  } catch {
    if ($_.Exception.Message -notmatch '^Baseline preflight found ') { throw }
    $blocked = $true
  }
  if ($expectBlock -ne $blocked) { throw "Unexpected gate result in $label" }
  return @(Import-Csv (Join-Path $out 'delta.csv') -Encoding UTF8)
}

Save $prior @((Case Passing),(Case FixMe ASSERTION),(Case Stable ASSERTION),(Case Shift ASSERTION),(Case Missing),(Case Disabled),(Case Latched ASSERTION))
Save $current @((Case Passing ASSERTION),(Case FixMe),(Case Stable ASSERTION),(Case Shift ERROR),(Case Disabled SKIP),(Case NewTest ASSERTION),(Case Latched ASSERTION))
$rows = Invoke-GateSelfTest 'mixed' $true
$expected = @{
  Passing='NEW_FAILURE'; FixMe='RECOVERED'; Stable='SAME_FAILURE'; Shift='CHANGED_FAILURE';
  Missing='MISSING'; Disabled='NEWLY_SKIPPED'; NewTest='ADDED_FAILURE'; Latched='SAME_FAILURE'
}
foreach ($r in $rows) { if ($r.event -ne $expected[$r.name]) { throw "Wrong event for $($r.name): $($r.event)" } }
if ($rows.Count -ne $expected.Count) { throw 'Did not account for every identity' }

$green = @((Case Passing),(Case FixMe ASSERTION),(Case Stable ASSERTION),(Case Shift ASSERTION),(Case Missing),(Case Disabled),(Case Latched))
Save $current $green
$null = Invoke-GateSelfTest 'validFix' $false -record
if (!(Test-Path -LiteralPath $ledger)) { throw 'No recovery ledger written' }
Save $current ($green[0..5] + (Case Latched ASSERTION))
$rows = Invoke-GateSelfTest 'reappears' $true
if (($rows | Where-Object name -eq Latched).event -ne 'REGRESSION_AFTER_RECOVERY') { throw 'Formerly fixed regression not detected' }

Save $current ($green + (Case Stable))
$rows = Invoke-GateSelfTest 'ambiguous' $true
if (($rows | Where-Object name -eq Stable).event -ne 'COLLISION_AMBIGUOUS') { throw 'Identity ambiguity not detected' }

Save $current ($green[0..4] + (Case Disabled SKIP) + (Case Latched))
$null = Invoke-GateSelfTest 'skipNoLedgerWrite' $true -record
if ((Get-Content $ledger -Raw | ConvertFrom-Json).recovered[0].first_pass_revision -ne 'validFix') {
  throw 'Blocked comparison rewrote the recovery record'
}
Write-Output 'PASS: seven event classes, latched regression, ambiguous identity, recovery-write guard'
