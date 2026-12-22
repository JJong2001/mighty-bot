param([string]$Out='outputs/s06',[string]$Save='docs/testing/fifteen-fight/s06-data')
$ErrorActionPreference='Stop'
$rows=@()
foreach($f in Get-ChildItem $Out -Filter '*.tsv' | Where-Object {$_.Name -ne 'smoke.tsv'}){
  foreach($line in Get-Content $f.FullName){
    if(!$line.StartsWith("R`t")){continue}
    $a=$line.Split("`t")
    if($a.Count -ne 26){throw "Unexpected row count $($a.Count) $line"}
    $rows+=[pscustomobject]@{Cohort=$a[1];Seed=[long]$a[2];Mode=$a[3];Kind=$a[4];Scenario=$a[5];Route=$a[6];Contract=$a[7];Friend=$a[8];FriendSeat=[int]$a[9];Points=[int]$a[10];Made=($a[11] -eq 'true');Backrun=($a[12] -eq 'true');Nominal=[int]$a[13];Ordinary=[int]$a[14];Actual=[int]$a[15];Unpaid=[int]$a[16];TotalShortage=[int]$a[17];PotRemaining=[int]$a[18];Ended=($a[19] -eq 'true');Ledger=$a[20];NominalAll=$a[21];OrdinaryAll=$a[22];BonusAll=$a[23];History=$a[24];Burial=$a[25]}
  }
}
$summary=foreach($g in $rows | Group-Object Cohort,Mode,Kind,Scenario,Route){
  $r=$g.Group; $x=$r[0];$nom=$r.Nominal|Measure-Object -Average;$act=$r.Actual|Measure-Object -Average -Minimum; $positive=@($r|Where-Object Nominal -gt 0)
  $nomwin=($positive.Nominal|Measure-Object -Sum).Sum;$paid=($positive.Ordinary|Measure-Object -Sum).Sum
  $tail=@($r | Sort-Object Actual | Select-Object -First ([Math]::Max(1,[Math]::Ceiling($r.Count*.05))))
  [pscustomobject]@{Cohort=$x.Cohort;Mode=$x.Mode;Kind=$x.Kind;Scenario=$x.Scenario;Route=$x.Route;N=$r.Count;Nominal=[math]::Round($nom.Average,4);Actual=[math]::Round($act.Average,4);Unpaid=[math]::Round(($r.Unpaid|Measure-Object -Average).Average,4);CollectionRatio=if($nomwin){[math]::Round($paid/$nomwin,4)}else{''};Makes=@($r|Where-Object Made).Count;Backruns=@($r|Where-Object Backrun).Count;Worst=$act.Minimum;Tail5=[math]::Round(($tail.Actual|Measure-Object -Average).Average,4);Ended=@($r|Where-Object Ended).Count}
}
$summary|Export-Csv "$Save/summary.csv" -NoTypeInformation -Encoding utf8
$rows|Export-Csv "$Save/settlement-rows.csv" -NoTypeInformation -Encoding utf8
$pair=foreach($g in $rows | Group-Object Cohort,Mode,Kind,Scenario){
 $x=$g.Group[0];$reference=if($x.Cohort -eq 'rep'){'N16solo'}else{'AUTO'};$base=@{};foreach($r in $g.Group|Where-Object Route -eq $reference){$base[$r.Seed]=$r}
 foreach($b in $g.Group | Where-Object Route -ne $reference | Group-Object Route){
  $d=@();$rev=0;foreach($r in $b.Group){if(!$base.ContainsKey($r.Seed)){continue}; $o=$base[$r.Seed];$d+=($r.Actual-$o.Actual);if(($r.Nominal-$o.Nominal)*($r.Actual-$o.Actual) -lt 0){$rev++}}
  if(!$d.Count){continue};$m=($d|Measure-Object -Average).Average; $se=if($d.Count -gt 1){[Math]::Sqrt((($d | ForEach-Object{($_-$m)*($_-$m)}|Measure-Object -Sum).Sum/($d.Count-1))/$d.Count)}else{0}
  [pscustomobject]@{Cohort=$x.Cohort;Mode=$x.Mode;Kind=$x.Kind;Scenario=$x.Scenario;Reference=$reference;Route=$b.Name;N=$d.Count;Delta=[math]::Round($m,4);CiLow=if($d.Count -gt 1){[math]::Round($m-1.96*$se,4)}else{''};CiHigh=if($d.Count -gt 1){[math]::Round($m+1.96*$se,4)}else{''};RankReversals=$rev}
 }
}
$pair | Export-Csv "$Save/paired.csv" -NoTypeInformation -Encoding utf8
# Every pair, rather than just the reference, for named-vs-first and collection rank reversals.
$reversals=foreach($g in $rows|Where-Object Kind -eq 'fixed'|Group-Object Cohort,Mode,Scenario,Seed){
 $r=@($g.Group);for($i=0;$i -lt $r.Count;$i++){for($j=$i+1;$j -lt $r.Count;$j++){ $a=$r[$i];$b=$r[$j];if(($a.Nominal-$b.Nominal)*($a.Actual-$b.Actual) -lt 0){[pscustomobject]@{Cohort=$a.Cohort;Mode=$a.Mode;Scenario=$a.Scenario;Seed=$a.Seed;A=$a.Route;B=$b.Route;NominalA=$a.Nominal;NominalB=$b.Nominal;ActualA=$a.Actual;ActualB=$b.Actual}}}}
}
$reversals|Export-Csv "$Save/rank-reversals.csv" -NoTypeInformation -Encoding utf8
$summary|Where-Object {$_.Scenario -eq 'equal' -and $_.Kind -eq 'fixed'}|Format-Table -AutoSize
