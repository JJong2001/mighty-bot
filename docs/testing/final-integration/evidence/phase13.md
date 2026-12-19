# 13차 전략 검수
Dot b83bb79부터는 full13.patch, 12차 적용 상태에서는 step13.patch 하나만 적용한다. 엔진 변경은 없다. 22개 실행 중 19개 통과, 3개는 현재 엔진에서 의도적으로 실패한다. 이전 1143 공개 무문양 오류는 이번 선택 실행에 포함되지 않았다.

- 264의 매개변수 4번은 CA CQ C5의 기대 초구가 C5에서 CA로 바뀌었다. 기존 실전 검사에서 먼저 실패해 공약 시험 경로 단언은 실행되지 않았다. 다른 16개 입력은 유지했다.
- seeksMightyAfterDrawingTrumpsAccordingToJokerExposure는 합법 손패로 CA 이후 HA 선출을 검사한다. 이후 정해진 수순을 재생하여 외부 기루가 소진된 시점에 조커 미출이면 CQ, 소진이면 C5를 기대한다. 미출에서 C5가 나와 실패했다. 두 경로는 중간 회전과 잔여 손패도 다르므로 조커만의 인과 효과로 해석하지 않는다.
- 349 securesOpeningBeforeJokerCall은 SA 초구 유지 및 다음 C2 실행을 검사한다. 두 수 모두 통과. 상대가 스페이드로 마이티를 강제 소모시키는 위험 때문에 S2를 정답으로 채택하지 않았다.
- 757 oppositionSpendsExposedAceWhenRuffing을 oppositionKeepsShortAceWhenRuffingOpening으로 바꿨다. HA 대신 H2를 요구한다. 현 엔진은 HA를 내 실패한다. 844의 세 장 대조는 H2 통과. 이후 마이티나 조커가 반드시 나온다고 가정하지 않는다.
