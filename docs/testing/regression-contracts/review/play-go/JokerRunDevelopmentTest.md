# mighty.ai.play.JokerRunDevelopmentTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| declarerTestsRemainingOrdinaryTopsBeforeCallingJokerInTheSameSuit() | 유지 | 끌Q 선취 후 남은 AK 중 하나를 먼저 써 조커를 아낀다. 추적 여부가 실제 선택을 바꾸지 않아야 한다. |
| remainingBlockersStillRequestJokerInTheDevelopingSuit() | 유지 | 끌 QAK 뒤 T와 J가 남으면 끌234를 탑으로 간주하지 않고 조커프에게 요청한다. |
| clearedMainRunsLowWinnersWithoutCallingJoker() | 유지 | 끌 T와 J까지 소진된 대조에서는 끌234가 이미 탑이므로 같은 문양을 내도 조커 호출 목적이 아니다. |
| sameDevelopmentOrderWorksInHeartsWithDifferentConnectedRanks() | 유지 | 트K를 묻고 A가 빠지면 QJ가 이어진다. 끌이라는 문양 자체가 승구 우선의 조건이 아니다. |
