# mighty.application.bidding.BiddingServiceTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| submitsChosenActionWithoutChangingPreviousState() | 유지 | 임의 정책의 닷삽을 한 번 제출하고 이전 이력을 보존한다. 저점 패의 전략은 검증하지 않는다. |
| rejectsIllegalPolicyChoice() | 유지 | 닷삽에 닷트라는 동수 응수를 반환한 정책을 서비스 경계에서 막는다. |
| submitsEligibleDealMiss() | 유지 | 저점 6칩 선언을 종료 결과로 전달한다. |
| rejectsIneligibleDealMiss() | 유지 | 저점이어도 5칩이면 서비스에서 딜미스를 거절한다. |
| rejectsMissingPolicyAction() | 유지 | 판단 누락을 임의 패스로 바꾸지 않고 계약 위반을 알린다. |
