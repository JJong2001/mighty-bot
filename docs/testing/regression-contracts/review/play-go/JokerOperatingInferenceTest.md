# mighty.ai.play.JokerOperatingInferenceTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| normalNoTrumpHasStrongDeclarerJokerPremiseWithoutRuleExclusion() | 유지 | 노기루 주공 조커 보유는 강한 가설이다. 다른 좌석 가능성은 열어 놓고 총을 쏘는 야당 행동으로 확인한다. |
| ownJokerOverridesNormalNoTrumpPremiseAndPreventsCallingIt() | 유지 | 야당 본인이 조커를 들고 있으면 주공 보유 추정과 자기 조커를 쏘는 수가 사라진다. |
| noTrumpFriendDiscardsGunWithoutDeclaringCall() | 유지 | 다리A프가 주공 마이티 승구에 총을 버릴 때 끌3은 일반 카드로 내야 한다. |
| threeValuableMissedCapturesPointFromFriendTowardDeclarer() | 유지 | 마이티 소진 뒤 트A 승구를 놓친 세 명의 조커 가능성이 낮아져도 실제 배제까지 해서는 안 된다. |
| mightyStillPossibleBehindWeakensAbsenceEvidence() | 유지 | 뒤에 마이티가 남은 경우 조커를 쓰지 않은 행동의 추론 강도가 낮아져야 한다. |
| declarerWithoutJokerNarrowsSameMissesTowardFriend() | 유지 | 조커가 없는 주공이 세 야당의 미사용을 관찰하면 공개된 프렌드에게 조커가 있을 가능성이 커진다. |
| publicMissedEvidenceDoesNotReadObserversPrivateJoker() | 유지 | 관측자 손의 조커만 바꾸면 공개된 미사용 기회는 동일하고 개인별 보유 확률만 달라진다. |
| suitedCallCanEstablishLongTrumpDefense() | 유지 | 트 KQJ2가 길어 총으로 조커를 제거하면 방어가 살아나는 수다. 합법성 외에 실제 빵 선택도 확인한다. |
| uncertainSuitedCallDoesNotReplaceUsefulSideLeadWithoutDefense() | 유지 | 트23으로는 확실한 방어를 세울 수 없어 불확실한 빵 대신 끌A 같은 독립 승구를 쓴다. |
| unresolvedSuitedTargetDoesNotForceACallWithoutATrumpPlan() | 유지 | 끌 기루 삽3 발사 대상도 기루 방어도 불확실해 다리3을 공격한다. 랭크는 현 동작 기록이다. |
| designatedJokerIdentifiesTheTargetTeamWithoutIdentifyingTheSeat() | 유지 | 조커프라면 자리가 여럿 남아도 팀은 여당으로 특정돼 빵 근거가 된다. |
| callCanKeepAPointTrumpUsefulForRuffingWithoutAGuaranteedDefense() | 유지 | 삽T 간 기회를 지키기 위한 빵은 장기 기루 방어 확정과 다른 근거다. 이 사례에서만 선택을 확인한다. |
| supportedAlliedJokerIsNotCalledAway() | 유지 | 야당 조커 근거가 높아지면 트 기루에서 끌3으로 동료의 승구를 없애지 않는다. |
| fewerSupportedPointsProduceWeakerAbsenceEvidence() | 유지 | 다리T를 9로 교체해 지원 점수가 줄면 기회를 놓친 증거도 약해진다. |
| lastSeatNoLongerFacesAHiddenMightyBehind() | 유지 | 중간 자리는 뒤 마이티가 위협이지만 마지막 자리는 다르다. 같은 2구에서 두 추론을 대조한다. |
| jokerFriendDesignationOverridesNormalNoTrumpPremise() | 유지 | 조커프가 지정되면 주공 직접 조커 보유 가정이 깨지며 여당을 향한 조커콜은 가능하다. |
| playedJokerAndDeclarerPrivateBurialOverrideOperatingPremise() | 유지 | 초구에 조커가 이미 나왔거나 주공이 직접 묻었다면 새 보유자를 가정하지 않는다. 후자는 극단 입력이다. |
| strongNoTrumpPremiseAllowsFriendlyGunDiscardOnOrdinaryTop() | 유지 | 노기루 마이티프는 주공 트A에 트가 없을 때 총을 일반 카드로 처리해 조커 통제 선택을 돕는다. |
