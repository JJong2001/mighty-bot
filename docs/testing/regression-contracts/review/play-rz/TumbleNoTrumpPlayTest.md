# mighty.ai.play.TumbleNoTrumpPlayTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| exampleConnectsBidDiscardFriendAndOpening() | 수정 | 닷노 트237 묻기·다리A프·끌6이 같은 비교 후보에 있어야 한다. 검수 30번의 복구 경로를 보호하며 트23·삽4 묻고 트7을 내는 사용자 대안과 우열은 미확정이다. |
| modeRequiresControlsCoverAndLowContract() | 유지 | 마쪼·마공 받침·끌K 받침 중 하나가 빠지거나 곱노·기루·끌A 확보로 바뀌면 이 저공약 전용 운영에서 제외한다. |
| yieldsLowSpadeAttackButRecoversLoadedPoints() | 유지 | 끌6을 맞은 뒤 삽9에 점수가 없으면 4, JT가 실리면 K로 이긴다. 트AKQ까지 실린 구도 회수하되 특수카드 순서는 열어 둔다. |
| keepsMightyOnAnUnloadedAttackWhenNoOrdinaryTopCanRecover() | 유지 | 삽K가 없는 삽A4에서도 빈 삽9 공격은 4로 흘려 회수용 마이티를 남긴다. |
| mustRecoverFewerThanThreePointsWhenPassingWouldDefeatTheContract() | 유지 | 첫 구 끌AQJT 네 점을 내준 닷노는 트AK 두 점만 추가돼도 실패하므로 즉시 회수한다. |
| rotatesPrimaryAndDevelopmentSuitsWithoutHardcodedCards() | 수정 | 트KQ·다리K로 문양을 바꾸면 트A프와 다리6이 대응한다. 곱노에서는 설명 문구와 함께 해당 계획의 배제도 직접 확인한다. |
| completesTenTricksAcrossDifferentPartnerPositionsAndDefenderHoldings() | 유지 | 트237 묻기 경로로 끌6부터 네 배분을 완주해 진행 가능성을 확인한다. 이 운영의 승률이나 유일한 최선 여부는 판정하지 않는다. |
