# mighty.ai.play.SideHonorSweepTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| leadsMiddleWhenPublicCardsRequireTwoSeparateFollowers() | 유지 | 다리K 가능 좌석 둘의 다른 문양 최소 수가 셋씩이어서 상위가 분리된다. 9로 동시 소진을 유도한다. |
| identifiesMiddleAndHigherRanksFromTheHand() | 유지 | 다리 숫자와 상위 랭크를 함께 옮겨 8도 같은 역할을 하는지 본다. |
| usesPlayOrderAcrossSeatWraparound() | 유지 | 주공을 좌석4로 돌려도 앞선 네 자리의 순서와 9 선택이 유지된다. |
| keepsLowWhenEitherSplitOrSameSeatIsConsistentWithTheObservation() | 유지 | KJ 동석과 분산이 모두 가능한 동일 관측 두 패에서 숨은 정답을 보지 않고 3을 고른다. |
| keepsExistingPlayWhenAnOpponentHasARuffPath() | 유지 | 무다리 야당의 트 간이 가능해지면 9보다 3으로 탐색한다. |
| keepsMiddleForALaterTrickWhenAResidualRankCanBeatTheLowCard() | 유지 | 다리8이 외부에 남으면 3을 이길 수 있어 9를 뒤에 남긴다. |
| holdsLastTrumpAndDiscardsWithoutFeedingPoints() | 유지 | 뒤 한 자리에서 다리 공격이 살아 있어 마지막 기루와 Q를 지키고 3 또는 9를 버린다. |
