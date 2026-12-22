# mighty.ai.play.DeclarerJokerInitiativeTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| keepsOpeningLeadToUseExternalJokerCall() | 유지 | 끌A를 먼저 잡아 끌3을 초구 무효로 쓰지 않고 실제 2구 호출까지 연결한다. |
| doesNotSpendOnlyControlForOnePointOnLastSeat(String, String)[1] | 유지 | 트Q 한 점만 먹으려고 유일한 트A를 쓰면 나중에 더 큰 승구를 놓친다. |
| doesNotSpendOnlyControlForOnePointOnLastSeat(String, String)[2] | 유지 | 트A가 빠져 승격한 K도 유일한 통제라 같은 한 점에 쓰지 않는다. |
| usesAvailableRuffRatherThanJokerForPoints() | 유지 | 막자리 다리 AKQ 세 점은 트 간으로도 이긴다. 조커를 아껴 다음 지정에 쓴다. |
| takesClubReturnWithPromotedKing() | 유지 | 프렌드가 끌A로 Q를 소진하고 9를 돌렸으니 승격한 K로 회수한다. |
| usesJokerWhenOrdinaryCardCannotBeatTheLead() | 유지 | 막자리에 외부 끌A가 앞서 K로 이길 수 없고 점수가 많아 조커를 쓴다. 초구프 지정은 약패 운영의 합성 조건이다. |
| clearsTrumpWithAceKeepingJokerForSpades() | 유지 | 다리T 반환에 JQK가 모두 나오면 A로 제거하고 마쪼를 삽에 써 JQ 분산 시 8까지 승격하는지 본다. |
