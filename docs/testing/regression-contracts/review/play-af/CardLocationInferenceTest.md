# mighty.ai.play.CardLocationInferenceTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| openingHonorsSignalUpperRunWithIndependentFriend() | 유지 | 조커나 다리A프에서 트 J/Q/K 초구는 일반 상위 보유를 시사한다. 노기루와 끌 기루의 제안 위치를 본다. |
| mightyAndSameSuitAceDoNotSignalUpperRun() | 유지 | 트 J로 마이티 또는 트A를 부르는 경우라면 주공의 QKA 보유를 추정하지 않는다. |
| jokerFriendOpeningKingSupportsAceWithoutExcludingOtherHolders() | 유지 | 조커프 트K로 주공 트A를 시사해도 다른 자리 보유는 합법 후보로 남긴다. |
| ownAceOverridesOpeningSignal() | 유지 | 관측자가 트A를 직접 들면 주공 K 초구보다 내 손 정보가 우선한다. |
| gunLeadAssignsJokerToDeclarerForStrategicDecisions() | 유지 | 초구 끌3은 총 효력 없이 쓸 수 있다. 주공 조커 가중치 1은 현 추정의 특성으로 보존하며 법적 확정과 구분한다. |
| spadeVoidBehindCanStillOvertakeWithMighty() | 수정 | ordinaryDiscardOnSpadesRulesOutMightyBehindJoker로 교정했다. 삽5에 트2로 버린 뒤 자리는 마이티가 없으므로 다음 구 조커를 덮지 못한다. 기존 기대는 추종 규칙과 충돌한다. |
| jokerFriendIsNotAttributedToDeclarer() | 유지 | 주공이 조커를 지명했으므로 주공 자신은 조커의 추론 대상에서 제외한다. |
| ordinaryVoidDoesNotExcludeMighty() | 수정 | ordinaryDiscardOnSpadesExcludesMightyButJokerRemainsLegal로 교정했다. 삽K에 마이티가 있으면 조커는 허용되지만 트2를 버릴 수 없다. 삽2로 따른 다른 자리는 여전히 마이티가 가능하다. |
| designatedCardCannotBelongToDeclarer() | 유지 | 지명 끌A는 주공 밖에 있고 자기 다리2와 이미 나온 다리A는 각각 자기 단독과 공집합이다. |
| undisclosedBurialIsNotReadByOpposition() | 유지 | 야당용 관측은 주공이 묻은 끌K를 알 수 없으므로 위치 후보가 남는다. 도우미가 비공개 패를 전달하지 않는 경계다. |
| noRemainingPointThreatAfterKingWhenAllOtherPointsKnown() | 유지 | 다리 QTJ가 이미 나오고 K가 현재, A가 내 손이므로 주공의 나머지 다리 점수 위협이 없어 A로 이긴다. |
