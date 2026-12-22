param([string]$Dir='docs/testing/fifteen-fight/d04r2-data')
$forms=@{};Import-Csv (Join-Path $Dir 'forms.csv')|ForEach-Object {$forms[$_.id]=$_}
$plans=@{};Import-Csv (Join-Path $Dir 'selections.csv')|Where-Object {$_.mode -like '*fixed'}|ForEach-Object {$mode=$_.mode.Replace('fixed','');$plans["$mode/$($_.id)/$($_.arm)"]=$_.plan}
$record=@(Import-Csv (Join-Path $Dir 'extremes.csv')|Where-Object {$_.challenger-eq'R2' -and $_.baseline-eq'BASE' -and [double]$_.delta-ne 0})
$out=@('# D04-R2 voluntary selection review','All are forced-award 16NT fixtures, public auction own 16NT and four passes (not natural-auction occurrence). Hidden reallocations are used only for offline histories. The plan is selected before the replay deal.')
foreach($g in ($record|Group-Object mode,cohort)){
 $out+="## $($g.Name)"
 foreach($r in $g.Group|Sort-Object {[double]$_.delta}){
  $f=$forms[$r.id]
  $out+="### $($r.id) / seed $($r.seed), paired delta $($r.delta)"
  $out+="Initial 10: $($f.own); kitty: $($f.kitty)."
  $out+="BASE: $($plans["$($r.mode)/$($r.id)/BASE"])"
  $out+="R2: $($plans["$($r.mode)/$($r.id)/R2"])"
  $out+="Actual chips $($r.rightChips) -> $($r.leftChips). First difference visible in the preparation plans or first differing trick below."
  $out+="BASE history: "+$r.rightHistory
  $out+="R2 history: "+$r.leftHistory
  $out+=''
 }
}
[IO.File]::WriteAllLines((Join-Path (Get-Location) (Join-Path $Dir 'review.md')),$out,[Text.UTF8Encoding]::new($false))