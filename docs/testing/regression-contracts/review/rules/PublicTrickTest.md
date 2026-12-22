# mighty.game.trick.PublicTrickTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| acceptsFiveSubmissionsWithSixPlayerSeatIdentity() | 유지 | 육마 4·5·0·1·3에서 트T가 승리하며 점수는 1이다. |
| rejectsRepeatedSubmitter() | 유지 | 4의 중복 제출은 다섯 장이라도 무효다. |
| rejectsRepeatedCard() | 유지 | 막자리3이 선과 같은 카드를 쓰면 중복이다. |
| rejectsWinnerWhoDidNotSubmit() | 유지 | 미참여 좌석2는 승자로 기록할 수 없다. |
| rejectsIncompleteTrick() | 유지 | 네 장은 진행 중 구라 완료 구가 아니다. |
| protectsRecordedSubmissionsFromExternalChanges() | 유지 | 원본을 비워도 다섯 제출과 선4가 보존돼야 한다. |
