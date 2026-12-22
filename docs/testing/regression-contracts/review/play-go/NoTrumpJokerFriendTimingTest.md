# mighty.ai.play.NoTrumpJokerFriendTimingTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| actualPlayUsesDevelopmentTopAndThenInvitesJokerWithoutAForcedMove() | 유지 | 엿노에서 삽Q 승리 후 실험을 켜면 다리K로 살핀 뒤 탑이 아닌 다리4로 조커를 부른다. 기본 삽J와 평가 경로가 유지되고 실제 선택의 변경 사유가 남아야 한다. |
| fullContractAndHandsWithoutRecaptureKeepTheOrdinaryPolicy() | 유지 | 풀노에는 실점 여유가 없고 마이티 없는 엿노에는 재회수 보장이 없다. 둘 모두 실험이 기존 삽J 승구를 덮지 않는다. |
| spentJokerCannotBeAnInvitationAndASeparatePlanIsNotReplaced() | 유지 | 초구에 무력한 조커를 이미 소모하면 재호출은 불가능하다. 미소모 상태여도 다른 운영이 지정한 트3은 임의 변경하지 않는다. |
| ordinaryReturnIsIndependentOfDeclarersExperimentAndUsesOnlyTheFriendView() | 유지 | 삽K로 이긴 프렌드 시야에서만 삽4 반환 실험을 켠다. 기본 조커 선출과 평가 정책을 구분해 주공 패를 아는 효과가 섞이지 않게 한다. |
