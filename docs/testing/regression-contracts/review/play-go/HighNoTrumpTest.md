# mighty.ai.play.HighNoTrumpTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| plansFromActualKitty(String, String, int, String, String, String)[1] | 유지 | 바닥 다리234에서 T23을 묻고 곱노 삽Q프 계획이 비교에 있어야 한다. 표의 초구와 신호 열은 현재 직접 검증하지 않는다. |
| plansFromActualKitty(String, String, int, String, String, String)[2] | 유지 | 바닥 트4가 추가되면 풀노 삽Q프 경로까지 열린다. 실제 풀트 신호는 이 행의 단언 밖이다. |
| plansFromActualKitty(String, String, int, String, String, String)[3] | 유지 | 바닥 삽9에서 풀노 삽Q프로 양쪽 AKQ를 기대한다. 신호 전달은 별도 실제 라운드에서 본다. |
| plansFromActualKitty(String, String, int, String, String, String)[4] | 유지 | 바닥 끌2는 비어 있던 끌을 열어 곱노 끌A프 연결이 가능하다. 초구 강제는 하지 않는다. |
| convertsOnlyBeforeTakingKittyWithJokerAndNoMighty() | 유지 | 마이티가 없는 조커 보유 변형은 바닥 전에 덜트 전환을 검토하고 엿트 낙찰의 마쪼 변형은 바닥 후 곱노로 올릴 수 있다. |
| opensWithSeparateEntryThenLooksForJokerWithLowHeart() | 유지 | 엿노에서 삽K로 먼저 이긴 뒤 트2 또는 3으로 조커를 요청해 높은 트를 보존한다. |
| takesFriendsReturnWithOrdinaryWinner(String, String, String)[1] | 유지 | 삽Q프가 트T를 반환하면 주공 트A로 선을 잡아 마쪼를 남긴다. A는 연속 탑 선출 순서의 회귀다. |
| takesFriendsReturnWithOrdinaryWinner(String, String, String)[2] | 유지 | 삽T 반환에는 일반 탑 K로 이겨 마이티가 강제로 빠지지 않는다. |
| takesCalledQueenOnLowSpade() | 유지 | 주공 삽3에 지정 Q가 선을 가져와야 한다. 뒤의 외부 K 가능성만으로 호출을 흘리지 않는다. |
| sweepsWithJokerOnlyIfHeartsStillBlocked(String, String)[1] | 유지 | 트T와 J가 모두 빠져 2가 탑이 됐다. 트2를 쓰고 조커를 아낀다. |
| sweepsWithJokerOnlyIfHeartsStillBlocked(String, String)[2] | 유지 | 트T만 빠져 J가 남아 있을 때는 조커로 트를 지정한다. 단순히 조커를 내는지만 보지 않는다. |
| cashesSideWinnerAndReadsDeclarerDiscard() | 수정 | 프렌드 다리A 때 주공의 삽3 자유 버림을 읽고 삽T로 돌린다. 앞선 관측에서 프렌드 손의 다리56을 야당이 낸 모순을 다리78로 일치시켰다. |
| actualRoundCarriesFullAnnouncementsIntoFriendPlay() | 유지 | 실제 곱노 낙찰 뒤 풀삽·풀트·풀노 이력과 삽Q 지정이 공개 관측으로 전달되고 끝까지 진행되는지 확인한다. |
| cashesTopsBeforeHandingLeadToClubBidder() | 유지 | 상대 덜끌을 이용한 덜노 위임에서 다리 AK를 선취하고 끌2로 넘긴 후 프렌드가 끌K를 잇는다. 상대 비딩 한 건은 신호만 떼어 낸 입력이다. |
| friendReturnsFirstAvailablePublicSignal(String, String)[1] | 유지 | 풀트 단일 신호면 삽Q프가 트K로 높은 반환을 해 주공의 주력 승구와 연결한다. |
| friendReturnsFirstAvailablePublicSignal(String, String)[2] | 보류 | 풀삽·풀트에서 실제 삽 호출을 받은 Q프가 삽T로 돌리는 기존 검사다. 주공이 마이티를 삽에 직접 쓸 수 있을 때의 트K 우선과 충돌 가능성이 있어 질문했다. |
