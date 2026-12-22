# mighty.ai.play.FullNoTrumpAwardReturnIntentTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| requiresActualAwardFromTheDeclarerAndTheSameHistory() | 유지 | 풀삽 낙찰 증거는 선언자·공약 이력·풀노 종료가 일치해야 인정한다. 빈 입찰과 다른 주공도 배제한다. |
| usesEvidencedAwardInBothPlayPathsOnlyWhenEnabled() | 유지 | 풀삽→풀다리→풀트→풀노에서 기본 트K와 실험 삽Q를 구분한다. 실험 선택을 보편 정답으로 선언하지 않는다. |
| keepsActualCallSignalAndLegalFallback() | 유지 | 실험 중에도 실제 끌 호출이면 7, 삽이 없거나 낙찰 증거가 없으면 트K를 돌려 적용 범위를 제한한다. |
| keepsRepeatedEighteenAndFullSignalForLowerAward() | 유지 | 엿노 낙찰 뒤 덜다리와 풀다리가 반복되면 후속 풀트만 보고 다리K 반환 신호를 잃지 않는다. |
| doesNotForceMightyFriendToOvertakeDeclarerKingJustBecauseItHoldsAce() | 유지 | 풀노 실험을 켜도 엿끌에서 주공 끌K가 앞서는 상황은 그대로 둔다. A를 가진 프렌드는 2로 따르는 기존 동작을 격리 검증한다. |
