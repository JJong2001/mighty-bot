# 유효 회귀와 아직 결론내리지 않은 실패

기준 병합본: `46bf827974f0a69286a0217f1bcd3a575f61c9c8`. 아래는 시간 제한에 크게 의존하지 않는 재현 사례와 전략 합의가 필요한 후보를 우선 적은 것이다. 스냅샷이 달라졌다는 이유만으로 엔진 결함이라고 하지 않는다.

## 높은 반환과 낮은 반환이 충돌 (FR-02, 우선)
- **ID:** `MightyDrawJokerPlayTest.takesWithJokerAndReturnsTheVisibleRequest`.
- **공개 이력:** 15노 조커프. 주공 ♠K→♠Q, 둘째 구에서 야당 ♠A가 나온다. 야당 ♥A 선출에 주공이 자유 버림 ♦8로 반환을 요청한다. 프렌드가 조커로 이긴 뒤 프렌드는 ♠9 ♦7 ♦3 ♥8 ♥9 ♣4 ♣5를 보유한다.
- **기존 기대:** ♦7. 공개된 요청 문양을 높은 쪽으로 돌려 주공의 개발을 돕는 기존 운영. 반례에서는 낮은 반환이 합리적일 수 있다.
- **실제:** 같은 테스트가 1e617ff에서 통과, 병합본은 ♦3. `RulePlayPolicy.compareScoreOpportunity`와 평가 경로가 새 `MightyDrawPlay`를 기존 `MightyDrawJokerPlay`보다 먼저 적용한다. 새 `MightyDrawPlay.send`는 같은 문양 중 최소 랭크를 고른다.
- 영향: 다른 합법 카드를 고른 회귀는 재현됐다. 같은 배분에서 실칩 차이는 아직 미확인. 높은/낮은 반환 선택을 기대값만 바꿔 없애지 않는다.
- 재현: `gradlew.bat test --tests '*MightyDrawJokerPlayTest.takesWithJokerAndReturnsTheVisibleRequest' --offline`.

## 공약 이력 기록 중 준비 상태 불일치 (BID-01, 우선)
- **ID:** `StrategicRoundIntegrationTest.publishesOnlyActualContractChanges`.
- 준비 과정에서 풀 공약 이력 변경을 공개하고 실제 게임 상태에 반영해야 한다.
- 1e617ff와 46bf827 모두 `RoundPreparation.chooseFriend`에서 준비된 묻기/공약과 실제 상태 불일치 예외. 새 병합 회귀가 아니다.
- 먼저 테스트가 공약 변경 사이에 재사용한 준비 상태와 `RoundService.advance`의 계획 캐시·액션 순서를 대조한다. 테스트 문제와 실제 API 문제를 아직 확정하지 않는다.
- 재현: `gradlew.bat test --tests '*StrategicRoundIntegrationTest.publishesOnlyActualContractChanges' --offline`.

## 새 친구 수순 검사와 기존 반환 신호 충돌 후보 (FR-02)
- **ID:** `FriendReturnTransitionTest.returnDevelopedOpeningAndUnblockConfirmedRun`.
- 공개 이력: 16노 조커프, 주공 ♠6에 프렌드 ♠K로 승리, 다음 구 ♣ 지정 조커로 잡음. 테스트는 다음 ♣Q 기대, 병합본은 ♠9.
- 기대 역할: 조커로 선언한 문양과 주공이 처음 요청한 문양이 다를 때 무엇이 더 강한 반환 요청인지 확인 필요. 해당 단계가 이 검사의 첫 실패라 이후 ♣Q 지원 단언은 별도 확인이 필요하다. 1e617ff에 이 테스트 메서드는 없음.
- 재현: `gradlew.bat test --tests '*FriendReturnTransitionTest.returnDevelopedOpeningAndUnblockConfirmedRun' --offline`.

## 버림/조커콜 비교 (DECL-03)
- **ID:** `JokerCallDiscardTest`. `keepsGunWhenMightyFriendLeavesJokerOutside`와 `keepsExistingDiscardsWhenJokerIsTheFriend`는 1e617ff에서도 같은 묻기 차이로 실패. `keepsExistingDiscardsWhenDeclarerHoldsJoker`는 기존 전체 검사에선 통과, 새 선별 실행은 ♦5를 묻음.
- 기대값 단독 변경 금지. 실제 조커콜 카드 보존, 프렌드 유입과 공약 기록, 전체 같은 배분 정산을 확인한다. 시간 제한 표본 수를 재현에 같이 적는다.
- 재현: `gradlew.bat test --tests '*JokerCallDiscardTest' --offline`.
