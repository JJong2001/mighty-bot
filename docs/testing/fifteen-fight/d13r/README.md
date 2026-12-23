# D13-R 개인판 16노 주공 준비

16노 낙찰 뒤 초구프 16노 유지 또는 아직 선언하지 않은 17노 제안과 기존 D13의 첫 적격 16노 지정프 운영을 비교한다. 실전과 경량 모두 같은 배분의 경량 4쌍을 선별에, 별도 8쌍을 확인에 쓴다. 확인 단계에서 차액 합계가 양수이고 2승 이상이며 승이 패보다 많고 성공 수·최악 정산·백런이 악화되지 않아야 한다. 시간 부족 시 원안을 유지한다. 구 D13과 D06은 기본 OFF다.

## 실전 검증

- finalanchor.tsv의 L5 자율 선택은 ♣4 ♣Q ♦6 버림, ♥K프 ♣A→♥4. 원본 초구프 ♣9의 15점 −4칩에서 18점 +32칩으로 바뀌었다.
- recheck.tsv의 같은 손패 추가 배분 141~204 실전 64쌍에서 ♣9 초구프 +10.31(35승), ♥4 초구프 +23.13(49승), ♥K프 +27.69(55승). 손패 일반화 근거로 쓰지 않는다.
- final24.tsv 별도 24손패에서 변경 0. spot12.tsv는 과거 탐색에서 바뀐 두 손패만 선택해 각각 새 16배분에서 비교했다. 2027011821 +17→+23.5, 2027012115 −7→+29.25. 이득 추정에 합산하지 않는다.
- spotanchor.tsv에서 16·17노 제안별 3회 실전 6/6 전환, 경량 120ms 6/6 원안 유지. 입찰 재현은 미해결이다. 전체 회귀는 생략했다.

## 재현

저장소 루트에서 JDK 17로 :bridge:botJar 빌드 후 아래 PowerShell 명령을 실행한다. 시간 제한에 따른 차이는 별도로 본다.

~~~powershell
$d="docs/testing/fifteen-fight"
$t=Join-Path $env:TEMP ([guid]::NewGuid().ToString())
$jar="bot/build/libs/bot-bridge.jar"
javac -encoding UTF-8 -cp $jar -d $t "$d/d13r/Recheck.java" "$d/d13r/HonorReview.java" "$d/d13r/SpotCheck.java"
foreach($r in "Recheck 204","HonorReview anchor","HonorReview 24","SpotCheck anchor","SpotCheck 12"){
  $c,$n=$r.Split(" ")
  java -cp "$t;$jar" "mighty.ai.preparation.$c" "$d/d13-data/archived-layouts.tsv" $n
}
~~~

## 경량 병렬 재검증

기존 spotanchor.tsv와 같은 SpotCheck anchor 명령을 사용했다. parallel.tsv에서 실전 측정 후 같은 JVM의 경량 16·17노 제안 6회 모두 59~72ms에 ♥K프를 채택했다. 경량 자율 비교 81ms, 원본 −28→+28칩. 실전은 +32칩 유지. 12개 논리 프로세서 환경의 단일 손패 측정이며 첫 기동·동시 입찰의 완료율이나 입찰 수익을 보장하지 않는다.

경량 D13-R만 최대 8개 작업자로 나눠 같은 4쌍 선별 후 8쌍 확인을 진행한다. 배분 순서와 공개 정산 정보를 보존하며 120ms 초과 또는 작업 포화 시 기존안을 유지한다. 실전은 순차 실행을 유지한다.
