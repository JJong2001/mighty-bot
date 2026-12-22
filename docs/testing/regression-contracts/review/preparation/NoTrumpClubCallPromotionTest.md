# mighty.ai.preparation.NoTrumpClubCallPromotionTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| clubAcePromotesKing() | 유지 | 끌K3에서 빵에 A를 호출하면 K 하나만 새로 승격된다. |
| clubKingPromotesQueenWithoutCountingAce() | 유지 | 끌 AQ3에서 K프는 Q를 승격하며 원래 A를 추가 승격으로 중복하지 않는다. |
| clubAcePromotesTwoCards() | 유지 | 끌 KQ3에서 A가 사라지면 두 점수가 연속 승구로 바뀐다. |
| clubQueenPromotesJack() | 유지 | 끌 AKJ3에서 Q프는 J만 새로 올려 합계 탑 세 장이 된다. |
| clubKingPromotesQueenAndJack() | 유지 | 끌 AQJ3에서 K 제거가 Q와 J를 함께 올려 두 장의 추가 가치를 갖는다. |
| neitherContiguousTopRunGainsAnotherTop() | 유지 | 끌 AK3과 AKQ3은 이미 연속 탑이라 빈 상위 지정으로 얻을 승구가 없다. |
| countsNewTopWithoutPointValue() | 유지 | 끌 AKQJ93의 9는 T가 빠지면 승구이나 점수카드는 아니다. |
| excludesCardsBelowTheGunAndKnownBuriedCards() | 유지 | 총 아래 카드를 승격 수단으로 삼거나 묻은 A를 외부 프렌드로 부르는 오류를 차단한다. 열두 장은 분석 도우미의 극단 입력이다. |
| excludesJokerAndMissingGun() | 유지 | 조커를 보유하거나 묻으면 외부 조커 제거를 가정할 수 없다. 총이 묻혔거나 없어도 같은 경로가 불가하다. |
| preparedComparisonRespectsSuitedContract() | 유지 | 곱트는 노기루의 끌 승격 계산만으로 조커프를 대체하지 않는다. |
| keepsThePromotionResourcesForEitherExecutableNamedFriend() | 유지 | 닷트→곱노 이후 풀노도 비교한다. 끌K프에는 Q, 트Q프에는 트 AK9가 남고 두 안 모두 끌3이 있어야 실제 운영이 가능하다. |
