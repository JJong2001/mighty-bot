param([Parameter(Mandatory)][string]$Java,[Parameter(Mandatory)][string]$Classes,
      [Parameter(Mandatory)][string]$Output,[ValidateSet("live","fixed-a","fixed-b","ln","payout")][string]$Phase,
      [string]$DecisionFile,[string]$Ids,[string]$ArgFile)
$ErrorActionPreference='Stop'
[void](New-Item -ItemType Directory -Force -Path $Output)
$raw=Join-Path $Output "$Phase.tsv"
if(Test-Path -LiteralPath $raw){throw "Refusing to overwrite $raw"}
$arms='BASE,BASE_B08R,E,E_B08R'
if(!$ArgFile){$ArgFile=Join-Path $PSScriptRoot "declarer-final-current.jvmargs"}
if(!(Test-Path -LiteralPath $ArgFile)){throw "Missing personal profile argfile"}
$common=@("@$ArgFile",'-Xmx550m','-cp',$Classes)
if($Phase -eq 'ln'){
  if(!$Ids){$Ids='L1,L2,L3,L4,L5,L6,N1,N2,N3,N4,N5,N6'}
  & $Java "-Dmighty.study.d17finalLnOutput=$raw" @common mighty.ai.bidding.D17FinalLn (Join-Path $PSScriptRoot 'ln-internal-fixtures.tsv') $Ids $arms trial 2> (Join-Path $Output "$Phase.err")
  exit $LASTEXITCODE
}
$all='A,B,C,D,E,F,G,H,I,J,K,L,M,N,O,P'
$fixed=$Phase.StartsWith('fixed-')
if(!$Ids){
  $Ids=switch($Phase){'fixed-a'{'A,B,C,D,E,F,G,H'} 'fixed-b'{'I,J,K,L,M,N,O,P'} default{$all}}
}
$budget=if($fixed){60}else{10}
$opts=@("-Dmighty.study.d17finalOutput=$raw")
if($Phase -ne 'payout'){$opts+='-Dmighty.study.d17finalDecideOnly=true'}
if($fixed){$opts+='-Dmighty.verification.fixedAuctionSample=true'}
$material=@((Join-Path $PSScriptRoot 'rebid-paths-33.tsv'),(Join-Path $PSScriptRoot 'b08r-user-hands.tsv'),0,$budget,$arms,$Ids)
if($Phase -eq 'payout'){
  if(!(Test-Path -LiteralPath $DecisionFile)){throw 'Completed decision input required'}
  $material+=$DecisionFile
}
& $Java @opts @common mighty.ai.bidding.D17FinalAuction @material 2> (Join-Path $Output "$Phase.err")
exit $LASTEXITCODE
