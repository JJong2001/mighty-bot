# mighty.game.bidding.BiddingStateTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| startsAtOpeningSeat() | 유지 | 5인에서 좌석3 개시는 공약도 이력도 없는 상태다. |
| rejectsNonparticipantOpening() | 유지 | 5인에 없는 좌석5는 시작할 수 없다. |
| rejectsOpeningPass() | 유지 | 최초 패스는 공약 미성립이라 거절한다. |
| rejectsWrongTurn() | 유지 | 좌석0 차례에 1이 삽13을 내면 무효다. |
| skipsPassedSeatOnNextRound() | 유지 | 13삽과 14트 사이 패스한 자리는 닷끌 뒤에도 건너뛴다. |
| finishesWithLastBidder() | 유지 | 14트 이후 네 명 패스는 낙찰과 추가 선언 금지를 함께 보장한다. |
| sixPlayerAuctionIncludesSixSeats() | 유지 | 6인 좌석5 개시 후 다섯 자리 모두 응수할 기회가 있어야 한다. |
| rejectsInvalidOffers() | 유지 | 닷삽의 동수 트나 낮은 노는 이력에 추가되지 않는다. |
| preservesSnapshots() | 유지 | 끌13과 패스의 전후 기록을 분리해 과거 관측 변조를 막는다. |
| acceptsHigherNoTrump() | 유지 | 경쟁 중 닷노에서 엿노 응수가 허용된다. 낙찰 후 변경과 다르다. |
| comparesAllContracts() | 유지 | 모든 높이와 문양 조합에서 동수 노 우선과 풀 즉시 종료를 대조한다. |
| rejectsMissingCurrentContract() | 유지 | 현재 공약 누락은 첫 입찰 비교로 묵인하면 안 된다. 오류 문구는 기존 인터페이스다. |
| fullContractImmediatelyWins() | 유지 | 5인·6인 공히 첫 풀 직후 패스도 풀노 경쟁도 불법이다. |
| competingFullContractImmediatelyWins() | 유지 | 홉노 뒤 풀다리가 즉시 낙찰되는 경쟁 경계다. |
