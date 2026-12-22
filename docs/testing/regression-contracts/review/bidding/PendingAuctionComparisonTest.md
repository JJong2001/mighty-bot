# mighty.ai.bidding.PendingAuctionComparisonTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| comparesOpeningAndBeforeKittyStagesWithoutTreatingThemAsTheSameBid() | 유지 | 13·16번 삽Q/K의 닷노·닷끌 개시와 106번 닷노 낙찰 고정 후 엿끌 변경을 분리한다. 18번 트 높이, 11번 다리·삽도 동일 배분이다. |
| comparesSameSuitRaisesWithPassAfterAStandingBid() | 유지 | 4~7번은 상대 닷 문양과 내 엿 동문양, 9번은 13다리와 내 닷끌의 기회비용을 무조건 배분으로 비교한다. |
| comparesPassAndRaisesAgainstAStandingBidderWithAQualifyingHand() | 수정 | 4~7번은 입찰 가능 상대만 남기며 9번 13다리는 자격 필터가 없다. 9번도 적격 표본으로 표시한 로그를 교정했다. |
| comparesTheUnresolvedNoTrumpCompetitionAndOpeningChoices() | 유지 | 14·15번 끌과 다리 AK7의 닷노·닷삽 및 20·22번 상대 끌 뒤 엿노·덜노 경쟁 손익을 분리한다. |
| comparesHigherStandingAndIndependentOpeningCases() | 유지 | 23번 선 덜끌은 극단 실험이다. 24번 엿트 대 닷노와 27·28·30번 선입찰도 선택을 강제하지 않고 비교한다. |
| comparesTheAdditionalRecoveryAceAndTheObservedThirdBid() | 유지 | 3번 트A 추가 시 닷노와 닷삽 비교, 5번 상대 닷다리 뒤 닷노와 패스의 별도 분기다. |
| compareLaterHeartContestsAfterTheCanonicalNoTrumpOpening() | 유지 | 내 닷노 뒤 엿트에 엿노·곱삽, 엿노 뒤 곱트에 곱노·덜다리를 같은 입찰 시점에서 비교한다. |
| comparesCostlyResponsesWithEnoughCredibleRivalHoldings() | 유지 | 15번 24쌍은 기존 묶음을 포함하므로 독립 검증이 아니다. 23번 끌 7~9장 집중 배분은 자연 분포와 구분한다. |
| comparesTheLastCostlyResponseAfterARealEighteenHeartBid() | 유지 | 115번 덜트 상대를 트 KQJT9876 끌 A3으로 고정해 덜노와 홉삽의 실칩 차이를 16쌍에서 확인한다. 선택 강제는 없다. |
