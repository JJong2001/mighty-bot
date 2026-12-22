# mighty.data.JournalTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| ongoingOpponentOnlyExposesPublicBidding() | 수정 | 진행 중 손패 외 비공개 사유도 제외하고 공개 입찰만 남는지 확인한다. 종료 후에는 두 결정이 공개된다. |
| readsLegacyEvidenceWithoutOldEngineAndAppendsFeedback() | 유지 | 구버전 관측을 그대로 복원하고 피드백을 원본 뒤에 붙여 과거 선택이 강제되지 않게 한다. |
