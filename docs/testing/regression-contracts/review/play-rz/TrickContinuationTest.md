# mighty.ai.play.TrickContinuationTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| supportsSideTopWhenLastOpponentCanRuff() | 유지 | 끌이 없던 막자리 야당의 간 가능성과 다리 TJ 보유가 함께 있어 T를 지원한다. |
| doesNotGambleOnlyPointOnUnlocatedTrump() | 유지 | 같은 불확실한 간에 유일한 T까지 걸지는 않는다. |
| friendVoidDoesNotCreateOppositionRuffOpportunity() | 유지 | 끌 무문양자가 프렌드면 야당의 지원 근거로 쓸 수 없다. |
| keepsQueenWhenAlliedAceKingAlreadyLoaded() | 유지 | 트 AK가 실린 뒤 Q는 다음 승구가 되므로 중복 지원하지 않는다. |
| followingGunDoesNotAssignJokerToDeclarer() | 유지 | 주공이 끌A에 따라낸 끌3을 직접 콜한 신호로 읽지 않는다. |
| takesLoadedKingEvenWhenLaterPointThreatsRemain() | 유지 | 트 KQ가 실린 초구에 야당 A를 사용해 당장 점수 기회를 잡는다. |
| publiclyPlayedJokerOverridesEarlierGunSignal() | 유지 | 초구 무효 조커가 나왔으면 총 카드에서 추정한 조커 보유 가중치는 남지 않는다. |
