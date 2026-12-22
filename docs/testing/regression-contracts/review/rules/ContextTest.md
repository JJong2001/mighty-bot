# mighty.game.observation.ContextTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| acceptsActiveSixPlayerSeats() | 수정 | 좌석5 주공은 미공개로 시작하고 프렌드인 경우 트T로 1구를 잡은 이력을 제공해 공개 시점을 맞췄다. |
| rejectsRestingDeclarer() | 유지 | 휴식자2는 주공이 될 수 없다. |
| rejectsRestingRevealedFriend() | 유지 | 공개 프렌드가 휴식자라면 여당 좌석이 잘못된다. |
| rejectsDeclarerAsRevealedFriend() | 유지 | 좌석0이 주공 겸 공개 프렌드가 되는 사례를 막는다. |
| acceptsUnrevealedAndNoFriendStates() | 유지 | 미공개와 노프렌드는 둘 다 유효하지만 다른 상태다. |
| initialContextUsesDeclarerAsLeaderAndZeroCapturedPoints() | 유지 | 좌석5 주공이 첫 선이며 획득 점수는 모두 0이다. |
| derivesLeaderAndCapturedPointsFromHistory() | 유지 | 트T와 끌T로 각 1점을 가져간 뒤 2구 승자3이 선이다. |
| protectsHistoryFromExternalChanges() | 유지 | 이력 입력을 삭제해도 2구와 좌석5의 1점이 유지된다. |
