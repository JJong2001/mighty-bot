# mighty.ai.play.PlayFeedbackRegressionTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| cashesPrimaryBeforeCallingMighty(String, String, String)[1] | 유지 | 닷노 끌AK에 Q가 빠지면 J가 승격돼 마이티를 찾기 전에 J를 이어 간다. |
| cashesPrimaryBeforeCallingMighty(String, String, String)[2] | 유지 | 끌K에 4가 따라 Q가 남으면 J를 내주지 않도록 끌컴으로 뽑는다. |
| cashesPrimaryBeforeCallingMighty(String, String, String)[3] | 유지 | 트AK로 Q를 빼면 문양을 바꿔도 J로 자력 승구를 잇는다. |
| cashesPrimaryBeforeCallingMighty(String, String, String)[4] | 유지 | 트K에 4가 나오고 Q가 남아 트컴으로 마지막 상위를 제거한다. |
| sweepsOneBlockerBeforeOppositionCanCallJoker(String, String, int, boolean)[1] | 유지 | 닷노 트J가 앞서 버려지고 A가 나가 K만 Q를 막으면 총을 맞기 전 트컴을 시도한다. |
| sweepsOneBlockerBeforeOppositionCanCallJoker(String, String, int, boolean)[2] | 유지 | 앞선 버림이 총이면 트KJ가 남아 있어 트2로 먼저 살핀다. |
| sweepsOneBlockerBeforeOppositionCanCallJoker(String, String, int, boolean)[3] | 유지 | 엿노에서는 트J가 빠진 뒤 주력 개발을 지속하는 트2와 트컴을 모두 인정한다. |
| playsTopThenJokerBeforeSpendingMightyAfterFriendReturns() | 유지 | 다리A프의 반환을 K로 잡은 뒤 트A부터 쓰고 K가 남으면 트컴한다. 마이티는 회수용으로 남긴다. |
| preservesJokerAfterOrdinarySideSupportOnLowTrumpLead() | 유지 | 조커프가 삽K로 한 구 돕고 다리2를 돌린 이력이 있다. 이후 낮은 다리7에 조커를 또 요구한다고 단정하지 않는다. |
| preservesJokerWhenNoTrumpDeclarerContinuesDisclosedPrimary() | 유지 | 닷끌에서 풀노로 바뀌었고 트A로 돕고 트를 반환한 상태다. 주공이 끌3으로 주력을 이어 갈 때 조커의 즉시 소모를 피한다. |
| disclosedNoTrumpPrimaryStillUsesRequestedMightyBeforeAce() | 유지 | 트에서 닷노로 바뀐 뒤 야당의 트3에 마이티프가 마이티부터 사용해 주력 트A를 다음 수에 남긴다. |
| waitsForBehindDeclarerOnOppositionSideLead() | 유지 | 닷다리에서 야당의 끌4에 주공이 뒤에 있고 간할 기루가 충분하므로 마이티를 먼저 쓰지 않는다. |
| stillTakesOrdinarySideMasterBeforeBehindDeclarer() | 유지 | 뒤에 주공이 있어도 끌A3이면 일반 A로 야당의 끌4를 잡고 마이티를 보존한다. |
| usesMightyRatherThanGivingForcedPointsWhileWaiting() | 유지 | 끌T 단장에 다른 패도 점수뿐인 프렌드는 T를 잃을 위험을 피해 마이티로 잡는다. |
| continuesDrawingScatteredTrumpsWhenLengthIsSufficient() | 유지 | 삽 상위 여럿과 마쪼가 빠지고 주공 삽23456이 남아 낮은 기루로 산개한 잔여 기루 제거를 시도한다. |
| remainingFriendMightySupportsDrawingEvenWithShortOwnTrump() | 유지 | 주공 삽89에 살아 있는 마이티프가 있으면 기루 압박이 가능하다. 조커프가 이미 조커를 썼다면 같은 압박 근거가 없다. |
| jokerSweepCanEstablishOwnLowTrumpAfterMasterRun() | 유지 | 마이티와 삽K가 소진돼 야당의 삽A7 조커에서 조커로 기루를 줄여 7을 승격할 가능성을 검사한다. |
| spendsConnectedPointRuffInsteadOfSacrificingItsOnlyLowCover() | 유지 | 삽T와 K 소진 후 삽JQ가 같은 상위에 막혀 있다. 트A를 Q로 간해 연결 서열을 알리고 유일한 받침 7을 지킨다. |
| supportsOpeningWithWaterRuffBeforeMighty() | 유지 | 주공 초구 끌8에 끌 없는 마이티프가 비점수 다리로 간해 마이티를 아끼는 기본 운영이다. |
| openingWaterRuffReturnsTrumpOnlyAfterItActuallyWins() | 유지 | 끌8에 다리2로 실제 이긴 뒤 기루를 돌리는 기본선을 확인한다. 후속 교차 간은 별도 심화 전략이다. |
| doesNotFeedConnectedPointsToDeclarerOpeningKing() | 유지 | 곱노 삽K 초구에 야당 삽JT4는 이길 수 없어 4를 내고 두 점을 보존한다. |
| doesNotStackPointTrumpsWhenAnotherOpponentAlreadyPresses() | 유지 | 트2에 야당 T가 이미 압박했으므로 트5JK에서 5로 따르고 점수 중첩을 피한다. |
| stillPressesBelowOwnAnchorAfterAnInterveningRankWasSpent() | 유지 | 트Q가 간으로 소진돼 J와 K가 연결된 상황에서는 어느 쪽이든 점수로 압박하며 5로 물러서지 않는다. |
| pressesWithJackFromThreeTrumpsRegardlessOfSpecialFriend(boolean)[1] | 유지 | 마이티프를 찾는 낮은 트2에는 야당이 트5JK 중 J로 압박해 K를 남긴다. |
| pressesWithJackFromThreeTrumpsRegardlessOfSpecialFriend(boolean)[2] | 유지 | 조커프여도 트5JK에서 J를 써서 특수카드 소모를 유도하고 더 높은 K를 지킨다. |
| takesFriendQueenWithPointTrumpWhileJokerIsStillOutside() | 유지 | 마이티 소진 후 공개된 프렌드가 트Q를 내면 야당은 조커가 남아도 K나 A로 앞서야 한다. |
| leadsPointsWhenFourPointsRemainEvenWithoutKnownWinningAlly(Trump)[1] | 유지 | 곱삽 주공이 트를 비웠으므로 야당의 트 네 점 중 하나로 간 부담을 준다. 특정 랭크는 강제하지 않는다. |
| leadsPointsWhenFourPointsRemainEvenWithoutKnownWinningAlly(Trump)[2] | 유지 | 곱노 주공이 트를 비우고 야당이 트T~K를 연속 보유하면 낮은 점수 T부터 내 상위 선택권을 남긴다. 외부 A는 미확정이다. |
| retainsLowCardsSupportingDeclaredDiamondDefenseAfterOneLead(Trump)[1] | 유지 | 곱트에서 주공이 다리T로 한 구 이긴 뒤 끌A를 내면 야당은 다리A67 받침을 유지한다. |
| retainsLowCardsSupportingDeclaredDiamondDefenseAfterOneLead(Trump)[2] | 유지 | 엿다리에서 곱노로 바뀐 공개 이력 아래 다리A67은 받침 하나를 버려도 A가 살아 있으므로 A만 확실히 보호한다. |
| spendsBlockedPointBeforeLastTrickForEveryRole(Role)[1] | 유지 | 9구 주공이 프렌드 끌A에 간할 때 J·Q·T 각 변형에서 외부 상위에 막힌 점수 기루부터 정리한다. |
| spendsBlockedPointBeforeLastTrickForEveryRole(Role)[2] | 유지 | 9구 프렌드도 끌A에 낮은 받침만 남기는 방향으로 막힌 점수 기루를 사용해 마지막 구 위험을 줄인다. |
| spendsBlockedPointBeforeLastTrickForEveryRole(Role)[3] | 유지 | 9구 야당은 끌A에 지는 마지막 구까지 점수 기루를 미루지 않고 간으로 소진한다. |
| keepsMightyAvailableForWaterEvenWithFourConnectedOrdinarySpades(String)[1] | 유지 | 삽 KQJT987이 연결된 곱노에서 다리2·트2 쪽으로 마이티를 유도하고 삽으로 먼저 소모하지 않는다. |
| keepsMightyAvailableForWaterEvenWithFourConnectedOrdinarySpades(String)[2] | 유지 | 같은 연결 삽에서 물패가 다리4·트6으로 변해도 삽 초구로 마이티를 빼지 않는다. |
| callsMightyWithWaterWhenEightCardPrimaryNeedsNoEarlyHelp(String)[1] | 유지 | 끌AKQ 포함 여덟 장과 조커라 다리2로 마이티를 요청하거나 끌A부터 확인한다. |
| callsMightyWithWaterWhenEightCardPrimaryNeedsNoEarlyHelp(String)[2] | 유지 | 같은 끌 여덟 장에 트2가 남으면 트2 호출과 끌A 확인을 모두 허용한다. |
| callsMightyWithWaterWhenEightCardPrimaryNeedsNoEarlyHelp(String)[3] | 유지 | 삽2가 남으면 마이티 문양으로 요청하거나 끌A부터 확인한다. 낮은 끌 호출은 제외한다. |
| ownJokerAndGunStillAllowMightyToHandleSideWater() | 유지 | 총과 조커를 함께 가진 주공도 다리2 처리와 끌A 확인 중 선택하되 총 보유만으로 저패 호출을 배제하지 않는다. |
