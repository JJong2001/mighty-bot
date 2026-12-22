# mighty.game.round.RoundStateTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| validatesAndCopiesInitialDeal() | 유지 | 타인 카드 중복을 거부하고 원래 패와 바닥을 외부에서 비워도 주공은 13장을 받는다. |
| protectsKittyAndDiscards() | 유지 | 바닥과 묻기는 주공만 열람하고 다른 자리에는 자기 패만 남는지 본다. |
| rejectsInvalidActionsAtomically() | 유지 | 두 장·중복·외부 카드 묻기 및 차례 오류 후에도 상태가 오염되지 않아야 한다. |
| revealsFriendOnlyOnPublicPlay() | 유지 | 지정 카드를 가진 프렌드 자신만 역할을 알며 실제 공개 시점부터 모두에게 드러난다. |
| handlesDiscardedAndOwnCardFriends() | 유지 | 자기 카드나 묻은 카드 지정은 실제 프렌드 부재로 끝난다. 고의 경계 사례다. |
| firstTrickDeterminesFriend() | 유지 | 초구프는 결판 전 역할 미정이며 주공 승리와 타인 승리로 분기한다. |
| completesAndConservesCardsAndPoints() | 유지 | 모든 기루와 네 프렌드 방식에서 50장 플레이와 묻기, 20점 총량, 자리 순서가 보존된다. |
| enforcesJokerCallAtSubmissionBoundary() | 수정 | 콜이 없었다면 합법인 일반 카드만 골라 콜로 인한 거절인지 확인한다. 기존 검사는 문양 위반으로도 통과할 수 있었다. |
| declarerWinningFirstTrickHasNoFriend() | 유지 | 초구프 주공 마이티 승리를 실제 생성해 결과까지 프렌드 없음이 유지된다. |
| replaysAnAlternativeOpeningOnTheSameDeal() | 유지 | 같은 배분의 첫 수만 바꾼 재생이 직접 제출 후 나머지 49수와 일치해야 한다. |
