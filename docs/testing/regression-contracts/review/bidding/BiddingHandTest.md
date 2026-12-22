# mighty.ai.bidding.BiddingHandTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| containsStandardCards() | 유지 | 52장 각각의 문양과 랭크 일치만 참이고 조커는 없어야 한다. |
| containsJokerSeparately() | 유지 | 조커 한 장은 어떤 문양의 길이에도 더해지지 않는다. |
| mightyDependsOnCandidateTrump() | 유지 | 삽 기루일 때만 다리A가 마이티로 바뀌는 후보별 경계다. |
| gunDependsOnCandidateTrump() | 유지 | 끌 기루에서만 총이 삽3으로 이동한다. |
| retainsImmutableSuitHoldings() | 유지 | 원본 목록 변경 후에도 트 KQ2 정렬과 조커 보유가 유지돼야 한다. |
| rejectsInvalidInputs() | 유지 | 같은 A나 조커의 중복과 빈 참조를 거부해 잘못된 후보 계산을 막는다. |
| countsTrumpByCandidate() | 유지 | 삽4 다리2 트1 끌0을 후보별로 세고 노기루는 0이다. |
| removesOnlyCandidateMighty() | 유지 | 보통 카드 분포에서 현재 마이티 한 장만 제외하고 물리적 패는 유지한다. |
| keepsPhysicalSuitInformation() | 유지 | 노기루 삽A만 보유해도 물리적 삽은 한 장이다. 빈 문양과 잘못된 인수까지 판별한다. |
| topRunDependsOnCandidateTrump() | 유지 | 삽 KQJ와 다리 KQ는 해당 A가 마이티인 경우에만 일반 연속 탑이다. |
| topRunExcludesSpecialCards() | 유지 | 삽 AKQ는 노기루면 KQ만 세고 조커로 트 AQ의 빈 K를 메우지 않는다. |
