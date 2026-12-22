# mighty.game.PlayOrderTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| fivePlayerModeIncludesAllSeats() | 유지 | 5인은 전원 참가해 원래 순서를 보존한다. |
| sixPlayerModeExcludesRestingSeat() | 유지 | 육마에서 휴식 좌석2만 빠져야 한다. |
| wrapsFromLastParticipantToFirst() | 유지 | 마지막 좌석5 다음은 첫 참가자0이다. |
| skipsRestingSeat() | 유지 | 1 다음은 휴식2를 건너뛴 3이다. |
| rejectsParticipantOutsideTable() | 유지 | 참가자 수가 맞아도 없는 좌석9는 불가하다. |
| rejectsWrongParticipantCount() | 유지 | 육마 플레이는 4명도 6명도 아닌 5명이다. |
| rejectsNextTurnForNonParticipant() | 유지 | 휴식자2나 외부9에서 다음 차례를 계산하면 안 된다. |
| protectsParticipantOrderFromExternalChanges() | 유지 | 입력 집합을 비워도 기존 순서 01345가 보존돼야 한다. |
| followsTableOrderInsteadOfNumericOrder() | 유지 | 024135 배열에서 4가 쉬면 2 다음은 수치상 3이 아닌 1이다. |
| acceptsPartialSequenceSkippingRestingSeat() | 유지 | 1·3·4는 휴식자만 생략한 합법 부분열이다. |
| acceptsCompleteSequenceWrappingAroundTable() | 유지 | 4·5·0·1·3의 경계 순환은 완전한 한 구다. |
| acceptsEmptySequenceForParticipatingLeader() | 유지 | 활성 선0의 제출 전 상태도 유효하다. |
| rejectsSkippedActiveParticipant() | 유지 | 0에서 3으로 직행하면 참가자1을 건너뛴다. |
| rejectsRestingSeatInsideSequence() | 유지 | 0·1·2에는 휴식자의 불법 참여가 있다. |
| rejectsSequenceStartingFromWrongSeat() | 유지 | 선0인데 1·3만 나오면 첫 제출자가 틀리다. |
| rejectsRestingLeaderEvenWithoutSubmissions() | 유지 | 빈 제출이라도 휴식자2를 선으로 삼지 못한다. |
| rejectsMoreThanFiveSubmissions() | 유지 | 마지막에 0이 재등장하는 여섯 번째 제출은 금지된다. |
