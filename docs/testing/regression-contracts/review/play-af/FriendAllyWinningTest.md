# mighty.ai.play.FriendAllyWinningTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| game12DoesNotRuffDeclarersWinningCard() | 유지 | 곱끌 트A 확정 승리에서 다리J를 실을 수 있는데 막자리에서 간이나 마이티로 선을 뺏지 않는다. |
| game47DoesNotRuffDeclarersWinningCard() | 유지 | 엿끌에서 다리J로 지원할 수 있어 끌K나 2로 이미 이긴 트A를 덮을 필요가 없다. |
| game288DoesNotRuffDeclarersWinningCard() | 유지 | 트A가 확정된 곱다리에서 저점 삽2를 버릴 수 있어 다리3 간을 아낀다. |
| game327DoesNotRuffDeclarersWinningCard() | 유지 | 다리컴 뒤 다리K가 이긴 8구 막자리에 끌A 지원도 가능하다. 삽4로 밟지 않는 범위만 요구한다. |
| game445DoesNotRuffDeclarersWinningCard() | 유지 | 마이티 소진 후 주공 삽K가 이겨 트Q 등으로 지원하고 끌 기루를 보존한다. |
| takesLeadWhenPromotedRunWouldOtherwiseBeStranded() | 유지 | 공개 상위 소진을 합성한 계산 검사다. 삽8을 9로 받아 7까지 쓸 기회와 무조건 흘리는 경우를 구분한다. |
| supportsAllyWhenOppositionBehindCanOvertake() | 유지 | 트T 뒤 야당이 세 명이면 주공 승리가 미확정이라 트A 지원이 합리적이다. |
