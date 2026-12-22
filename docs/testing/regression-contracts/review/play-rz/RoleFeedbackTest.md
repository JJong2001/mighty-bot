# mighty.ai.play.RoleFeedbackTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| noQueenStacking() | 유지 | 야당 J에 Q까지 겹치지 않고 삽5로 따르는 경우다. |
| noAceStacking() | 유지 | 동료 JQ가 이미 나온 구에 긴 삽A까지 보태면 후속 방어가 사라진다. |
| shortHoldingPressures() | 유지 | 삽 J5의 짧은 야당은 앞에서 무점수 선에 J로 압박한다. |
| shortAceStillReserved() | 유지 | 삽 A5는 단독 승리 가치가 높아 같은 길이라도 A를 남긴다. |
| longKingDefense() | 유지 | 삽 KJ54는 K와 J를 모두 방어에 쓸 여지가 있어 4부터 소진한다. |
| usesJackAgainstTen() | 유지 | 주공 T를 넘는 J가 있으므로 K는 아낀다. |
| usesKingAgainstQueen() | 유지 | 주공 Q를 넘으려면 J가 아닌 K가 필요하다. |
| friendReturnsBeforeMighty() | 유지 | 삽K로 초구를 잡은 마쪼프가 다리7을 반환해 기루를 돌린다. |
| earlyReturnNotBlockedByOwnLastTrump() | 유지 | 같은 상황에 다리2뿐이어도 초기 탈기를 지원한다. |
| friendCapturesReturnedSuit() | 유지 | 트 A3 프렌드는 일반 A로 잡아 마이티를 남긴다. |
| joinsFirstFriend() | 유지 | 초구프 미정일 때 삽2에 삽K로 참여해 승리 기회를 잡는다. |
| feedsDecisivePoint() | 유지 | 홉트솔은 야당 2점이면 실패하므로 막자리 K를 A에 싣는다. 솔 입찰 검증은 아니다. |
| declarerAceOpening() | 수정 | 트 물패 여섯 장이던 곱트에 AKQ를 보완해 끌A 선취 원리를 유지한다. |
| declarerRecoversActualEnemyWinner() | 수정 | 곱삽 주공 삽 AJT9854 트A 끌 T3에서 끌T를 마이티프에게 맡긴다. 삽2 반환에 Q·6·7이 나오면 막자리 A로 이긴 후 빵을 쏠 수 있다. 기존 삽 A4 및 중간안 AT9854는 외부 물패와 마쪼 때문에 낙찰·선 회수 계획이 빈약했다. |
| mightyFriendSecuresGunConnection() | 유지 | 풀노 주공이 끌A 후 콜을 했으므로 마이티프가 즉시 선을 잇는다. |
| doesNotTreatOpeningQueenAsSecuredWithMightyUnseen() | 유지 | 뒤 마이티가 가능한 트Q는 승리 확정이 아니다. 합법 행동까지 본다. |
| pointHeavyOppositionFeedsSecuredAlly() | 유지 | 막자리에서 야당 마이티에 점수를 하나 보태는 합법 53장 사례다. |
| declarerTakesUnsecuredFriendReturn() | 유지 | 기루A 승자가 다시 6을 반환한 공개 신호로 같은 편을 추정하며 K로 선을 잡는다. |
| mightyCapturesOpeningAfterOpponentJack() | 유지 | 주공 끌2에 야당 J가 나왔으므로 프렌드는 불확실한 Q보다 마이티로 잡는다. |
| doesNotRuffDeclarerAce() | 유지 | 주공 끌A에 간을 치지 않고 트 연속 점수의 T를 지원한다. |
| allowsForcedRuff() | 유지 | 기루 열 장인 극단 손은 주공 A에도 간 외 선택지가 없다. |
| friendFeedsPointBeforeWater() | 유지 | 주공 끌A에 외부 트T를 보태 기루2를 남긴다. |
| friendReturnsOrdinaryTrumpAfterMightyOnTrump() | 유지 | 마이티로 삽2를 받은 뒤 삽7로 반환하며 조커는 보존한다. |
| earlyMightyFriendReturnsOrdinaryTrumpWithOrWithoutJoker() | 유지 | 앞선 트A와 마이티 선점 뒤 삽7 반환은 조커 유무에 따라 바뀌지 않는다. |
| offSuitWaterPreservesBothJokerAndTrumpControl() | 유지 | 야당은 초구 마이티에 비기루 물패를 버려 조커와 삽A를 모두 지킨다. |
| extraTrumpDoesNotForceJokerDump() | 유지 | 기루 한 장이 추가돼도 무효인 초구에 조커를 버릴 필요가 없다. |
| feedsIntoPotentialAceAttack() | 유지 | 야당이 트 없이 주공 K를 상대하므로 가장 낮은 간으로 승리 기회를 만든다. |
| preservesTheHighestClubDefenseWhileSupportingTheTrick() | 유지 | 닷끌 공개 뒤 주공의 끌을 견제하려고 K를 남긴 채 동료 마이티에 J 또는 트A를 보탠다. |
| solidTrumpsCallJokerOnWater() | 유지 | 삽 AKQJ가 있어 기루 승구에 조커프를 부를 필요 없이 외부 물패로 호출한다. |
| declarerUsesTopInsteadOfTemporaryWinner() | 유지 | 뒤의 Q 가능성 때문에 임시 승리인 삽J나 T 대신 K로 회수한다. |
| firstFriendLastSeatUsesQueen() | 유지 | 초구 막자리 트J는 Q면 충분해 A를 남긴다. |
| revealedFriendLastSeatUsesQueen() | 유지 | 이미 공개된 프렌드라도 마지막 자리면 같은 Q 승리가 가능하다. |
| openingDoesNotGiveKingQueenToMightyFriend() | 유지 | 삽 기루의 다리 KQ는 마이티 아래 일반 탑이라 둘 다 보호한다. |
| queenDoesNotLeadIntoOutstandingKing() | 유지 | 삽K가 외부에 있을 때 Q부터 내면 기루 승격 기회를 잃는다. 강제 솔 수순이다. |
| pointHeavyOppositionSupportsOrTriesToTakeTheCurrentTrick() | 유지 | 야당의 트J 선에 막히지 않은 점수 지원이나 실제 승리 간만 허용한다. |
| friendFrontSeatStillUsesAce() | 유지 | 앞자리 프렌드는 뒤 K를 경계하여 Q 대신 트A를 낸다. |
| doesNotSpendMightyOverDeclarersTrumpKingWithOrdinaryAceAvailable() | 유지 | 기루 K가 이미 앞서고 프렌드가 A를 가진 경우 마이티를 먼저 소진하지 않는다. A 강제 검사가 아니다. |
| preservesMightyOnAllHonourProbes() | 수정 | 초구 기루 선출을 없애고 끌A 뒤 2구의 K 탐색과 Q·J 마이티 요청을 구분한다. |
| oppositionRuffsWhenTheVisiblePartnerCardCannotWinThenAttacksDiamonds() | 유지 | 실제 삽2 간이 이긴 뒤에만 다리 공격을 확인한다. 인위적인 묻기와 프렌드 지정은 플레이 조건이다. |
| noTrumpCallUsesMightyInsteadOfNumber() | 유지 | 풀노에서 다리4로 요청했을 때 낮은 숫자로 숨으면 회수 경로가 막힌다. |
| twoSpadeMightyFriendAnswersCall() | 유지 | 삽 A3 마이티프는 곱노 삽2에 3으로 흘리지 않고 A로 선을 잇는다. |
| establishedTopStillProtected() | 유지 | 다리A는 이미 확정 승리라 같은 풀노라도 마이티를 아낀다. |
| noTrumpFriendCashesLongTopSuit() | 유지 | 마이티로 잡은 노기루 프렌드는 트 AKQJ를 직접 사용해 승구를 돕는다. |
| oppositionPressuresMightyFriendWithAce() | 유지 | 야당 트A로 주공 K를 넘어 뒤의 마이티를 압박한다. |
| attacksAcrossSuitsAndRanks() | 유지 | 세 문양의 T·J·Q 선에 바로 위의 한 장을 내는 초구 공격을 비교한다. |
| attacksOpeningTenWithSmallestWinner() | 유지 | 트T에 J가 이길 수 있어 K와 A까지 노출할 이유가 없다. |
| ruffsDeclarerInsteadOfDonatingPoint() | 유지 | 트 T2로 간할 때 A2와 달리 T는 이후 보장 승구가 아니므로 점수간한다. |
| shortTrumpPressuresLowAllyLead() | 유지 | 삽 T2의 T가 동료 5를 넘어가면서 압박할 수 있다. |
| capturesDeclarerKingAtLastSeat() | 유지 | 막자리 삽A로 주공 K를 확실하게 잡는다. |
| jokerPreservesTwoTrumps() | 유지 | 삽A 공격에 조커로 이기면 Q9 두 기루를 남길 수 있다. |
| doesNotRuffEnemyJoker() | 유지 | 이미 나온 적 조커에는 삽23 간이 이기지 못한다. |
| feedsAlliedRuff() | 유지 | 야당의 삽3 간에 트 JQ 중 한 점을 싣는다. |
| supportsSideBeforeDeclarerActs() | 유지 | 초구 마이티를 압박하는 연결 Q 선출은 일반 J 우선과 구분한다. 특정 Q는 기존 수순이다. |
| jokerFriendAnswersSideCall() | 수정 | 초구 끌A의 승자 계산도 실제 곱노에 맞췄다. 2구 트3 요청에는 불확실한 Q 대신 조커를 사용한다. |
