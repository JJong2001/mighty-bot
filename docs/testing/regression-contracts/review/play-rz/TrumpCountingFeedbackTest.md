# mighty.ai.play.TrumpCountingFeedbackTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| banksPointTrumpWhenTheOnlyUnseenTrumpOutranksIt(String, String, String)[1] | 유지 | 삽Q만 외부에 남아 삽J를 안전하게 트AK에 간할 기회다. |
| banksPointTrumpWhenTheOnlyUnseenTrumpOutranksIt(String, String, String)[2] | 유지 | J 한 장이 T를 막아도 같은 막자리 T간이 득점을 보전한다. |
| banksPointTrumpWhenTheOnlyUnseenTrumpOutranksIt(String, String, String)[3] | 유지 | 삽 K가 Q를 이기므로 89를 남겨도 지금 Q간한다. |
| banksPointTrumpWhenTheOnlyUnseenTrumpOutranksIt(String, String, String)[4] | 유지 | 삽A가 남아 K도 같은 위험에 놓이면 안전한 K간이 먼저다. |
| probesSingleBlockerWithCoverBeforePoints(String, String)[1] | 수정 | 삽A가 KQ를 모두 누르므로 35로 선제 탐색한다. 임의 이력을 없애고 외부 A를 확인한다. |
| probesSingleBlockerWithCoverBeforePoints(String, String)[2] | 수정 | Q가 JT를 누르는 같은 구조에서 외부 Q와 비점수 기루 선출을 검증한다. |
| oppositionDrawsAllInferiorTrumpsWhenOnlyDeclarerCanHoldThem(String, String, String)[1] | 유지 | 삽AKJ로 59를 이길 수 있고 야당 셋은 무기루여서 A부터 탈기한다. 묻기는 미상이다. |
| oppositionDrawsAllInferiorTrumpsWhenOnlyDeclarerCanHoldThem(String, String, String)[2] | 유지 | A 소진 후 KQJ도 같은 59를 누를 수 있어 K로 공격한다. |
| oppositionDrawsAllInferiorTrumpsWhenOnlyDeclarerCanHoldThem(String, String, String)[3] | 유지 | 9가 56을 모두 이기는 경우 점수 기루가 없어도 탈기가 유효하다. |
