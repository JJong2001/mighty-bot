# mighty.ai.preparation.RecoverySequenceTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| restoresFriendAndOpeningWhenResumingFromDiscard() | 유지 | 버림 후 재개에서 끌3이면 트A→빵과 마이티프, 끌A면 삽9와 조커프를 연결한다. 총 보유에 따른 진입 차이다. |
| exploresTheCallWithMightyFriend() | 유지 | 삽 KQJT9라도 총이 있으면 마이티프를 부르고 트A 후 빵을 쓰는 후보를 놓치지 않아야 한다. |
| usesTheAceWithAnIndependentSuccessor() | 유지 | 트 AK와 다리 A2 중 트A를 써야 K가 후속 탑이 된다. 다리A 선취 대비 회수 문양이 하나 더 남는다. |
| rotatesSideAndRequiresTheGun() | 유지 | 다리 AK와 트 A2로 바꿔도 후속 탑이 남는 다리A로 바뀌어야 한다. 총이 없으면 같은 계획을 쓰지 않는다. |
