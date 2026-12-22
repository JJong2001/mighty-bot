param([Parameter(Mandatory)][string]$RunDir,[Parameter(Mandatory)][string]$Output)
$ErrorActionPreference='Stop'
$lines=[Collections.Generic.List[string]]::new()
$lines.Add('# 대응 비교 최대 악화 사례')
$lines.Add('Seat 0 = 주공. Seat 1~4 = 나머지 좌석. 카드 JK = 조커, JK(DIAMOND) = 다이아 지정 선출. 화살표 이후는 승자. 숨은 배패 전체는 사후 분석에만 표시한다.')
function Compact($trace){
  $a=@()
  foreach($t in ($trace -split 'PublicTrick\['|Select-Object -Skip 1)){
    $number=[regex]::Match($t,'number=TrickNumber\[value=(\d+)').Groups[1].Value
    $plays=[regex]::Matches($t,'PublicPlay\[seat=Seat\[index=(\d+)\], action=(?:StandardPlay\[card=([^,]+)|JokerLead\[declaredSuit=([^\]]+)|JokerFollow\[)')|ForEach-Object{
      $c=if($_.Groups[2].Success){$_.Groups[2].Value}elseif($_.Groups[3].Success){"JK($($_.Groups[3].Value))"}else{'JK'}
      "$($_.Groups[1].Value):$c"
    }
    $winner=[regex]::Match($t,'winner=Seat\[index=(\d+)').Groups[1].Value
    $a+= "$number. $($plays -join ' ') -> $winner"
  }
  return $a
}
function AddCase($title,$layout,$before,$after){
  $lines.Add("");$lines.Add("## $title");$lines.Add('');$lines.Add("배패: $layout")
  $mud=($before -split '\t',2)[0];$lines.Add("버림: $mud")
  $a=@(Compact $before);$b=@(Compact $after)
  $lines.Add('');$lines.Add('| 기존 | 변경 |');$lines.Add('|---|---|')
  for($i=0;$i -lt [Math]::Max($a.Count,$b.Count);$i++){$lines.Add("| $($a[$i]) | $($b[$i]) |")}
}
$worst=Get-Content -LiteralPath (Join-Path $RunDir 'worst.json') -Raw|ConvertFrom-Json
foreach($arm in @('d20','f11','d20f11','d20f11-vs-d20','all')){
  $w=$worst|Where-Object {$_.arm -eq $arm -and $_.dataset -like 'live*'}|Sort-Object delta|Select-Object -First 1
  if($w.delta -lt 0){AddCase "$arm / $($w.dataset) / $($w.hand) / seed $($w.seed) / $($w.chipsBefore) -> $($w.chipsAfter) chips" $w.hands $w.before $w.after}
  else{$lines.Add("");$lines.Add("## $arm : 실전 자율 표본에서 악화 없음")}
}
foreach($file in Get-ChildItem -LiteralPath $RunDir -Filter 'd18-prefix-live.log'){
  $res=Get-Content -LiteralPath $file.FullName|Where-Object {$_ -match '^RESULT\t'}|ForEach-Object{$x=$_ -split '\t';[pscustomobject]@{type=$x[1];seed=$x[2];old=[int]$x[4];new=[int]$x[5];delta=[int]$x[5]-[int]$x[4]}}
  $m=$res|Sort-Object delta|Select-Object -First 1
  if($m.delta -lt 0){$full=Get-Content -LiteralPath $file.FullName|Where-Object {$_ -match "^FULL\t$($m.type)\t$($m.seed)\t"}|Select-Object -First 1
    if($full){$a=$full -split '\t';AddCase "D18-R 조건부 prefix / seed $($m.seed) / $($m.old) -> $($m.new) chips" $a[3] ($a[4]+"`t"+$a[5]) ($a[4]+"`t"+$a[6])}}
}
$lines | Set-Content -Encoding utf8 -LiteralPath $Output