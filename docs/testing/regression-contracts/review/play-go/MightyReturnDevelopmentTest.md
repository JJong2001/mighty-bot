# mighty.ai.play.MightyReturnDevelopmentTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| takesOnlyBrokenMainWithMightyWithoutSpendingClubAceOrJoker() | 유지 | 풀끌→풀노에서 반환 끌6에 K가 나왔으면 주공이 마이티로 잡아 A와 조커를 주력 개발에 남긴다. |
| aPossibleJokerCallDoesNotVetoAnUnbrokenOwnLeadSequence() | 유지 | 총이 외부에 있어도 주공이 선을 유지하면 당장 빵을 맞지 않는다. 끌J 반환에 K가 나온 시점에 마이티로 잡는다. |
| doesNotStealAnAlreadySecuredFriendClubKing() | 유지 | 프렌드가 끌K로 이미 이기는 경우 같은 카드라도 주공 A로 선을 빼앗지 않는다. |
| savesMightyWhenMainIsReadyOrASideStillNeedsControl() | 유지 | 끌 AKQJ가 완성되었거나 다리·삽이 별도 회수를 필요로 하면 무조건 끌에 마이티를 쓰지 않는다. |
| aLowerSecuringCoverKeepsTheMasterLeadWithoutSpendingMighty() | 유지 | 끌8 반환에 T만 나오면 Q로 일반 승리하여 마이티와 A를 모두 남긴다. |
| evenASingleUnestablishedSideCardNeedsTheMightyEntry() | 유지 | 주공에게 삽5가 남았다. 끌7까지 나오면 8로 싸게 이기고 Q까지 나오면 K를 쓰며 마이티를 보존한다. |
