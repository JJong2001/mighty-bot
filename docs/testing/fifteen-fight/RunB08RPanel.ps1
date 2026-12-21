param(
    [Parameter(Mandatory)] [string] $Java,
    [Parameter(Mandatory)] [string] $Classes,
    [Parameter(Mandatory)] [string] $Output,
    [ValidateRange(0,128)] [int] $Fresh = 0,
    [string] $Pilot = 'A,B,C,D,E,F,G,H,I,J,K,L,M,N,O,P', [switch] $HoldoutOnly
)
$ErrorActionPreference = 'Stop'
$here = $PSScriptRoot
[void](New-Item -ItemType Directory -Force -Path $Output)
$common = @('-Xmx1250m','-cp',$Classes,'mighty.ai.bidding.B08RReplay')
$known = @((Join-Path $here 'rebid-paths-33.tsv'),(Join-Path $here 'b08r-user-hands.tsv'))
$hidden = @((Join-Path $here 'b08r-holdout-archive.tsv'),(Join-Path $here 'b08r-holdout-panel.tsv'))
$status = Join-Path $Output 'status.txt'
function Start-Arm {
    param([string] $Name, [string[]] $Source, [int] $Time, [string] $Arms,
        [string] $Ids, [int] $Deals, [switch] $Fixed, [switch] $Decide, [string] $Decisions)
    $log = Join-Path $Output "$Name.tsv"
    if (Test-Path -LiteralPath $log) { throw "Refusing to overwrite $log; choose a new output folder." }
    "START ${Name} $(Get-Date -Format o)" | Add-Content $status
    $properties = @("-Dmighty.study.b08rOutput=$log")
    if ($Fixed) { $properties += '-Dmighty.verification.fixedAuctionSample=true' }
    if ($Decide) { $properties += '-Dmighty.study.b08rDecideOnly=true' }
    $parameters = @($Deals,$Time,$Arms,$Ids)
    if ($Decisions) { $parameters += $Decisions }
    & $Java @properties @common @Source @parameters 2> (Join-Path $Output "$Name.err")
    $code=$LASTEXITCODE
    "EXIT ${Name} ${code} $(Get-Date -Format o)" | Add-Content $status
}
# A bare asterisk is expanded by the Windows Java launcher into root paths.
$holdoutIds = (Get-Content -LiteralPath $hidden[1] | ForEach-Object { ($_ -split "`t")[0] }) -join ','
if ($HoldoutOnly) {
    Start-Arm 'holdout-live' $hidden 10 'A,C' $holdoutIds 0 -Decide
    Start-Arm 'holdout-research' $hidden 60 'A,C' $holdoutIds 0 -Decide -Fixed
    Start-Arm 'holdout-payout' $hidden 10 'A,C,P0' $holdoutIds $Fresh -Decisions (Join-Path $Output 'holdout-live.tsv')
    Start-Arm 'holdout-research-payout' $hidden 60 'A,C,P0' $holdoutIds $Fresh -Decisions (Join-Path $Output 'holdout-research.tsv')
    'DONE '+(Get-Date -Format o) | Add-Content $status
    return
}
Start-Arm 'user-live' $known 10 'A,B,C,D,E' $Pilot 0 -Decide
Start-Arm 'user-research' $known 60 'A,B,C,D,E' $Pilot 0 -Decide -Fixed
Start-Arm 'holdout-live' $hidden 10 'A,C' $holdoutIds 0 -Decide
Start-Arm 'holdout-research' $hidden 60 'A,C' $holdoutIds 0 -Decide -Fixed
Start-Arm 'user-exact' $known 10 'A,B,C,D,E,F' $Pilot 0 -Decisions (Join-Path $Output 'user-live.tsv')
Start-Arm 'holdout-payout' $hidden 10 'A,C,P0' $holdoutIds $Fresh -Decisions (Join-Path $Output 'holdout-live.tsv')
Start-Arm 'user-route-control' $known 10 'P0,KEEP,CONVERT,DIRECT' 'A,C,E,J,P' $Fresh
'START natural-s05 '+(Get-Date -Format o) | Add-Content $status
& $Java @common --natural17 10 'A,C' 1> (Join-Path $Output 'natural-s05.tsv') 2> (Join-Path $Output 'natural-s05.err')
"EXIT natural-s05 $LASTEXITCODE $(Get-Date -Format o)" | Add-Content $status
Start-Arm 'user-research-payout' $known 60 'A,B,C,D,E,F' $Pilot 0 -Decisions (Join-Path $Output 'user-research.tsv')
Start-Arm 'holdout-research-payout' $hidden 60 'A,C,P0' $holdoutIds $Fresh -Decisions (Join-Path $Output 'holdout-research.tsv')
'DONE '+(Get-Date -Format o) | Add-Content $status