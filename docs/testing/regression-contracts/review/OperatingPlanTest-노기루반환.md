# mighty.ai.play.OperatingPlanTest

| 메서드 | 판정 | 근거 |
|---|---|---|
| oppositionKeepsOperatingStopperAcrossContracts() | 유지 | 다리A가 마지막 방어 수단이고 마쪼가 소진됐다. 주공이 다리를 이어가려 할 때 직접 A부터 정리하지 않는지 기루와 노기루 양쪽에서 본다. |
| mightyFriendRecognizesNumericProbeAfterCounting() | 유지 | 트 AKQJ가 빠져 9 위에 T만 남았다. 아직 T가 나오지 않아 3으로 따라 주공의 탐색을 방해하지 않는다. |
| numericProbeEndsWhenTargetAppears() | 유지 | 바로 앞 T가 9를 실제로 넘으면 마이티로 회수해야 한다. 앞 사례와 공개 순서가 다르다. |
| doesNotFeedPointsIntoDeclarerSpadeKing() | 유지 | 조커프 주공 삽K에 야당 셋이 각자 물패로 따른다. 초구 조커가 무효라 이길 근거 없이 QJT를 싣지 않는다. |
| noTrumpCalledMightyPrecedesOrdinarySideAce() | 유지 | 풀노 주력으로 호출한 끌에 마이티부터 사용하면 끌A로 추가 승구를 낼 수 있다. 기루 게임의 외부 A 우선과 다르다. |
| noTrumpAceFriendDisposesDeadJokerBeforeGun() | 유지 | 끌A프가 트K에 무효 조커를 처리해 이후 빵에 A가 아닌 조커를 강제로 소모하는 상황을 피한다. 조커가 본래 없는 것으로 짠 수순의 특수 사례다. |
| protectsMainNumbersWhenSideWaterCanBeDiscarded() | 유지 | 삽K가 이긴 뒤 QJT87의 길이를 유지해야 한다. 다리 무늬가 없을 때 트와 끌 물패를 이용할 수 있다. |
| delayedFriendCallStartsWithOwnWinningRun() | 수정 | 다리 AKQJ 장문양은 주공이 혼자 시작할 수 있다. 같은 13장에서 끌3을 보유한 경우와 묻은 경우 모두 다리A로 시작하는지 확인한다. |
| jokerFriendKeepsPromotedTopOnOpeningAce() | 유지 | 트A 아래 K가 승격되므로 프렌드는 트2로 따르고 K를 지킨다. |
| returnsActualMightySupportWithoutSuitAnnouncement() | 유지 | 주공 다리A 뒤 트2에 마이티로 이겼다. 공약 신호가 없으면 실제 요청 문양의 J부터 돌려준다. |
| returnsActualJokerSupportWithoutSuitAnnouncement() | 유지 | 트2를 조커로 받은 경우에도 A가 빠진 트를 T보다 J부터 반환한다. |
| cashesTopBeforeReturningSupportedSuit() | 유지 | 같은 트 요청이라도 별도 끌A로 한 구를 먼저 해줄 여지가 있다. 요청만으로 즉시 반환을 강제하지 않는다. |
| callsSupportBeforeSpendingIndependentEntries() | 유지 | 트 K987432가 약한 주력인 상황에서 다리A를 회수용으로 보존하고 트2로 마이티를 요청한다. |
| designatedAceIsNotAnOppositionAttack() | 유지 | 주공 트K 위 A가 지정 동료다. 야당은 이길 수 없는 Q를 주지 않고 트2로 따른다. |
| leavesRecoveryTrumpForLaterAlly() | 유지 | 주공이 다리 없이 끌5를 던지고 뒤에 동료가 있다. 1점에 간을 소모하기보다 동료에게 기회를 남긴다. |
| capturesThreePointsInsteadOfDeferringRuff() | 유지 | 같은 차례에 다리J 트T 끌Q로 3점이면 즉시 간으로 잡는다. 점수 변화에 대한 반례다. |
| doesNotAssignHigherTrumpFromNonTopCaptureAlone() | 유지 | 트J 승리만으로 Q까지 그 자리에 있다고 단정하지 않는다. 관측자 배제와 남은 확률의 상한도 검사한다. |
| estimatesLastSideFromLegalConcentratedAndSplitTrumpHistories() | 유지 | 바닥의 트3과 다른 야당 다리3을 교환해 두 번째 추종자가 나타나는지만 바꾼다. 공개 정보상 기루 편중 추정이 약해져야 한다. |
| noTrumpCallsMightyInWeakSide() | 유지 | 닷노에서 다리 K63 개발과 끌 AKQ 직접 소진 둘 다 허용한다. 초구 끌A를 먼저 썼을 때의 후속 허용 수도 검증한다. |
