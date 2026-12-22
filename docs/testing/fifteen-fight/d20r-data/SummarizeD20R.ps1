param([Parameter(Mandatory)][string]$RunDir,[Parameter(Mandatory)][string]$OutputDir,[string]$Pattern='*.tsv',[string]$Phase1Dir='')
$ErrorActionPreference='Stop'
function Mean($x){if(@($x).Count){return [double](($x|Measure-Object -Average).Average)}return 0.0}
function Round($x){[math]::Round($x,4)}
$all=@();$worst=@();$parity=@();$previous=@();$modes=@{}
foreach($file in Get-ChildItem -LiteralPath $RunDir -Filter $Pattern|Where-Object Name -ne 'pilot.tsv'){
  $rows=@(Get-Content -LiteralPath $file.FullName|ForEach-Object{
    $x=$_ -split "`t",35
    if($x.Count -ne 35 -or $x[0] -ne 'R'){throw "Invalid row $($file.Name)"}
    [pscustomobject]@{cohort=$x[1];form=$x[2];seed=$x[3];mode=$x[4];arm=$x[5];chip=[int]$x[6];friend=[int]$x[7];points=[int]$x[8];made=$x[9]-eq'true';back=$x[10]-eq'true';deplete=[int]$x[11];call=[int]$x[12];callCard=$x[13];mainAt=[int]$x[14];outAt=[int]$x[15];joker=$x[16]-eq'true';gun=$x[17]-eq'true';opp=[int]$x[18];mighty=[int]$x[19];attempt=[int]$x[20];recovery=[int]$x[21];blocked=[int]$x[22];extra=[int]$x[23];water=$x[24]-eq'true';waterTrick=[int]$x[25];relaxed=[int]$x[26];forced=[int]$x[27];dc=[int]$x[28];dn=[long]$x[29];fc=[int]$x[30];fn=[long]$x[31];hands=$x[32];kitty=$x[33];history=$x[34]}
  })
  $map=@{};$rows|ForEach-Object{$map["$($_.seed)/$($_.arm)"]=$_}
  if($rows.Count -ne $map.Count){throw 'Duplicate rows'}
  $modes[$file.BaseName]=$map
  if($Phase1Dir -and $file.BaseName -notlike '*-new'){
    $p=Join-Path $Phase1Dir $file.Name
    if(Test-Path -LiteralPath $p){
      $prior=@(Get-Content -LiteralPath $p|Where-Object {$_ -match '\t(base|all)\t'}|ForEach-Object{
        $a=$_ -split "`t",20
        if($a[4] -notin @('base','all')){return}
        $arm=if($a[4]-eq'base'){'A'}else{'B'}
        $r=$map["$($a[2])/$arm"]
        [pscustomobject]@{dataset=$file.BaseName;seed=$a[2];arm=$arm;chipsEqual=[int]$a[5]-eq$r.chip;historyEqual=$a[19]-eq$r.history;before=[int]$a[5];after=$r.chip}
      })
      $previous+=$prior
    }
  }
  foreach($r in $rows){
    $a=$map["$($r.seed)/A"];$b=$map["$($r.seed)/B"]
    if(!$a -or !$b){throw 'Missing matched baseline'}
    $r|Add-Member NoteProperty A $a.chip;$r|Add-Member NoteProperty B $b.chip
    $r|Add-Member NoteProperty da ($r.chip-$a.chip);$r|Add-Member NoteProperty db ($r.chip-$b.chip)
    $r|Add-Member NoteProperty changedB ($r.history-ne$b.history)
  }
  $groups=@()
  foreach($g in $rows|Group-Object arm){$groups+=[pscustomobject]@{name="ALL/$($g.Name)";rows=$g.Group}}
  foreach($g in $rows|Group-Object form,arm){$groups+=[pscustomobject]@{name=$g.Name.Replace(', ','/');rows=$g.Group}}
  # Subset defined by phase-one B, before comparison. Separate actual treatment calls.
  $eligible=@{};$early=@{};$advanced=@{};$tops=@{}
  foreach($r in $rows){if($r.arm -eq'B' -and $r.opp -gt 0){$eligible[$r.seed]=$true}
    if($r.arm -eq'C' -and $r.call -gt 0 -and $r.mainAt -gt 0 -and $r.outAt -eq 0 -and $r.joker){$early[$r.seed]=$true;if($map["$($r.seed)/B"].call -gt $r.call){$advanced[$r.seed]=$true}}
    if($r.arm -eq'TOPS' -and $r.forced -gt 0){$tops[$r.seed]=$true}}
  foreach($subset in @(@('B-control-Joker',$eligible),@('C-controlled-call',$early),@('C-advanced-call',$advanced),@('TOPS-forced',$tops))){
    foreach($g in ($rows|Where-Object {$subset[1].ContainsKey($_.seed)}|Group-Object arm)){
      $groups+=[pscustomobject]@{name="$($subset[0])/$($g.Name)";rows=$g.Group}
    }
  }
  foreach($g in $groups){
    $r=@($g.rows);$n=$r.Count;$called=@($r|Where-Object call -gt 0);$controlled=@($called|Where-Object {$_.outAt -eq 0 -and $_.mainAt -gt 0 -and $_.joker})
    $delta=Mean $r.db;$var=if($n -gt 1){(($r.db|ForEach-Object {[math]::Pow($_-$delta,2)}|Measure-Object -Sum).Sum)/($n-1)}else{0};$ci=1.96*[math]::Sqrt($var/$n)
    $all+=[pscustomobject]@{
      dataset=$file.BaseName;group=$g.name;n=$n;chip=(Round (Mean $r.chip));deltaA=(Round (Mean $r.da));deltaB=(Round $delta);ciBLo=(Round ($delta-$ci));ciBHi=(Round ($delta+$ci));friend=(Round (Mean $r.friend));
      makes=@($r|Where-Object made).Count;backruns=@($r|Where-Object back).Count;all20=@($r|Where-Object points -eq 20).Count;changedB=@($r|Where-Object changedB).Count;
      depleteMean=(Round (Mean @($r|Where-Object deplete -ge 0|ForEach-Object deplete)));depleteN=@($r|Where-Object deplete -ge 0).Count;calls=$called.Count;callMean=(Round (Mean $called.call));mainAt=(Round (Mean $called.mainAt));outsideAt=(Round (Mean $called.outAt));jokerAt=@($called|Where-Object joker).Count;gunAt=@($called|Where-Object gun).Count;controlCalls=$controlled.Count;controlOpportunity=@($r|Where-Object opp -gt 0).Count;
      mightyEntry=($r.mighty|Measure-Object -Sum).Sum;recoveryAttempts=($r.attempt|Measure-Object -Sum).Sum;recoveries=($r.recovery|Measure-Object -Sum).Sum;gunBlocked=($r.blocked|Measure-Object -Sum).Sum;friendExtraDeals=@($r|Where-Object extra -gt 0).Count;extraTricks=($r.extra|Measure-Object -Sum).Sum;
      sideWaterMade=@($r|Where-Object water).Count;sideWaterSeen=@($r|Where-Object waterTrick -gt 0).Count;relaxedOpportunity=@($r|Where-Object relaxed -gt 0).Count;relaxedForced=($r.forced|Measure-Object -Sum).Sum;declarerUs=(Round (($r.dn|Measure-Object -Sum).Sum/[math]::Max(1,($r.dc|Measure-Object -Sum).Sum)/1000));friendUs=(Round (($r.fn|Measure-Object -Sum).Sum/[math]::Max(1,($r.fc|Measure-Object -Sum).Sum)/1000))
    }
  }
  foreach($arm in @('C','D','TOPS')){
    $r=$rows|Where-Object arm -eq $arm|Sort-Object db|Select-Object -First 1
    $b=$map["$($r.seed)/B"]
    $worst+=[pscustomobject]@{dataset=$file.BaseName;arm=$arm;form=$r.form;seed=$r.seed;delta=$r.db;B=$b.chip;after=$r.chip;hands=$r.hands;kitty=$r.kitty;before=$b.history;history=$r.history}
  }
}
foreach($cohort in @('rep','fresh','new')){
  $l=$modes["live-$cohort"];$t=$modes["trial-$cohort"];if(!$l -or !$t){continue}
  foreach($arm in @('A','B','C','D','TOPS')){
    $rows=@($l.Values|Where-Object arm -eq $arm);$n=$rows.Count
    $parity+=[pscustomobject]@{cohort=$cohort;arm=$arm;n=$n;chipsSame=@($rows|Where-Object {$_.chip -eq $t["$($_.seed)/$arm"].chip}).Count;callSame=@($rows|Where-Object {$_.call -eq $t["$($_.seed)/$arm"].call -and $_.callCard -eq $t["$($_.seed)/$arm"].callCard}).Count;historySame=@($rows|Where-Object {$_.history -eq $t["$($_.seed)/$arm"].history}).Count}
  }
}
$all|Export-Csv -NoTypeInformation -Encoding utf8 (Join-Path $OutputDir 'summary.csv')
$worst|ConvertTo-Json -Depth 6|Set-Content -Encoding utf8 (Join-Path $OutputDir 'worst.json')
$parity|Export-Csv -NoTypeInformation -Encoding utf8 (Join-Path $OutputDir 'parity.csv')
$previous|Export-Csv -NoTypeInformation -Encoding utf8 (Join-Path $OutputDir 'phase1-parity.csv')
$all|Where-Object group -like 'ALL/*'|Format-Table dataset,group,n,chip,deltaA,deltaB,makes,backruns,all20,changedB,controlCalls,jokerAt,recoveries,extraTricks