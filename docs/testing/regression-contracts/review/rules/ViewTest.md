# mighty.game.observation.ViewTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| acceptsDeclarerAsOpeningActor() | 유지 | 주공0은 빈 초구에서 행동할 수 있다. |
| acceptsNextParticipantAfterOpeningPlay() | 유지 | 0이 끌2를 낸 뒤 1의 차례다. |
| acceptsActorAfterSkippingRestingSeat() | 유지 | 0·1 제출 뒤 휴식2를 건너뛴 3이 행동한다. |
| acceptsLastParticipantInTrick() | 유지 | 네 장 제출 뒤 마지막 참가자5가 남는다. |
| wrapsActingTurnAcrossTableBoundary() | 유지 | 주공5 개시 다음은 경계를 돌아 0이다. |
| rejectsRestingActor() | 유지 | 0·1 뒤 휴식2의 관측 생성을 막는다. |
| rejectsActiveParticipantWhoseTurnHasNotCome() | 유지 | 동일 상황에서 4도 아직 차례가 아니다. |
| rejectsInvalidSequenceEvenWhenActorFollowsLastSubmitter() | 유지 | 마지막 제출자3 다음이 4여도 1이 빠졌으면 전체가 무효다. |
| rejectsSequenceStartingFromWrongLeader() | 유지 | 주공0인데 1부터 시작한 이력은 다음 차례가 맞아도 무효다. |
