# mighty.ai.play.LiveNoTrumpJokerCallTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| keepsMightyUntilJokerCanBeUsedInTheOpen() | 유지 | 곱노 다리A프 고정 배분에서 총이 미출현이면 다리K로 이기고 마이티를 조커 보호에 남긴다. 7구 사용까지 추적한다. |
| stillPermitsMightyFirstWhenTheCallCardIsBuried() | 유지 | 같은 3구에 총을 직접 묻은 관측이면 방어가 필요 없어 마이티부터 쓰는 대조다. |
| oppositionKeepsTheCallWhenClubSixHasTheSameTrickResult() | 유지 | 야당 끌3과 6이 당장 같은 결과면 빵을 남기도록 후처리에서 실제 선택이 바뀌는지 본다. |
