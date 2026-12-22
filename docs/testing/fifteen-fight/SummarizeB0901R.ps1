param([string]$InputDir='outputs/b0901r',[string]$OutputDir='outputs/b0901r')
$ErrorActionPreference='Stop'
$rows = foreach($file in Get-ChildItem -LiteralPath $InputDir -Filter '*.tsv'){
  if($file.Name -eq 'pilot.tsv'){continue}
  foreach($line in [IO.File]::ReadLines($file.FullName)){
    if(!$line.StartsWith("PLAY`t")){continue}
    $a=$line.Split("`t",12); if($a.Length -ne 12){continue}
    [pscustomobject]@{dataset=$file.BaseName;hand=$a[1];live=$a[2];seed=$a[3];arm=$a[4];contract=$a[5];friend=$a[6];points=[int]$a[7];make=$a[8] -eq 'true';backrun=$a[9] -eq 'true';chip=[int]$a[10];history=$a[11]}
  }
}
$comparisons=@(@('A','B'),@('B','D'),@('hold16','up17'),@('hold16','18'),@('B','namedCA'),@('B','namedCA-first'),@('B','18H'))
$stats=@();$pairs=@();$examples=@()
foreach($split in $rows | Group-Object dataset,hand){
  foreach($arm in $split.Group | Group-Object arm){
    $a=$arm.Group;$n=$a.Count
    $stats += [pscustomobject]@{dataset=$a[0].dataset;hand=$a[0].hand;arm=$a[0].arm;n=$n;mean=[math]::Round(($a|Measure-Object chip -Average).Average,3);makes=@($a|Where-Object make).Count;backruns=@($a|Where-Object backrun).Count;worst=($a|Measure-Object chip -Min).Minimum;contract=$a[0].contract;friend=$a[0].friend}
  }
  foreach($compare in $comparisons){
    $b=@{};foreach($r in $split.Group | Where-Object arm -eq $compare[0]){$b[$r.seed]=$r}
    $delta=@();foreach($r in $split.Group | Where-Object arm -eq $compare[1]){if($b.ContainsKey($r.seed)){$old=$b[$r.seed];$delta += [pscustomobject]@{seed=$r.seed;delta=$r.chip-$old.chip;oldChip=$old.chip;newChip=$r.chip;oldMake=$old.make;newMake=$r.make;old=$old;new=$r}}}
    if($delta.Count -eq 0){continue}
    $n=$delta.Count;$mean=($delta|Measure-Object delta -Average).Average
    $sq=($delta|ForEach-Object{[math]::Pow($_.delta-$mean,2)}|Measure-Object -Sum).Sum
    $se=if($n -gt 1){[math]::Sqrt($sq/($n*($n-1)))}else{[double]::NaN}
    # t(0.975,df) approximate values for actual per-hand sample sizes.
    $t=if($n -le 2){12.706}elseif($n -eq 3){4.303}elseif($n -eq 4){3.182}elseif($n -eq 5){2.776}elseif($n -eq 6){2.571}elseif($n -eq 7){2.447}elseif($n -le 8){2.365}elseif($n -le 16){2.131}elseif($n -le 32){2.040}else{2.023}
    $p=[pscustomobject]@{dataset=$split.Group[0].dataset;hand=$split.Group[0].hand;comparison=($compare -join '->');n=$n;delta=[math]::Round($mean,3);lo=[math]::Round($mean-$t*$se,3);hi=[math]::Round($mean+$t*$se,3);positive=@($delta|Where-Object delta -gt 0).Count;negative=@($delta|Where-Object delta -lt 0).Count;makeToFail=@($delta|Where-Object {$_.oldMake -and -not $_.newMake}).Count;failToMake=@($delta|Where-Object {-not $_.oldMake -and $_.newMake}).Count;gain=[int](($delta|Where-Object delta -gt 0|Measure-Object delta -Sum).Sum);loss=[int](($delta|Where-Object delta -lt 0|Measure-Object delta -Sum).Sum)}
    $pairs += $p
    if($compare[0] -eq 'B' -or $compare[0] -eq 'hold16'){
      foreach($d in ($delta|Where-Object delta -ne 0|Sort-Object delta|Select-Object -First 2 -Last 2)){
        $examples += [pscustomobject]@{dataset=$p.dataset;hand=$p.hand;comparison=$p.comparison;result=$d}
      }
    }
  }
}
$examples | ConvertTo-Json -Depth 10 | Set-Content -LiteralPath (Join-Path $OutputDir "examples.json") -Encoding utf8
$stats|Sort-Object dataset,hand,arm|Export-Csv -LiteralPath (Join-Path $OutputDir 'summary.csv') -NoTypeInformation -Encoding utf8
$pairs|Sort-Object dataset,hand,comparison|Export-Csv -LiteralPath (Join-Path $OutputDir 'paired.csv') -NoTypeInformation -Encoding utf8
$stats | Format-Table -AutoSize
$pairs | Format-Table -AutoSize
