# mighty.ai.play.DevelopmentRecoveryTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| jokerRecoveryRemainsCallVulnerableUntilGunIsAccountedFor() | 수정 | 총이 밖이고 마이티가 빠진 뒤 끌A까지 쓰면 조커가 호출 위험에 노출된다. 조커 경로가 실제로 생성됐는지도 확인해 빈 목록 통과를 막았다. |
| keepReturnAceWhenItIsTheOnlyUsableRouteToDevelopedCards() | 유지 | 트K234를 개발할 선을 끌A로 되찾을 수 있어 트2 탐색이나 트컴을 우선한다. |
| noDevelopmentDoesNotJustifySavingAceIndefinitely() | 유지 | 트K 단독은 승격 후 이어갈 트가 없어 끌A 보존을 강제할 이유가 사라진다. |
| ordinaryAceReturnIsConditionalRatherThanGuaranteed() | 유지 | 트2 탐색 뒤 끌A는 끌이 돌아올 때만 선을 되찾는 조건부 수단이다. |
| drawsTheOpposingTrumpWhenAnotherTrumpRemainsForRecovery() | 유지 | 삽Q로 외부 J를 걷어도 삽7이 남아 다음 간이 가능하다. |
| keepsTheLastTrumpForRecoveryEvenWhenItCouldDrawTheOpposingTrump() | 유지 | 마지막 삽T까지 소진하면 끌 수순에서 선을 잃은 후 간으로 돌아올 수 없어 끌3을 먼저 시도한다. |
| keepsTheTopTrumpWhenTheOutstandingTrumpIsMoreLikelyWithFriend() | 유지 | 두 야당의 삽 부재와 프렌드의 삽 연속 선출을 본 뒤 마지막 삽을 무조건 적으로 가정해 Q를 쓰지 않는다. |
| declarerCanProcessALosingPointThroughKnownFriendRuff() | 유지 | 프렌드가 트에 간한 이력과 남은 삽 하한으로 트J를 간으로 처리할 경로를 확인한다. |
