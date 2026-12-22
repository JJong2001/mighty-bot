# mighty.ai.preparation.PreparationPlannerContractChoiceTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| choosesBeforeKittyFromNoTrumpRouteAndSingleMainSuit(String, int, Trump)[1] | 유지 | 마쪼와 트AQ를 가진 닷노 낙찰자는 바닥 전에 공약을 고정 변경할 필요가 없다. |
| choosesBeforeKittyFromNoTrumpRouteAndSingleMainSuit(String, int, Trump)[2] | 유지 | 끌 AKJ2와 조커가 있어 닷노와 엿끌을 허용한다. 둘 중 하나를 강제하지 않고 합법성도 본다. |
| choosesBeforeKittyFromNoTrumpRouteAndSingleMainSuit(String, int, Trump)[3] | 유지 | 삽과 트에 AK가 분산되어 회수 가능하므로 닷노 유지로 바닥을 확인한다. |
| choosesBeforeKittyFromNoTrumpRouteAndSingleMainSuit(String, int, Trump)[4] | 유지 | 마이티와 다리 J542에서 바닥 전 엿다리 전환이 가능하다. 일단 닷노를 낙찰했다는 전제의 사례다. |
| choosesBeforeKittyFromNoTrumpRouteAndSingleMainSuit(String, int, Trump)[5] | 유지 | 마쪼총 없이 주력이 약한 극단 입력이다. 바닥 전 근거 없는 변경을 억제하는 용도이며 최초 닷노를 권하지 않는다. |
| reevaluatesSameNoTrumpHandWithActualKitty(String, int, Trump)[1] | 유지 | 다리2 트2 삽5가 추가된 분산 패는 마쪼를 살려 닷노로 진행한다. |
| reevaluatesSameNoTrumpHandWithActualKitty(String, int, Trump)[2] | 유지 | 같은 패에서 삽234가 추가되면 긴 삽이 생겨 곱삽으로 전환하는 차이를 보호한다. |
| offersLegalDiamondRecoveryWhenTheAwardedNoTrumpHasNoRoute() | 유지 | 바닥 다리3으로 다섯 장이 됐을 때 바닥 후 최저 변경 폭을 만족하는 곱다리를 회수 후보로 확인한다. |
