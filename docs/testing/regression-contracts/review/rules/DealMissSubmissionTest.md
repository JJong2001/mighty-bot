# mighty.game.bidding.DealMissSubmissionTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| acceptsOpeningDealMissInBothFormats() | 유지 | 두 형식에서 저점 첫 선언은 즉시 종료되며 원래 상태는 유지된다. |
| dealMissOverridesExistingOffer() | 유지 | 삽13이 있어도 다음 자리의 유효한 딜미스가 결과를 대체한다. |
| rejectsWrongTurnAndUncheckedSubmission() | 유지 | 없는 차례나 손패 검증 누락은 이력에 남기면 안 된다. |
| rejectsIneligibleDeclaration() | 유지 | 잔고5·트A 포함·장수 부족은 각각 독립적인 거절 근거다. |
| rejectsPreviousBidder() | 유지 | 삽13을 이미 불렀으면 다음 차례가 와도 딜미스 불가다. |
| rejectsAfterCompletion() | 유지 | 풀끌 및 딜미스 후 선언·패스는 이미 종료된 상태다. |
| ordinaryActionsUseExistingValidation() | 유지 | 손패가 제공돼도 같은 높이 트13 응수는 불가하고 패스는 차례를 넘긴다. |
