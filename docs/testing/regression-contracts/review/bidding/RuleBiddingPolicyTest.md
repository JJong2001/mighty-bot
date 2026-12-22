# mighty.ai.bidding.RuleBiddingPolicyTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| testsOneLegalLevelAboveAnOperationalCeiling(String, Trump, int, Trump, int)[1] | 유지 | 다리 AKQJ와 마이티로 상한 위 덜노까지 비교하되 곱트에는 곱노가 실제 선택이다. |
| testsOneLegalLevelAboveAnOperationalCeiling(String, Trump, int, Trump, int)[2] | 유지 | 트 KQ642는 덜트 후보 탐색 자격까지 있어도 상대 곱다리에는 패스한다. |
| comparesSeventeenNoTrumpWithSolidMainAndSeparateJokerFriendWin() | 유지 | 다리 AKQJ와 조커프 지원으로 엿노 적격과 곱노 도전 가능성을 구분한다. 닷다리 개시도 허용한다. |
| pricesSixteenNoTrumpWithTwoSourcesAndOneDevelopableSuit(String, int, boolean)[1] | 유지 | 삽 AQ8에 끌AK와 마쪼가 있어 닷노 개시 후 엿트에 엿노를 허용한다. |
| pricesSixteenNoTrumpWithTwoSourcesAndOneDevelopableSuit(String, int, boolean)[2] | 유지 | 삽 AKQ2의 강한 회수로 닷삽·엿노를 모두 고려하고 엿트에 엿노로 응수한다. |
| pricesSixteenNoTrumpWithTwoSourcesAndOneDevelopableSuit(String, int, boolean)[3] | 유지 | 삽 AJ8은 Q가 없어 T 이하 승격에 비용이 더 들어 엿트 상대 패스를 기존 동작으로 보존한다. |
| opensAndCompetesOnlyToFifteenNoTrumpWithDevelopableSuits(String)[1] | 유지 | 삽 K3과 끌 AKJ2 조커로 상대 닷끌에 닷노를 선택한다. 첫 입찰 닷끌과 경쟁 상한을 구별한다. |
| requiresBothDevelopmentAndReentry(String)[1] | 유지 | 끌 AKT2는 QJ가 모두 없어 조커 한 번으로 T가 탑이 되지 않는다. |
| requiresBothDevelopmentAndReentry(String)[2] | 유지 | 삽 AQ53과 트 AK32에 조커가 없을 때 이 개발 경로로 노기루 자격을 부여하지 않는다. |
| comparesJokerSweepAgainstSuitedBid(String, Trump)[1] | 유지 | 삽 Q3과 트 JT9는 부족해도 끌 AKJ2 조커로 닷노와 닷끌을 비교한다. |
| comparesJokerSweepAgainstSuitedBid(String, Trump)[2] | 유지 | 삽43과 트498로 외부가 더 약해지면 끌 AKJ2를 기루로 두는 닷끌을 택한다. |
| comparesFriendProspectWithTakingContract(String, int, int, Trump)[1] | 유지 | 닷끌 뒤 트 AK32는 엿트도 가능하지만 재공격에는 그만한다. 패스와 엿노도 허용한다. |
| comparesFriendProspectWithTakingContract(String, int, int, Trump)[2] | 유지 | 엿끌 뒤 트 AKQ2와 삽AK53의 회수로 엿노를 비교해 선택한다. |
| comparesFriendProspectWithTakingContract(String, int, int, Trump)[3] | 유지 | 같은 트 AKQ2에서 마이티 대신 조커를 들면 마이티프를 기대하며 엿노를 택한다. |
| comparesFriendProspectWithTakingContract(String, int, int, Trump)[4] | 유지 | 곱끌에서 덜노·덜트 양쪽을 허용하는 고비딩 비교다. 일반적인 덜트 개시 근거는 아니다. |
| comparesFriendProspectWithTakingContract(String, int, int, Trump)[5] | 유지 | 선 덜끌은 드문 스트레스 입력이라 패스 또는 덜노로 제한하는 현 동작만 보존한다. |
| comparesFriendProspectWithTakingContract(String, int, int, Trump)[6] | 유지 | 마쪼와 트 AKQ2로 닷끌에 닷노·엿트 모두 허용한다. 한 가지 신호를 강제하지 않는다. |
| comparesFriendProspectWithTakingContract(String, int, int, Trump)[7] | 유지 | 곱끌에 마쪼와 트 AKQ2로 곱노를 택해 높은 상대의 지원 또는 독립 회수를 기대한다. |
| recognizesSideOpeningWithoutCountingIndependentRecovery() | 유지 | 트 여섯 장에 삽K는 초구지만 사이드 A가 아니다. 삽Q로 바꾸면 진입이 사라진다. |
| openingFollowsMightySuitWhenTrumpChanges() | 유지 | 삽 기루에서는 다리A가 마이티라 다리K가 일반 탑으로 엿삽 상한의 초구를 맡는다. |
| scatteredTopRunsAndJokerContestSixteenClubsWithSixteenNoTrump() | 유지 | 다리 AK 트A 끌AK 조커는 일반 탑 다섯 장으로 엿끌에 엿노를 택한다. 같은 문양 경보와 분리한다. |
| measuresSameSuitCompetitionUsingPublicBidAndActualFriendInEachDeal() | 유지 | 엿끌에 끌 KQJ72로 곱끌을 경쟁한 32배분에서 상대의 실제 역할별 차이를 비교한다. 고정 실험의 순위로 한정한다. |
| shortHeartResponseEndsWhenTheAuctionMovesBeyondTheHand() | 유지 | 트 AK32로 엿트를 부른 뒤 엿노 또는 다른 곱문양을 받으면 패스해 추격을 중단한다. |
| passesRatherThanContestingSixteenClubsWithMightyAndFiveClubs() | 유지 | 마이티와 끌 KQJ72만으로 엿끌을 넘기면 깊은 끌 야당을 만날 위험이 있어 패스한다. |
| pricesNoTrumpWhenOpponentBidTheRunningSuitWithoutALegalSuitedCandidate(int, String, int)[1] | 유지 | 상대 엿트와 내 트 AK32가 겹쳐 엿노와 패스의 32배분 비교 및 실전 패스를 보존한다. |
| pricesNoTrumpWhenOpponentBidTheRunningSuitWithoutALegalSuitedCandidate(int, String, int)[2] | 유지 | 트 AKQ2로 강화해도 상대 곱트라 같은 문양 경쟁 위험이 크다. 패스는 이 고정 패의 판단이다. |
| comparesSupportOrLimitedLossWithLettingBidderPlay(String, Trump, int, Trump)[1] | 유지 | 상대 곱다리 뒤 삽KQ 끌 AK42 조커는 곱노·패스를 실제 비교하되 결론은 강제하지 않는다. |
| comparesSupportOrLimitedLossWithLettingBidderPlay(String, Trump, int, Trump)[2] | 유지 | 선 덜끌에 다리 AK42 마쪼로 덜노·패스 비교를 확인한다. 비현실적인 높이의 경계 입력이다. |
| comparesSupportOrLimitedLossWithLettingBidderPlay(String, Trump, int, Trump)[3] | 유지 | 상대 곱다리와 내 트 AKT742는 덜트 방어와 패스 손실을 비교한다. 32쌍 실험과 실제 선택을 구분한다. |
| takesTheSmallerLossEvenIfContractUsuallyFails() | 유지 | 덜트 실패 손실이 패스보다 작을 때만 경쟁한다. 합성 정산이므로 실제 실패 금액을 산출하는 검사는 아니다. |
| keepsNoTrumpAndSuitCeilingsSeparate() | 유지 | 삽 AKJ72는 삽 엿 상한과 닷노 진입이 다르다. 닷트에는 패스도 허용하며 엿끌에는 패스한다. |
| doesNotOpenAtCeiling() | 수정 | 닷만 검증하는데 닷노를 강제한다는 제목과 중복 엿 부정문을 정리했다. |
| nominalBidChoiceDoesNotDependOnChipBalance() | 유지 | 상대 잔고와 팟이 없는 명목 비교에서 내 6칩과 40칩을 비교한다. 실제 테이블 잔고 효과를 금지하지 않는다. |
| comparesMoreDealsForUncertainBids() | 유지 | 삽 AT96과 끌 J842의 10바닥에서 불확실하면 100바닥에 첫 표본을 포함한다. 평균 역전은 고정 시드 회귀다. |
| pairedUncertaintyDoesNotTreatSharedKittyVarianceAsBidVariance() | 유지 | 공통 바닥 편차를 제거해 +30·−10과 +40·0의 불확실성 차이를 양방향에서 본다. |
| confidentlySeparatesConsistentPairedScores() | 유지 | 열 바닥 모두 10씩 우위면 비교를 끝내고 자기 자신과는 우열을 정하지 않는다. |
| flexibleSpecialsEnterNoTrumpWithoutLongSuit() | 수정 | 다리K와 트AQ는 같은 문양 KQ가 아니다. 실제 보유에 맞춰 제목을 고치고 마쪼 닷노 개시 및 엿끌 패스를 확인한다. |
| competesInNoTrumpWithTwoExtendableSuitsAndBothSpecials(String)[1] | 수정 | 끌 AK7의 삽 AJ93 변형은 초구프와 마쪼로 Q를 빼는 곱노도 가능하다. 패스만 강제하던 조건에 곱노를 추가했다. |
| competesInNoTrumpWithTwoExtendableSuitsAndBothSpecials(String)[2] | 수정 | 다리 AK7형의 덜트 응수 실례가 있으므로 불가능하다는 주석을 지웠다. 덜트 이후는 합법성만, 앞선 곱트까지는 선택을 검사한다. |
| infersOutsideHonorFromPublicBidAndOwnControls(String, Trump, String)[1] | 유지 | 덜트 상대에 트A를 쥐었으니 트K를 추론하며 묻은 K와 자기 입찰은 제외한다. |
| infersOutsideHonorFromPublicBidAndOwnControls(String, Trump, String)[2] | 유지 | 다리A가 있을 때 덜다리 상대의 다리K를 추론해 문양 일반화를 본다. |
| infersOutsideHonorFromPublicBidAndOwnControls(String, Trump, String)[3] | 유지 | 트AK를 보유하면 상대 덜트의 다음 상위는 Q다. 엿트에는 동일 확신을 금지한다. |
| comparesTheBiddersHonorWithTheUsualFriendAfterKitty(String, String)[1] | 유지 | 바닥 다리246을 그대로 묻고 트3과 끌AK를 지켜 덜트 상대 트K와 연결한다. |
| comparesTheBiddersHonorWithTheUsualFriendAfterKitty(String, String)[2] | 유지 | 다리2JQ면 삽Q는 참고 대안이다. 마이티와 끌A 보존 및 실제 호출 가능성을 본다. |
| comparesTheBiddersHonorWithTheUsualFriendAfterKitty(String, String)[3] | 유지 | 트K가 바닥에 나오면 그 카드를 지정하면 안 된다. 트Q 단일 강제 없이 합법 전환을 본다. |
