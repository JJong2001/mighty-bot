# mighty.ai.play.OperatingPlanTest

| 메서드 | 판정 | 근거 |
|---|---|---|
| cutsOnePointTrickWhenDeclarerLikelyHoldsSideTop() | 유지 | 초구 다리T를 요청한 주공이 막자리라 다리 회수 가능성이 크다. 삽T 한 점만 있어도 트A로 끊는다. |
| leavesTwoPointTrickForDeclarerToRuff() | 수정 | 끌A를 마이티로 덮던 전제를 끌Q 요청으로 바꿨다. 주공이 이미 다리를 못 따랐으므로 두 점이라도 간을 유도하고 A를 아낀다. |
| defersRuffAfterWeakDeclarerLeadAndFriendDiscard() | 유지 | 주공 삽2에 프렌드가 지정 끌K를 버렸다. 뒤에 야당 둘이 있어 낮은 주공 카드를 이길 수 있으므로 기루를 아낀다. |
| capturesWithPointWhenDeclarerHasDiscarded() | 유지 | 프렌드 끌4에 주공이 다리를 버렸다. 남은 자리가 야당뿐이므로 끌T로 지원한다. |
| returnsNoTrumpPrimaryFromHighCard() | 유지 | 풀다리 풀노가 명시된 상황에서 삽K로 이겨도 다리 T42 중 T를 우선 반환한다. |
| continuesEstablishedProbeWithoutSpendingMighty() | 수정 | 초구 다리 기루 선출을 끌A 후 다리K로 교정했다. K에 A가 나오지 않은 뒤 Q로 다시 찾을 때 프렌드는 6으로 따르는 기존 탐색 흐름이다. 첫 요청부터 Q인 경우와 다르다. |
| feedsOppositionTopTrumpAfterDeclarerLowersLead() | 수정 | 주공 삽 세 장과 트A 끌A 묻기를 삽 여섯 장과 다리 묻기로 교정했다. 뒤 야당 Q가 이길 때 앞 두 야당이 점수를 지원한다. 초구 조커 처리는 편을 공개하는 합성 조건이다. |
| developsBlockedPrimaryBeforeCashingSideEntries() | 유지 | 트Q로 회수한 뒤 조커로 K를 빼고 7로 A를 빼며 삽K로 돌아온다. 트9 승격까지 같은 패의 잔여 장수를 확인한다. |
| returnsDesignatedSuitAfterCashingAce() | 유지 | 엿노 트A프가 A로 이기고 남은 트86 중 8로 돌린다. 삽Q로 먼저 이겼다는 사실보다 지정된 문양의 반환을 본다. |
| reservesJokerAfterPrimarySuitIsEstablished() | 유지 | 삽 13장의 위치가 설명되면 남은 삽 정리와 트Q 요청 둘 다 가능하다. 트K에 선을 잃고 다리가 없을 때는 조커로 회수한다. |
| createsOppositionJokerOpportunityAfterMighty() | 유지 | 마이티 소진 뒤 트T와 A가 실린 구에서 무기루면 끌T, 짧은 J2면 J로 지원하고 조커를 직접 가졌을 때는 잡는다. |
| sharesJokerCallEvidenceWithOtherDefenders() | 유지 | 트A를 야당이 조커로 잡지 않은 공개 정보를 다른 야당도 사용해 다리A로 선을 잡은 뒤 총을 쏜다. |
| aceFriendCashesRunAndReturnsLow() | 유지 | 트T 요청을 A로 받고 K 승구를 더 얻은 후 85 중 높은 8을 돌리는 연속 수순이다. |
| keepsLowGuardForRepeatedNoTrumpPrimarySuit() | 유지 | 주공이 끌을 세 번 돌린 뒤 Q와 7을 함께 보호한다. 다른 야당이 이겨 트를 돌린 변형에서 다리를 버린다. |
| friendKeepsPointWhenDeclarerLeadsLowIntoUnseenTop() | 유지 | 기루 Q가 아직 보이지 않아 7 위로 9를 내고 점수 T를 아끼는 선택이다. |
| holdsTopTrumpWhenDeclarerLeadsWaterBeforeFriendActs() | 수정 | 끌A에 마이티를 낭비한 이력을 끌Q로 고쳤다. 주공 끌6을 뒤에서 프렌드가 처리할 수도 있지만 당장 무점수라 유일한 트A는 보존한다. |
| friendCashesSideAceAfterTrumpRunInsteadOfJokerLead() | 유지 | 다리 AK 뒤 주공까지 다리를 따르지 못했다. 조커로 기루를 더 돌리기보다 트A를 확보한다. |
| signalsDescendingTrumpEvenWhenOppositionIsWinning() | 유지 | 야당 J가 앞서 T로도 못 이긴다. 83 중 높은 8로 장수 신호를 주면서 점수를 보존한다. |
| splitNoTrumpSupportUsesMightyInOtherSuit() | 유지 | 다리K프의 끌 반환에 막자리 8이 이기면 마쪼와 A를 남긴다. 이미 마이티를 쓴 별도 수순에서 끌A 뒤 외부 상위 한 장과 편중을 구분한다. |
| firstFriendKeepsTenWhenSevenCanCompete() | 유지 | 초구프 후보가 끌2에 7로도 경쟁 가능하다. 불확실한 T 투자를 피한다. |
| waterFollowKeepsJokerWhenTrumpGuardAlreadySurvives() | 유지 | 마이티에 물패로 따르고도 K 또는 Q가 남은 위협을 버틸 수 있다. 조커를 버리며 중복 보호하지 않는다. |
| doesNotRuffWhenBothDeclarerAndFriendAlreadyLost() | 유지 | 막자리에서 양쪽 여당이 모두 졌다. 간으로 야당 선을 뺏지 않고 삽T를 지원한다. |
| takesFriendDiamondReturnWithKingInSpadeContract() | 수정 | 야당 셋의 무기루 뒤 외부 삽 장수를 설명하도록 주공의 트 두 장을 삽으로 바꿨다. 프렌드 반환에 다리K로 T J Q를 먹는다. |
| callsMiddleFriendBeforeCashingOwnTops() | 유지 | 삽Q 지정이면 낮은 삽2로 먼저 요청하고 강한 마쪼와 다리A를 남긴다. |
| avoidsGivingPointsToHigherTrumpBehind() | 유지 | 막자리 기루9 위로 이기는 수와 뒤에 A가 있을 때 8로 흘리는 수를 대조한다. |
| leadsRemainingSuitPointsIntoDeclarerVoid() | 유지 | 주공이 끌을 간한 기록이 있다. 끌만 남아 문양 선택은 없으며 A부터 내는 순서를 보호한다. |
| cashesFourTopDiamondsBeforeCallingMightyWithHeartTen() | 유지 | 다리 네 탑을 사용한 뒤 트A가 살아 있으면 T 호출, A가 버려졌으면 승격 K를 먼저 쓴다. |
| recoversFriendTrumpReturnWithJokerWhenAceCanOvertakeKing() | 유지 | 트K가 뒤 A에 지는 자리다. 마이티는 소진되어 조커로 선을 확보한다. |
| callsHeartAceAndShedsDiamondBeforeCashingRecoveryCards() | 유지 | 트A프에게 6으로 연결하고 트K로 돌아온 뒤 다리A 회수와 마쪼를 남겨 다리8로 먼저 맞는다. |
| keepsSafeJokerAgainstConcentratedLowTrumpsEvenWithDefenderBehind() | 유지 | 끌 기루에서 삽3을 직접 들고 있는지와 뒤 무기루 여부를 교차해 콜 위험이 사라진 경우에만 조커를 아낀다. |
| avoidsMightySuitAfterCashingLastTrump() | 유지 | 초구프가 트 AK를 쓴 뒤 주공에게 삽을 돌려 마이티를 강제로 쓰게 할 이유가 없다. |
| ruffsWithKingOnNinthToAvoidFeedingItToOutstandingAceOnTenth() | 수정 | 주공이 아닌 자리가 마이티를 쓴 솔을 마이티프로 바꿨다. 9구 삽K로 이겨야 10구 외부 A에 점수를 내줄 위험이 줄어든다. |
| firstFriendBalancesOpeningPressureAgainstLaterDefense() | 유지 | 풀노 초구 끌6에 K를 보존할 수 있는 8과 점수로 압박할 Q를 각각 확인한다. 이후 수비 자원이 다른 두 경우다. |
| callsDiamondAceBeforeSpendingMightyOnClubOperatingHand() | 유지 | 끌 AK 주력 외에 다리35가 있다. 다리A를 먼저 요청해 마이티를 끌 회수에 사용할 기회를 남긴다. |
| leadsOnePointWhenAnotherCanComeAfterDeclarer() | 유지 | 앞서 트T와 K가 야당에 들어갔다. 곱삽은 추가 두 점이면 실패하며 엿삽은 세 점이 필요하다. 끌T 선출의 손익이 다르다. |
| leavesSecondPointThreatBehindDeclarer() | 유지 | 끌A에 Q까지 더하면 주공이 간으로 가져갈 수 있다. 뒤 점수 가능성이 사라지는 반례까지 확인한다. |
| choosesWhetherToStartPressureFromTheSecondSeat() | 유지 | 주공이 없는 끌에 다리T를 지원할 수 있는 패와 공약 이력상 보호할 트 AQJ를 가진 패를 대조한다. |
