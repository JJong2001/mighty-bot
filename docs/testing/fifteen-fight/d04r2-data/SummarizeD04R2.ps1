param([string]$Dir='outputs/d04r2',[string]$Out='docs/testing/fifteen-fight/d04r2-data')
$ErrorActionPreference='Stop'
$raw=@('rep-quick.tsv','ind-quick.tsv','rep-live.tsv','ind-live.tsv','timed-quick.tsv','timed-live.tsv')
$all=@(); $plans=@(); $inv=@(); $forms=@()
foreach($f in $raw){
 if(!(Test-Path (Join-Path $Dir $f))){continue}
 foreach($l in Get-Content (Join-Path $Dir $f) -Encoding UTF8){
  $s=$l.Split("`t")
  if($s[0] -eq 'FORM' -and $s.Count -ge 7){$forms += [pscustomobject]@{id=$s[1];own=$s[2];kitty=$s[3];primary=$s[4];call=$s[5];side=$s[6]}}
  if($s[0] -eq 'SELECT' -and $s.Count -ge 6){$plans += [pscustomobject]@{id=$s[1];mode=$s[2];arm=$s[3];ms=[long]$s[4]/1e6;plan=$s[5]}}
  if($s[0] -eq 'CAND' -and $s.Count -ge 7){$inv += [pscustomobject]@{id=$s[1];mode=$s[2];arm=$s[3];total=[int]$s[4];added=[int]$s[5];details=$s[6];named=$s[7]}}
  if($s[0] -ne 'PLAY' -or $s.Count -ne 22){continue}
  $all += [pscustomobject]@{id=$s[1];mode=if($s[2] -like 'live*'){'live'}else{'quick'};cohort=if($s[1] -eq 'E'){'E'}else{'independent'};seed=[long]$s[3];arm=$s[4];chips=[int]$s[5];nominal=[int]$s[6];points=[int]$s[7];made=($s[8] -eq 'true');back=($s[9] -eq 'true');friend=$s[10];friendSeat=[int]$s[11];friendWins=[int]$s[12];returnMain=[int]$s[13];mainCash=[int]$s[14];mainHeld=[int]$s[15];allMain=($s[16] -eq 'true');blockers=[int]$s[17];mighty=$s[18];joker=$s[19];opening=$s[20];history=$s[21]}
 }
}
function Mean($v){return ($v|Measure-Object -Average).Average}
function Bound($v){
 $x=@($v);$n=$x.Count;$m=Mean $x
 if($n -lt 2){return @($null,$null)}
 $sd=[Math]::Sqrt((($x|ForEach-Object {($_-$m)*($_-$m)}|Measure-Object -Sum).Sum)/($n-1))
 $e=1.96*$sd/[Math]::Sqrt($n)
 return @(($m-$e),($m+$e))
}
# Derive public-history promotion and first-return events; actual histories can end on SettingProof.
$formMap=@{};foreach($f in $forms){$formMap[$f.id]=$f}
foreach($r in $all){
 $f=$formMap[$r.id];$suit=$f.primary.Substring(0,1)
 $ranks=@{'2'=2;'3'=3;'4'=4;'5'=5;'6'=6;'7'=7;'8'=8;'9'=9;'10'=10;'J'=11;'Q'=12;'K'=13;'A'=14}
 $owned=@($f.own.Split(' ')|Where-Object {$_ -match ("^"+$suit+"([2-9]|10|[JQKA])$")})
 $top=($owned|ForEach-Object {$ranks[$_.Substring(1)]}|Measure-Object -Maximum).Maximum
 $known=@(($f.own+' '+$f.kitty).Split(' '))
 $outside=@{}; foreach($rank in $ranks.Keys){if($ranks[$rank] -gt $top -and (($suit+$rank) -notin $known)){$outside[$suit+$rank]=$true}}
 $promoted=$false;$firstReturn=$false;$entered=$false;$checked=$false
 foreach($tr in $r.history.Split(';')){
  if(!$tr){continue}
  $plays=[regex]::Matches($tr,'(\d+)/([SDHC](?:10|[2-9JQKA])|JK)/')
  $win=[regex]::Match($tr,'>(\d+)$');if($plays.Count -ne 5 -or !$win.Success){continue}
  $winner=[int]$win.Groups[1].Value;$leadSeat=[int]$plays[0].Groups[1].Value;$leadCard=$plays[0].Groups[2].Value
  if($entered -and !$checked){$checked=$true;$firstReturn=($leadSeat -eq $r.friendSeat -and $leadCard.StartsWith($suit))}
  if($outside.Count -eq 0 -and $leadSeat -eq 0 -and $winner -eq 0 -and $leadCard.StartsWith($suit)){$promoted=$true}
  foreach($m in $plays){$outside.Remove($m.Groups[2].Value)}
  if($r.friendSeat -ge 0 -and $winner -eq $r.friendSeat){$entered=$true}
 }
 $r|Add-Member -NotePropertyName promotedCash -NotePropertyValue $promoted
 $r|Add-Member -NotePropertyName firstReturn -NotePropertyValue $firstReturn
}
$summary=foreach($g in ($all|Group-Object mode,cohort,arm)){
 $r=@($g.Group)
 [pscustomobject]@{mode=$r[0].mode;cohort=$r[0].cohort;arm=$r[0].arm;n=$r.Count;hands=($r.id|Sort-Object -Unique).Count;chips=Mean $r.chips;made=@($r|Where-Object made).Count;back=@($r|Where-Object back).Count;worst=($r.chips|Measure-Object -Minimum).Minimum;friendWins=Mean $r.friendWins;returnAny=@($r|Where-Object {$_.returnMain -gt 0}).Count;mainCash=Mean $r.mainCash;allMain=@($r|Where-Object allMain).Count;promotedCash=@($r|Where-Object promotedCash).Count;firstReturn=@($r|Where-Object firstReturn).Count;blockers=Mean $r.blockers;mightyUsed=@($r|Where-Object {$_.mighty -ne '-'}).Count;jokerUsed=@($r|Where-Object {$_.joker -ne '-'}).Count}
}
$pairs=@(@('R2','BASE'),@('D04','BASE'),@('BOTH','D04'),@('BOTH','R2'))
$comparisons=@();$extremes=@()
foreach($g in ($all|Group-Object mode,cohort)){
 $m=@{}; foreach($r in $g.Group){$m["$($r.id)/$($r.seed)/$($r.arm)"]=$r}
 foreach($pair in $pairs){
  $d=@(foreach($r in ($g.Group|Where-Object {$_.arm -eq $pair[0]})){
    $b=$m["$($r.id)/$($r.seed)/$($pair[1])"];if($null -eq $b){continue}
    [pscustomobject]@{id=$r.id;seed=$r.seed;delta=$r.chips-$b.chips;left=$r;right=$b}
  })
  if(!$d.Count){continue}
  $clusters=@($d|Group-Object id|ForEach-Object {Mean $_.Group.delta})
  $ci=Bound $d.delta;$cci=Bound $clusters
  $comparisons += [pscustomobject]@{mode=$d[0].left.mode;cohort=$d[0].left.cohort;challenger=$pair[0];baseline=$pair[1];n=$d.Count;hands=$clusters.Count;boardDelta=Mean $d.delta;boardLow=$ci[0];boardHigh=$ci[1];handDelta=Mean $clusters;handLow=$cci[0];handHigh=$cci[1];wins=@($d|Where-Object {$_.delta -gt 0}).Count;ties=@($d|Where-Object {$_.delta -eq 0}).Count;losses=@($d|Where-Object {$_.delta -lt 0}).Count;newMakes=@($d|Where-Object {$_.left.made -and !$_.right.made}).Count;newFailures=@($d|Where-Object {!$_.left.made -and $_.right.made}).Count}
  if($pair[0] -in @('D04','R2','BOTH') -and $pair[1] -in @('BASE','D04','R2')){
   foreach($r in @(($d|Sort-Object delta|Select-Object -First 3))+@(($d|Sort-Object delta -Descending|Select-Object -First 3))){
    $extremes += [pscustomobject]@{mode=$r.left.mode;cohort=$r.left.cohort;id=$r.id;seed=$r.seed;challenger=$pair[0];baseline=$pair[1];delta=$r.delta;leftChips=$r.left.chips;rightChips=$r.right.chips;leftHistory=$r.left.history;rightHistory=$r.right.history}
   }
  }
 }
}
$byHand=foreach($g in ($all|Group-Object mode,id,arm)){
 $r=$g.Group;[pscustomobject]@{mode=$r[0].mode;id=$r[0].id;arm=$r[0].arm;n=$r.Count;chips=Mean $r.chips;made=@($r|Where-Object made).Count;back=@($r|Where-Object back).Count}
}
$parity=foreach($arm in @('BASE','D04','R2','BOTH')){
 $q=@{}; foreach($r in ($all|Where-Object {$_.mode -eq 'quick' -and $_.arm -eq $arm})){$q["$($r.id)/$($r.seed)"]=$r}
 foreach($r in ($all|Where-Object {$_.mode -eq 'live' -and $_.arm -eq $arm})){
  $b=$q["$($r.id)/$($r.seed)"];if($null -eq $b){continue}
  [pscustomobject]@{id=$r.id;seed=$r.seed;arm=$arm;chipsEqual=($r.chips-eq$b.chips);historyEqual=($r.history-eq$b.history);liveChips=$r.chips;quickChips=$b.chips;openingEqual=($r.opening-eq$b.opening);friendEqual=($r.friend-eq$b.friend)}
 }
}
New-Item -ItemType Directory -Force $Out | Out-Null
$summary|Export-Csv (Join-Path $Out 'summary.csv') -NoTypeInformation -Encoding UTF8
$comparisons|Export-Csv (Join-Path $Out 'paired.csv') -NoTypeInformation -Encoding UTF8
$byHand|Export-Csv (Join-Path $Out 'by-hand.csv') -NoTypeInformation -Encoding UTF8
$extremes|Export-Csv (Join-Path $Out 'extremes.csv') -NoTypeInformation -Encoding UTF8
$plans|Export-Csv (Join-Path $Out 'selections.csv') -NoTypeInformation -Encoding UTF8
$inv|Export-Csv (Join-Path $Out 'candidate-inventory.csv') -NoTypeInformation -Encoding UTF8
$forms|Sort-Object id -Unique|Export-Csv (Join-Path $Out 'forms.csv') -NoTypeInformation -Encoding UTF8
$parity|Export-Csv (Join-Path $Out 'live-quick-parity.csv') -NoTypeInformation -Encoding UTF8
$summary|Format-Table mode,cohort,arm,n,chips,made,back,friendWins,returnAny,allMain
$comparisons|Format-Table mode,cohort,challenger,baseline,n,boardDelta,boardLow,boardHigh,handLow,handHigh

# Forced generated paths, separated from autonomous choices.
$diag=@()
foreach($f in @('rep-path.tsv','ind-path.tsv')){
 if(!(Test-Path (Join-Path $Dir $f))){continue}
 foreach($l in Get-Content (Join-Path $Dir $f) -Encoding UTF8){
  $s=$l.Split("`t"); if($s[0] -ne 'DIAG' -or $s.Count -ne 12){continue}
  $diag += [pscustomobject]@{id=$s[1];seed=[long]$s[2];arm=$s[3];chips=[int]$s[4];made=$s[5]-eq'true';back=$s[6]-eq'true';friendMainAtDeal=[int]$s[7];returned=[int]$s[8];friendSeat=[int]$s[9];plan=$s[10];history=$s[11];cohort=if($s[1]-eq'E'){'E'}else{'independent'}}
 }
}
$diagSummary=foreach($g in ($diag|Group-Object cohort,arm)){
 $r=@($g.Group)
 [pscustomobject]@{cohort=$r[0].cohort;arm=$r[0].arm;n=$r.Count;hands=($r.id|Sort-Object -Unique).Count;chips=Mean $r.chips;made=@($r|Where-Object made).Count;back=@($r|Where-Object back).Count;worst=($r.chips|Measure-Object -Minimum).Minimum;returned=@($r|Where-Object {$_.returned -gt 0}).Count}
}
$diagReturns=foreach($g in ($diag|Group-Object cohort,arm,{$_.friendMainAtDeal -ge 2})){
 $r=@($g.Group)
 [pscustomobject]@{cohort=$r[0].cohort;arm=$r[0].arm;twoAtDeal=$r[0].friendMainAtDeal -ge 2;n=$r.Count;chips=Mean $r.chips;made=@($r|Where-Object made).Count;back=@($r|Where-Object back).Count;returned=@($r|Where-Object {$_.returned -gt 0}).Count}
}
$diagPairs=foreach($g in ($diag|Group-Object cohort)){
 $m=@{};foreach($r in $g.Group){$m["$($r.id)/$($r.seed)/$($r.arm)"]=$r}
 foreach($arm in @('DIRECT','SIDE')){
  $d=@(foreach($r in ($g.Group|Where-Object {$_.arm-eq$arm})){
   $b=$m["$($r.id)/$($r.seed)/FIRST"];if($null-eq$b){continue};[pscustomobject]@{id=$r.id;delta=$r.chips-$b.chips}
  })
  if($d.Count){$cluster=@($d|Group-Object id|ForEach-Object {Mean $_.Group.delta});$ci=Bound $d.delta;$cci=Bound $cluster
    [pscustomobject]@{cohort=$g.Name;arm=$arm;n=$d.Count;hands=$cluster.Count;delta=Mean $d.delta;boardLow=$ci[0];boardHigh=$ci[1];handLow=$cci[0];handHigh=$cci[1]}
  }
 }
}
$diagSummary|Export-Csv (Join-Path $Out 'forced-path-summary.csv') -NoTypeInformation -Encoding UTF8
$diagReturns|Export-Csv (Join-Path $Out 'forced-return-strata.csv') -NoTypeInformation -Encoding UTF8
$diagPairs|Export-Csv (Join-Path $Out 'forced-paired.csv') -NoTypeInformation -Encoding UTF8