param([Parameter(Mandatory)][string]$RunDir,[Parameter(Mandatory)][string]$OutputDir,[string]$Pattern='*.tsv')
$ErrorActionPreference='Stop'
function Mean($x){if(@($x).Count){return ($x|Measure-Object -Average).Average};return 0}
$all=@();$worst=@()
foreach($file in Get-ChildItem -LiteralPath $RunDir -Filter $Pattern|Where-Object Name -ne 'pilot.tsv'){
  $rows=@(Get-Content -LiteralPath $file.FullName|ForEach-Object {
    $a=$_ -split "`t",19
    if($a.Count -ne 19 -or $a[0] -ne 'R'){throw "Malformed row in $($file.Name)"}
    [pscustomobject]@{hand=$a[1];seed=$a[2];mode=$a[3];arm=$a[4];chips=[int]$a[5];friend=[int]$a[6];points=[int]$a[7];ok=($a[8] -eq 'true');back=($a[9] -eq 'true');opening=$a[10];call=$a[11];forced=[int]$a[12];dc=[int]$a[13];dns=[long]$a[14];fc=[int]$a[15];fns=[long]$a[16];layout=$a[17];trace=$a[18]}
  })
  # trace field contains kitty then history separated by final tab.
  $base=@{};foreach($r in $rows){if($r.arm -eq 'base'){$base[$r.seed]=$r}}
  $comparisons=@($rows|Where-Object arm -ne 'base')
  foreach($r in $comparisons){$b=$base[$r.seed];if(!$b){throw 'Missing base'};$r|Add-Member NoteProperty delta ($r.chips-$b.chips);$r|Add-Member NoteProperty fd ($r.friend-$b.friend);$r|Add-Member NoteProperty changed ($r.trace -ne $b.trace);$r|Add-Member NoteProperty baseline $b}
  foreach($pair in @(@('d20f11','d20'),@('all','d20f11'))){
    $indexed=@{};foreach($x in $rows|Where-Object arm -eq $pair[1]){$indexed[$x.seed]=$x}
    $extras=@(foreach($x in $rows|Where-Object arm -eq $pair[0]){
      $b=$indexed[$x.seed];if(!$b){throw 'Missing parent arm'}
      $y=$x.PSObject.Copy();$y.arm="$($pair[0])-vs-$($pair[1])";$y.delta=$x.chips-$b.chips;$y.fd=$x.friend-$b.friend;$y.changed=$x.trace -ne $b.trace;$y.baseline=$b;$y
    });$comparisons+=$extras
  }
  $groups=@();$groups+=@($comparisons|Group-Object arm|ForEach-Object {[pscustomobject]@{name='ALL/'+$_.Name;rows=$_.Group}});$groups+=@($comparisons|Group-Object hand,arm|ForEach-Object {[pscustomobject]@{name=$_.Name.Replace(', ','/');rows=$_.Group}})
  foreach($g in $groups){$r=@($g.rows);$b=@($r.baseline);$n=$r.Count;$avg=Mean $r.delta;$var=if($n -gt 1){((($r.delta|ForEach-Object {[math]::Pow($_-$avg,2)})|Measure-Object -Sum).Sum)/($n-1)}else{0};$ci=1.96*[math]::Sqrt($var/$n)
    $all+=[pscustomobject]@{dataset=$file.BaseName;group=$g.name;n=$n;changed=@($r|Where-Object changed).Count;openingChanged=@($r|Where-Object {$_.opening -ne $_.baseline.opening}).Count;callChanged=@($r|Where-Object {$_.call -ne $_.baseline.call}).Count;chipsBase=[math]::Round((Mean $b.chips),3);chips=[math]::Round((Mean $r.chips),3);delta=[math]::Round($avg,3);ciLow=[math]::Round($avg-$ci,3);ciHigh=[math]::Round($avg+$ci,3);friendDelta=[math]::Round((Mean $r.fd),3);madeBase=@($b|Where-Object ok).Count;made=@($r|Where-Object ok).Count;backBase=@($b|Where-Object back).Count;back=@($r|Where-Object back).Count;declarerUsBase=[math]::Round((($b.dns|Measure-Object -Sum).Sum/[math]::Max(1,($b.dc|Measure-Object -Sum).Sum))/1000,1);declarerUs=[math]::Round((($r.dns|Measure-Object -Sum).Sum/[math]::Max(1,($r.dc|Measure-Object -Sum).Sum))/1000,1);friendUsBase=[math]::Round((($b.fns|Measure-Object -Sum).Sum/[math]::Max(1,($b.fc|Measure-Object -Sum).Sum))/1000,1);friendUs=[math]::Round((($r.fns|Measure-Object -Sum).Sum/[math]::Max(1,($r.fc|Measure-Object -Sum).Sum))/1000,1)}
  }
  foreach($g in $comparisons|Group-Object arm){$worst+=@($g.Group|Sort-Object delta|Select-Object -First 1|ForEach-Object {[pscustomobject]@{dataset=$file.BaseName;hand=$_.hand;seed=$_.seed;arm=$_.arm;delta=$_.delta;chipsBefore=$_.baseline.chips;chipsAfter=$_.chips;hands=$_.layout;before=$_.baseline.trace;after=$_.trace}})}
}
$all|Export-Csv -NoTypeInformation -Encoding utf8 (Join-Path $OutputDir 'summary.csv')
$worst|ConvertTo-Json -Depth 5|Set-Content -Encoding utf8 (Join-Path $OutputDir 'worst.json')
$all|Where-Object group -like 'ALL/*'|Format-Table dataset,group,n,changed,chipsBase,chips,delta,ciLow,ciHigh,madeBase,made,backBase,back,friendDelta