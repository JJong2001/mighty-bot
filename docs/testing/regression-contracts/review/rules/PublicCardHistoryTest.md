# mighty.game.observation.PublicCardHistoryTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| includesCurrentTrickWithoutLosingCompletedOrder() | 유지 | 완료 10장과 현재 다리23을 순서대로 합쳐 현재까지의 12장만 센다. |
| preservesWhoActuallySubmittedCard() | 유지 | 끌A는 1이 냈고 다리3은 3이 냈다는 공개 주체를 보존한다. |
| pastSnapshotDoesNotIncludeLaterCards() | 유지 | 1구 종료 시점에 이후 트A와 다리2가 섞이지 않는다. |
| returnedCollectionsCannotBeChanged() | 유지 | 현재와 과거 카드 집합 모두 외부 변경을 막는다. |
| laterMutationOfInputsDoesNotAlterObservation() | 유지 | 원본 삭제 후 완료 열 장과 현재 한 장은 유지된다. |
