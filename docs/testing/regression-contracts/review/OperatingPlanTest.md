# mighty.ai.play.OperatingPlanTest

기준 a637fcd.csv의 메서드와 인수 순번을 사용한다. 이 표는 검토한 항목에만 적용한다.

| 메서드 | 판정 | 근거 |
|---|---|---|
| oppositionUsesExpiringJokerBeforeRuffingEvenWhenAllyLeads(String, String)[1] | 수정 | 야당 9구에 끌A가 동료 승구여도 마지막 구에 무효인 조커를 지금 쓰고 삽A를 남긴다. 자동 이력의 초구 승자와 초구프 불일치를 없애고 다리Q프 공개부터 53장 재생한다. |
| oppositionUsesExpiringJokerBeforeRuffingEvenWhenAllyLeads(String, String)[2] | 수정 | 삽A가 3구에 나간 뒤 삽K가 탑이다. 마이티와 A가 공개됐는지를 함께 확인해 K가 실제로 승격된 상황을 보장한다. |
| oppositionUsesExpiringJokerBeforeRuffingEvenWhenAllyLeads(String, String)[3] | 수정 | 삽A와 K가 모두 나가야 삽Q를 탑으로 남길 수 있다. 두 구를 재생해 명목 랭크가 낮아져도 같은 원리가 작동하는지 본다. 이 세 배분은 수 읽기용으로 앞선 전략의 최적성을 주장하지 않는다. |
| preservesTrumpAceOnFriendMighty() | 수정 | 1구 끌A 승자가 2구에 다리A를 낸다. 다리A 지정 프렌드가 등장 전부터 공개된 모순을 초구프 지정으로 제거했다. 막자리 주공이 이미 이긴 마이티에 기루 A를 버리지 않아야 한다. |
| friendUsesSameRecoveryProtection() | 수정 | 주공이 다리A를 낸 엿삽에서 프렌드는 물패를 낼 수 있으므로 삽A를 보존한다. 비주공에게 보이지 않는 묻기 입력을 제거했다. 기존 도우미도 이 값을 전달하지 않았다. |
| preservesKingOnFriendQueen() | 유지 | 노기루 막자리에서 끌A가 소진되고 동료 Q가 앞선다. 끌9를 따라 K 승구를 남기는 국소 판단이다. 마쪼 없는 주공의 엿노 입찰을 지지하는 근거로 사용하지 않는다. |
| obeysForcedKingFollow() | 유지 | 앞 사례에서 끌9를 제거하면 K가 유일한 합법 추종이다. 동료의 선을 지킨다는 원칙보다 강제 추종이 우선이다. |
| usesSingletonMightyBeforeJokerToCapture() | 수정 | 트A에 선을 찾아야 할 때 마이티와 조커 모두 이긴다. 삽이 마이티 하나라 먼저 쓰고 조커의 문양 선택권을 보존한다. 비주공의 묻기 입력 제거. |
| mightyThenJokerLeadSequence() | 유지 | 기루 선출 제한이 있는 초구에 마이티로 잡고 다음 구에 조커로 다리를 지정한다. 솔 낙찰의 수익성을 평가하는 검사는 아니다. |
| shedsEarlyBeforeBurningRuffEntries() | 유지 | 기루 13장이 모두 설명되고 외부 기루가 없다. 물패를 먼저 처리하고 간 수단을 남기는 이유를 확인한다. 끌2 선택은 현 동작으로 한정하며 트 물패보다 항상 우월하다는 근거는 없다. |
| developsQueenInsteadOfThrowingItsGuard() | 유지 | 끌A가 빠진 상태에서 끌6으로 외부 K를 유도할 수 있다. 앞 사례와 같은 물패 선출이라도 Q 승격을 목적으로 하는지 구분한다. |
