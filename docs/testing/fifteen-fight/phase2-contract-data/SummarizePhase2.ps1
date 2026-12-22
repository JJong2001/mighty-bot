param([string[]]$Inputs,[string]$OutputDir)
$ErrorActionPreference='Stop'
$plans=@();$plays=@();
foreach($file in $Inputs){
 foreach($line in [IO.File]::ReadLines((Resolve-Path $file))){
  $x=$line -split "`t"
  if($x[0] -eq 'PLAN'){
   $plans += [pscustomobject]@{id=$x[1];live=$x[2];arm=$x[3];contract=$x[4];friend=$x[5];bury=$x[6];opening=$x[7];ms=[long]$x[8]/1e6;expected=$x[9];initial=$x[10];kitty=$x[11]}
  }elseif($x[0] -eq 'PLAY'){
   $plays += [pscustomobject]@{id=$x[1];live=$x[2];seed=[long]$x[3];arm=$x[4];contract=$x[5];friend=$x[6];points=[int]$x[7];made=$x[8] -eq 'true';backrun=$x[9] -eq 'true';chips=[int]$x[10];bury=$x[11];hands=$x[12];kitty=$x[13];history=$x[14]}
  }
 }
}
$plans | Export-Csv -NoTypeInformation -Encoding utf8 "$OutputDir/plans.csv"
$base=@{};$hold=@{};$raise=@{}
foreach($p in $plays){
 $key="$($p.live):$($p.id):$($p.seed)"
 if($p.arm -eq 'B'){$base[$key]=$p}
 if($p.arm -eq 'HOLD'){$hold[$key]=$p}
 if($p.arm -eq 'RAISE'){$raise[$key]=$p}
}
function Metrics($g,$cohort){
 $arr=@($g.Group);$first=$arr[0];$diff=@();$changes=0;$plus=0;$minus=0;$lostMake=0;
 foreach($p in $arr){
  $key="$($p.live):$($p.id):$($p.seed)"
  if($base.ContainsKey($key)){$v=$p.chips-$base[$key].chips;$diff+=$v;if($v -gt 0){$plus+=$v};if($v -lt 0){$minus+=$v};if($p.contract -ne $base[$key].contract){$changes++}}
  if($hold.ContainsKey($key) -and $hold[$key].made -and -not $p.made){$lostMake++}
 }
 $mu=if($diff.Count){($diff|Measure-Object -Average).Average}else{0};
 $sd=if($diff.Count -gt 1){[Math]::Sqrt((($diff|%{[Math]::Pow($_-$mu,2)}|Measure-Object -Sum).Sum)/($diff.Count-1))}else{0};
 $ci=if($diff.Count){1.96*$sd/[Math]::Sqrt($diff.Count)}else{0}
 [pscustomobject]@{cohort=$cohort;live=$first.live;arm=$first.arm;n=$arr.Count;EV=($arr.chips|Measure-Object -Average).Average;makes=@($arr|? made).Count;backruns=@($arr|? backrun).Count;lostMake=$lostMake;changedContract=$changes;deltaB=$mu;ciLo=$mu-$ci;ciHi=$mu+$ci;gainB=$plus;lossB=$minus;min=($arr.chips|Measure-Object -Minimum).Minimum}
}
$summary=@()
$summary+= $plays|Group-Object live,id,arm|%{Metrics $_ $_.Group[0].id}
foreach($cohort in 'rep','new'){
 $subset=$plays|?{($_.id -like 'N*') -eq ($cohort -eq 'new')}
 $summary+=$subset|Group-Object live,arm|%{Metrics $_ $cohort}
}
$summary|Export-Csv -NoTypeInformation -Encoding utf8 "$OutputDir/summary.csv"
# Within hand, compare forced raised contract vs keeping 16NT; same allocation, independently prepared.
$forced=@()
foreach($p in $plays|? arm -eq RAISE){
 $key="$($p.live):$($p.id):$($p.seed)";if(-not $hold.ContainsKey($key)){continue}
 $h=$hold[$key];$forced+=[pscustomobject]@{id=$p.id;live=$p.live;seed=$p.seed;hold=$h.chips;raise=$p.chips;delta=$p.chips-$h.chips;holdMakes=$h.made;raiseMakes=$p.made;holdPoints=$h.points;raisePoints=$p.points}
}
$forced|Export-Csv -NoTypeInformation -Encoding utf8 "$OutputDir/forced-raise.csv"
$worst=@()
foreach($p in $plays|? arm -eq E){
 $key="$($p.live):$($p.id):$($p.seed)";if(-not $base.ContainsKey($key)){continue}
 $b=$base[$key];$worst+=[pscustomobject]@{delta=$p.chips-$b.chips;id=$p.id;live=$p.live;seed=$p.seed;baseline=$b;combined=$p}
}
$review=@()
foreach($mode in 'true','false'){
 $w=$worst|? live -eq $mode
 $review+=@($w|? delta -lt 0|Sort-Object delta |Select-Object -First 5)
 $review+=@($w|? delta -gt 0|Sort-Object delta -Descending|Select-Object -First 5)
}
$review|ConvertTo-Json -Depth 8|Set-Content -Encoding utf8 "$OutputDir/review.json"

# If combined choices never diverge, retain the strongest forced counterfactuals,
# labelled as such; they are not evidence that optional policy selected a different plan.
$counter=@()
foreach($p in $plays|? { $_.live -eq 'true' -and $_.arm -in @('RAISE','SUIT') }){
 $key="$($p.live):$($p.id):$($p.seed)";if(-not $hold.ContainsKey($key)){continue}
 $h=$hold[$key]
 $counter+=[pscustomobject]@{delta=$p.chips-$h.chips;id=$p.id;live=$p.live;seed=$p.seed;baseline=$h;combined=$p}
}
$counterReview=@($counter|? delta -lt 0|Sort-Object delta|Select-Object -First 5)+@($counter|? delta -gt 0|Sort-Object delta -Descending|Select-Object -First 5)
$counterReview|ConvertTo-Json -Depth 8|Set-Content -Encoding utf8 "$OutputDir/forced-review.json"
function WriteReview($items,$title,$path){
 $lines=[Collections.Generic.List[string]]::new()
 $lines.Add("# $title")
 foreach($r in $items){
  $lines.Add("")
  $lines.Add("## $($r.id) / $($r.seed) / live=$($r.live) / delta=$($r.delta)")
  $lines.Add("Auction: seat 0 awards 16NT; four passes. All alternative hands share this allocation.")
  $lines.Add("Initial hands: $($r.baseline.hands)")
  $lines.Add("Kitty: $($r.baseline.kitty)")
  foreach($p in @($r.baseline,$r.combined)){
   $lines.Add("### $($p.arm) - $($p.contract) / $($p.friend) / chips $($p.chips) / points $($p.points)")
   $lines.Add("Burial: $($p.bury)")
   foreach($trick in [regex]::Matches($p.history,'PublicTrick\[number=.*?winner=Seat\[index=\d+\]\]')){
      $lines.Add("- $($trick.Value)")
   }
  }
 }
 if($items.Count -eq 0){$lines.Add("No nonzero paired differences recorded.")}
 [IO.File]::WriteAllLines((Join-Path (Get-Location) $path),$lines,[Text.UTF8Encoding]::new($false))
}
WriteReview $review 'Combined E vs adopted baseline B - extreme changed hands' "$OutputDir/review.md"
WriteReview $counterReview 'Forced counterfactuals vs 16NT hold - not selected policy' "$OutputDir/forced-review.md"
$cluster=@()
foreach($mode in 'true','false'){
 foreach($cohort in 'rep','new'){
  $rows=$summary|? {$_.live -eq $mode -and $_.cohort -ne 'rep' -and $_.cohort -ne 'new' -and ($_.cohort -like 'N*') -eq ($cohort -eq 'new')}
  foreach($g in $rows|Group-Object arm){
   $d=@($g.Group.deltaB);$mean=($d|Measure-Object -Average).Average
   $sd=if($d.Count -gt 1){[Math]::Sqrt((($d|%{[Math]::Pow($_-$mean,2)}|Measure-Object -Sum).Sum)/($d.Count-1))}else{0}
   $t=switch($d.Count){2{12.706}3{4.303}4{3.182}5{2.776}6{2.571}default{1.96}}
   $margin=$t*$sd/[Math]::Sqrt($d.Count)
   $cluster+=[pscustomobject]@{live=$mode;cohort=$cohort;arm=$g.Name;hands=$d.Count;mean=$mean;lo=$mean-$margin;hi=$mean+$margin}
  }
 }
}
$cluster|Export-Csv -Encoding utf8 -NoTypeInformation "$OutputDir/cluster-ci.csv"
$timing=$plans|? arm -in @('A','B','C','D','E')|Group-Object live,arm|%{
 $g=$_.Group;$times=@($g.ms|Sort-Object);$mid=[int][Math]::Floor($times.Count/2)
 $median=if($times.Count%2){$times[$mid]}else{($times[$mid-1]+$times[$mid])/2}
 $ok=0;$contractOk=0;$known=0
 foreach($p in $g){
  if($p.expected -eq '?'){continue};$known++
  $match=if($p.expected -eq 'SUITED'){$p.contract -notlike '*NO_TRUMP'}else{$p.contract -eq $p.expected}
  if($match){$contractOk++;if($p.id -ne 'E' -or $p.friend -eq 'CardFriend[card=CA]'){$ok++}}
 }
 [pscustomobject]@{live=$g[0].live;arm=$g[0].arm;n=$g.Count;meanMs=($times|Measure-Object -Average).Average;medianMs=$median;p95Ms=$times[[Math]::Ceiling(0.95*$times.Count)-1];known=$known;contractAgreement=$contractOk;fullAgreement=$ok}
}
$timing|Export-Csv -Encoding utf8 -NoTypeInformation "$OutputDir/timing-agreement.csv"
$lp=@{}; foreach($p in $plans|? live -eq 'true'){$lp["$($p.id):$($p.arm)"]=$p}
$parity=@()
foreach($p in $plans|? live -eq 'false'){
 $key="$($p.id):$($p.arm)";if(-not $lp.ContainsKey($key)){continue};$q=$lp[$key]
 $parity+=[pscustomobject]@{id=$p.id;arm=$p.arm;liveContract=$q.contract;quickContract=$p.contract;contractMatch=$p.contract -eq $q.contract;planMatch=$p.contract -eq $q.contract -and $p.friend -eq $q.friend -and $p.bury -eq $q.bury -and $p.opening -eq $q.opening}
}
$parity|Export-Csv -Encoding utf8 -NoTypeInformation "$OutputDir/plan-parity.csv"
$liveReplay=@{};foreach($p in $plays|? live -eq 'true'){$liveReplay["$($p.id):$($p.seed):$($p.arm)"]=$p}
$chipParity=@()
foreach($p in $plays|? live -eq 'false'){
 $k="$($p.id):$($p.seed):$($p.arm)";if(-not $liveReplay.ContainsKey($k)){continue};$q=$liveReplay[$k]
 $chipParity+=[pscustomobject]@{id=$p.id;seed=$p.seed;arm=$p.arm;liveChips=$q.chips;quickChips=$p.chips;chipMatch=$p.chips -eq $q.chips;historyMatch=$p.history -eq $q.history}
}
$chipParity|Export-Csv -Encoding utf8 -NoTypeInformation "$OutputDir/play-parity.csv"