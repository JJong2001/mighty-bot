param([Parameter(Mandatory)][string]$RunDir,[Parameter(Mandatory)][string]$Output)
$ErrorActionPreference='Stop'
$lines=[Collections.Generic.List[string]]::new()
$lines.Add('# D20-R 실전 최대 악화 및 원인 재현 전체 기보')
$lines.Add('좌석 0 주공, 나머지는 사후 분석용 공개 전체 배분. JK는 조커, JK(문양)는 지정 선출. 화살표는 승자.')
function Compact($trace){
  $a=@()
  foreach($t in ($trace -split 'PublicTrick\['|Select-Object -Skip 1)){
    $n=[regex]::Match($t,'number=TrickNumber\[value=(\d+)').Groups[1].Value
    $plays=[regex]::Matches($t,'PublicPlay\[seat=Seat\[index=(\d+)\], action=(?:StandardPlay\[card=([^,]+)|JokerLead\[declaredSuit=([^\]]+)|JokerFollow\[)')|ForEach-Object{
      $c=if($_.Groups[2].Success){$_.Groups[2].Value}elseif($_.Groups[3].Success){"JK($($_.Groups[3].Value))"}else{'JK'}
      "$($_.Groups[1].Value):$c"}
    $win=[regex]::Match($t,'winner=Seat\[index=(\d+)').Groups[1].Value
    $a+="$n. $($plays -join ' ') -> $win"
  }
  return $a
}
function AddCase($name,$hands,$kitty,$before,$after){
  $lines.Add('');$lines.Add("## $name");$lines.Add("배패: $hands");$lines.Add("버림: $kitty");$lines.Add('')
  $aa=@(Compact $before);$bb=@(Compact $after)
  $lines.Add('| 기존 B | 변경 C |');$lines.Add('|---|---|')
  for($i=0;$i -lt [Math]::Max($aa.Count,$bb.Count);$i++){$lines.Add("| $($aa[$i]) | $($bb[$i]) |")}
}
$w=Get-Content -LiteralPath (Join-Path $RunDir 'worst.json') -Raw|ConvertFrom-Json
foreach($r in $w|Where-Object {$_.dataset -like 'live*' -and $_.arm -eq'C'}){
  AddCase "$($r.dataset) $($r.form) seed $($r.seed): $($r.B)→$($r.after)칩" $r.hands $r.kitty $r.before $r.history
}
foreach($seed in @('23260010','23270006')){
  $rows=Get-Content -LiteralPath (Join-Path $RunDir 'live-fresh.tsv')|Where-Object {$_ -match "^R\tfresh\tE[45]\t$seed\t"}
  $b=($rows|Where-Object {$_ -match '\tlive\tB\t'}|Select-Object -First 1)-split "`t",35
  $c=($rows|Where-Object {$_ -match '\tlive\tC\t'}|Select-Object -First 1)-split "`t",35
  AddCase "원인 재현 seed $seed : $($b[6])→$($c[6])칩" $c[32] $c[33] $b[34] $c[34]
}
$lines | Set-Content -Encoding utf8 -LiteralPath $Output