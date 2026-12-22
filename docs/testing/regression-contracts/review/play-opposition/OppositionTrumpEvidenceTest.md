# mighty.ai.play.OppositionTrumpEvidenceTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| jokerPlayedLaterDoesNotChangeTheEarlierLowLead() | 유지 | 조커가 뒤늦게 나왔다는 사실로 2구 주공 다리2의 의미를 소급해 바꾸지 않는다. 다리K로 잡은 자리보다 주공 A 가능성이 낮아져선 안 된다. |
| jokerFriendMakesLowLeadEvidenceEvenBeforeJokerIsPlayed() | 수정 | 조커프 지정 자체는 2구에도 공개돼 있다. 3구에 실제 조커를 내는 자리의 직전 손패에도 조커를 넣어 이후 관측과 모순을 없앴다. |
| followingAnOpposingKingIsDifferentFromLeadingIntoIt() | 수정 | 프렌드가 돌린 기루에 야당 K가 나왔는데 막자리 주공이 5로 흘렸다. A 보유 가능성은 낮아져도 0은 아니다. 임의의 0.25 고정을 없앴다. |
| controlledLeadDoesNotAssignAllHigherCardsToTheWinner() | 유지 | 마쪼 동시 소진을 위한 극단 초구에서 다음 다리J 승리를 보고 A와 K 모두를 승자에게 배정하지 않는다. 주공의 선출과 추종을 구분한다. |
| cashesShorterSideAfterDefeat() | 유지 | 덜다리에 야당이 이미 3점을 넘게 획득했다. 끌A 소진 후 K9 두 장과 트K 포함 네 장 중 지키기 짧은 끌K를 점수로 정리한다. |
| protectsPromotedJackWhenRequiredToFollowSuit() | 유지 | 삽KQ가 나온 막자리에서 이후 J가 탑이다. 끌J를 버릴 수 없는 추종 상황에서 삽5를 낸다. |
