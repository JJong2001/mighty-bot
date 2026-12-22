# mighty.ai.play.OppositionNextPositionTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| keepsEitherEarlyOppositionLeaderWithAResponseBehindBothAllies() | 유지 | 앞의 두 야당 중 누구의 다리Q가 이겨도 여당 두 명 뒤에서 대응할 자리가 남는다. J로 지원하고 K로 굳이 선을 바꾸지 않는다. |
| leavesTheExistingChoiceWhenBothLeadersLeaveOppositionLast() | 유지 | 현재 Q 승자와 내가 모두 다음 구 야당 막자리를 만들면 다리J 지원을 유지한다. 자리 개선 사유가 나오지 않아야 한다. |
| overtakesToPutAnOppositionSeatBehindBothAllies() | 유지 | 다리Q를 K로 앞질러야 다음 구 여당 두 명 뒤에 야당이 온다면 기루와 노기루 모두 K로 이긴다. 판단 근거까지 확인한다. |
| preservesAConfirmedSideMasterBeforeImprovingPosition() | 유지 | 이미 다리A가 빠져 K가 확정 탑이면 자리 개선보다 별도 승구가 중요하다. 동료 J에 T를 붙인다. |
| aPriorRuffBeatsBothDiamondsAndLeavesTheExistingChoice() | 유지 | 동료 트2 간을 다리K로 넘을 수 없다. 자리 변경이 불가능하므로 다리J를 싣는다. |
| doesNotChangeTheCardWhenSomeoneStillHasToPlay() | 유지 | 다리Q에 아직 막자리 응수가 남았다. K를 내도 다음 선을 확정할 수 없어 자리 변경을 이유로 들지 않는다. |
| leavesTheLastTrickAndUnrevealedTeamToTheUsualPolicy() | 유지 | 종구 단독 다리K와 프렌드 미공개를 구분한다. 전자는 다음 구가 없고 후자는 편을 확정할 수 없어 모두 자리 개선을 적용하지 않는다. |
