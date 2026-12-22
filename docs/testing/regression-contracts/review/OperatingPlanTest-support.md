# mighty.ai.play.OperatingPlanTest

| 메서드 | 판정 | 근거 |
|---|---|---|
| developsFourCardKingSide() | 유지 | 외부 기루 소진 후 삽 AK7로 회수 가능하다. 끌 K962에서 2를 내면 A 소진을 유도하면서 K를 남긴다. 2는 낮은 물패 우선이라는 기존 순서다. |
| preservesNoTrumpOpeningSignal() | 유지 | 풀노 다리A프에서 삽 AKQ 중 Q로도 승리한다. K를 보유한 채 삽 반환 여지가 있음을 알리는 사례다. 조커프 이외의 모든 지정에도 같은 신호라고 단정하지 않는다. |
| expiryOverridesMightyFirst() | 유지 | 마이티와 조커만 남은 9구다. 10구에 조커가 무효여서 회수 우선순위가 바뀐다. 조커 지정 문양을 고정하지 않은 점이 타당하다. |
| feedsExpendablePointWithoutSacrificingTrumpAce() | 수정 | 마이티 공개 전 프렌드가 드러나는 오류를 초구프로 수정했다. 끌A만 나갔고 K는 밖에 있어 홀로 남은 Q를 마이티에 지원한다. 승리 수단 삽A는 지킨다. |
| friendProtectsDeclarerRuffWithUnseenJoker() | 수정 | 미출현 조커가 실제로는 프렌드 손에 있었다. 삽K로 교체해 외부 조커 가능성을 열었다. 뒤 한 자리의 위협만으로 주공의 삽2 간을 덮지 않고 다리6을 따른다. |
| declarerProtectsFriendRuff() | 유지 | 주공 막자리에서 프렌드 삽2 간이 그대로 이긴다. 마쪼를 모두 아껴야 하며 다리6이 합법 추종이다. |
| capturesActualEnemyOverruff() | 유지 | 야당이 삽A로 실제로 덮은 반례다. 딸마로 선을 찾아 조커의 문양 지정권을 보존한다. |
| recognizesDeclarerQueenBelowOwnAceKing() | 수정 | 원래 주공은 엿다리인데 기루가 하나도 없었다. 프렌드 손과 공개 이력을 그대로 두고 주공에게 다리 AKQJ65를 배정했다. 트 AK를 혼자 들고 있어 주공 Q 위 외부 상위가 없으므로 2로 따른다. 끌2 지정은 공개된 동료를 만드는 합성 조건이다. |
