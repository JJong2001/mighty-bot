# mighty.ai.play.FriendWinningFeedbackTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| usesWinningNonTopInLastSeatBeforeMighty(String)[1] | 유지 | 트6까지 나온 막자리에서 트9로 이길 기회를 살려 트A와 마이티를 남긴다. |
| usesWinningNonTopInLastSeatBeforeMighty(String)[2] | 유지 | 트T도 지금 이기면 별도 점수 처리 부담이 사라지고 트A가 보존된다. |
| usesWinningNonTopInLastSeatBeforeMighty(String)[3] | 유지 | 트Q 위에 K가 있어도 막자리라 이번 구를 잃을 가능성이 없다. A나 마이티가 필요 없다. |
| answersEnemyJokerDuringDeclarersTopSearch() | 유지 | 주공 트K에 야당 조커가 나오면 트J로 못 이기므로 마이티 지원이 필요하다. |
| winsWithOrdinaryTopBeforeDeclarerInsteadOfForcingHisRuff() | 유지 | 다리A가 빠진 뒤 프렌드가 다리K로 이겨 막자리 주공에게 간을 강요하지 않는다. |
| friendTakesPromotedRunRatherThanLeavingItStranded() | 유지 | 공개 상위 소진을 합성한 수순이다. 삽9로 이긴 다음 구에 7까지 써 승격된 연속 승구를 완성한다. |
