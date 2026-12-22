# mighty.ai.bidding.MainSuitRiskTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| distinguishesSideLossFromRepeatedTrumpLoss() | 수정 | 주공의 초구 트 선출이 가능하도록 반례를 끌 기루로 변경하고 승자가 다음 구를 시작하게 했다. 다리 두 번 실점만 3연패의 주력 붕괴다. |
| noTrumpCountsOnlyTheLongSuitAndResetsOnFriendWin() | 수정 | 무작위 승자 덮어쓰기를 제거했다. 50장 중 다리K와 9를 맞바꿔 프렌드가 2구를 잡으면 다리 연패가 끊기는지 승자 규칙으로 확인한다. |
| oneCollapseRequiresGainsOutsideTheLargestWin() | 유지 | 80칩 최대 수익을 빼면 나머지 합계가 8에서 0으로 바뀌어 엿노 유지와 패스가 갈린다. |
| dualControlDoesNotOverrideCollapsedBackRun() | 유지 | 마쪼가 있어도 5점 실패에 주력 붕괴가 동반되면 엿노 방어를 억제한다. |
| oneJackpotCannotHideABackRunButClearGainCanWin() | 유지 | 100칩 한 번에 의존하는 백런 위험과 패스 대비 세 번 모두 15칩 이득인 경우를 구분한다. |
