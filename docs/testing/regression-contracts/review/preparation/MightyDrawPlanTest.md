# mighty.ai.preparation.MightyDrawPlanTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| comparesTheRouteWithoutAssumingMightyIsHeldByTheFriend() | 유지 | 삽 KQJT9는 9부터 승리를 이어갈 수 있고 다리2를 신호로 쓴다. 균등 배분 통제 확률과 풀노 제외는 모델 경계로 둔다. |
| lastTopCannotBeSpentToDrawMighty() | 유지 | 삽KQ 두 장만으로 마이티를 빼다 둘 다 소진할 수 있어 다른 승구가 많아도 안정적 강제 소모로 보지 않는다. |
| longOutsideHoldingCanProtectTheMissingRank() | 유지 | 삽 KQJT8에서 외부 9가 길게 버틸 위험과 9가 묻힌 경우를 대조한다. |
| oneExtraLoserNeedsHelp() | 유지 | 삽 KQJT와 다리2·끌7의 두 물패는 각각 A 아래 신호가 되지만 한 장은 프렌드 지원이 필요하다. |
| lastTopMayExhaustTheSuitAndLeaveOnlySideWinners() | 유지 | 삽 KQJ 소진 후 사이드 탑만 남을 수 있다. 홉노 허용은 후보 범위이며 실전 강제 입찰이 아니다. |
| retainsDrawBeforeAndAfterKitty(String)[1] | 유지 | 삽 KQJ8과 다리 AK2는 8 위 상위가 남을 수 있어도 회수와 신호가 있어 바닥 전후 비교를 유지한다. |
| retainsDrawBeforeAndAfterKitty(String)[2] | 유지 | 삽 KQJ98은 T 한 장의 분포가 관건이고 다리2로 신호가 가능하다. 바닥 전 후보에서 지우지 않는다. |
| retainsDrawBeforeAndAfterKitty(String)[3] | 유지 | 삽 KQJT와 다리 AK2의 조합은 연속 상위 네 장과 독립 회수로 같은 운영을 이어갈 수 있다. |
| retainsDrawBeforeAndAfterKitty(String)[4] | 유지 | 삽 KQJT9가 깊으면 다리2와 끌7 두 물패여도 지원을 포함해 검토한다. |
| retainsDrawBeforeAndAfterKitty(String)[5] | 유지 | 삽 KQJ는 짧아도 다른 세 문양 AK가 선을 돌려받을 수 있어 후보 유지가 맞다. |
| buriedBlockerRestoresTheRun() | 유지 | 삽 KQT98의 빈 J가 밖에 있으면 마이티와 동시에 버틸 수 있다. J 묻힘으로 복구되는지 확인한다. |
| rejectsMissingPrerequisites(String)[1] | 유지 | 삽A를 직접 갖고 있어 외부 마이티를 뽑는 예외 경로가 불필요하다. |
| rejectsMissingPrerequisites(String)[2] | 유지 | 조커를 보유하고 있어 외부 조커프 호출 계획을 적용할 수 없다. |
| rejectsMissingPrerequisites(String)[3] | 유지 | 삽 KJT98은 Q가 없어 초반부터 연속 선을 확보하기 어렵다. |
| rejectsMissingPrerequisites(String)[4] | 유지 | 삽 KQT98은 J가 야당에 남을 수 있어 마이티만 빼면 끝나는 패가 아니다. |
| rejectsMissingPrerequisites(String)[5] | 유지 | 다리 AKQJ2만 보조 문양으로 있어 유일 회수선이 소모되면 재진입이 없다. |
| rejectsMissingPrerequisites(String)[6] | 유지 | 끌789 중 어느 것도 A 아래 신호가 아니다. 세 물패는 지원 부담이 크다. |
| rejectsMissingPrerequisites(String)[7] | 유지 | 트AK가 추가돼도 끌78을 버릴 때 주공 회수 문양으로 오해할 수 있어 신호가 부족하다. |
