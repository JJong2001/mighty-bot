# mighty.ai.play.ExtraWinnerSupportTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| suitedFriendReturnsTrumpRatherThanRepeatingTheOpeningSuit(String, String)[1] | 유지 | 다리 전원 추종이어도 트 기루를 먼저 걷도록 3으로 반환한다. |
| suitedFriendReturnsTrumpRatherThanRepeatingTheOpeningSuit(String, String)[2] | 유지 | 끌8 버림으로 다리 부재가 보이면 다리A 재공격은 간 위험까지 있어 트3이 맞다. |
| noTrumpFriendCanCashWithoutAPublicReturnAnnouncement() | 유지 | 복귀 신호 없는 엿노에서 마이티로 받은 뒤 끌A 추가 승구를 시도한다. |
| usesIndependentTopEvenWithoutEarlierDeclarerWinners(int, String, String)[1] | 유지 | 닷트 신호가 있어도 끌A로 물패 처리 기회를 먼저 제공한다. |
| usesIndependentTopEvenWithoutEarlierDeclarerWinners(int, String, String)[2] | 유지 | 엿노 마이티 소진 뒤 삽K는 승격돼 트 반환 전에 쓴다. |
| usesIndependentTopEvenWithoutEarlierDeclarerWinners(int, String, String)[3] | 유지 | 홉노에서 삽Q는 K가 남아 승구가 아니므로 트8을 돌린다. |
| jokerFriendCashesAnotherAceButKeepsSpadeKingWhileMightyIsOutside() | 유지 | 조커로 잡은 뒤 끌A는 추가 승구지만 마이티 미출현 시 삽K는 보장되지 않아 트8 반환과 구별한다. |
| suitedSideTopProtectsTheUnplayedJokerCallCard(String, String)[1] | 유지 | 다리A와 끌A 중 외부 총을 끌어낼 위험을 피하는 다리A를 우선한다. |
| suitedSideTopProtectsTheUnplayedJokerCallCard(String, String)[2] | 유지 | 총을 직접 쥐면 끌A로 승리해도 총을 딸려 보내지 않는다. |
| comparesCashingSideTopsAndThenTransferring(int)[1] | 유지 | 곱노에서 끌A에 이은 K까지 현금화한 뒤 다리2로 선을 넘기는 후보를 본다. |
| comparesCashingSideTopsAndThenTransferring(int)[2] | 유지 | 덜노도 트 연속 탑을 남겨둔 채 끌K와 다리2의 순서를 검사한다. |
| comparesCashingSideTopsAndThenTransferring(int)[3] | 유지 | 홉노의 제한된 실점 여유에도 끌K를 먼저 이기고 마이티에 다리2를 처리한다. |
| comparesCashingSideTopsAndThenTransferring(int)[4] | 유지 | 풀노에서 끌K 선처리 후 다리2로 마이티를 불러 추가 승구에 삽4를 버릴 기회를 연다. |
| shedsLoserOnExtraWinnerAndThenReturnsTheBidSuit() | 유지 | 끌Q에 삽4를 버리고 다리A 독립 승리 이후 트8 반환으로 이어진다. 주공과 프렌드의 관측을 분리했다. |
| checksOwnExtraWinnerBeforeReturning(String, String)[1] | 유지 | 끌AK 이후 Q가 탑이어서 반환 전 한 구를 더 해준다. |
| checksOwnExtraWinnerBeforeReturning(String, String)[2] | 유지 | 끌J는 Q가 확인되지 않아 트8로 연결한다. |
| checksOwnExtraWinnerBeforeReturning(String, String)[3] | 유지 | 다리A는 호출 문양의 독립 승구여서 트 반환보다 먼저 쓸 수 있다. |
