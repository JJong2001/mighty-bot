# 경량화 단계에서 확인한 우선순위

- **H-01 준비 상태 불일치**: `StrategicRoundIntegrationTest.publishesOnlyActualContractChanges`의 정상 20♠ → 20♦ → 20♠ 선언·준비 후 FRIEND 단계에서 20노로 바꾸면, 다음 `RoundService.advance`가 `RoundPreparation.chooseFriend`에서 버림 때 저장한 `pending`과 현재 공약을 비교하다 예외를 던진다. `RoundState.reviseContract`가 허용한 전이임을 유지하고 회귀를 빨간 상태로 남긴다. 브리지의 실제 호출 순서에도 가능한지는 별도 확인한다.
- **A-01 조커 프렌드 반환 판단**: `MightyDrawJokerPlayTest.takesWithJokerAndReturnsTheVisibleRequest`, `SupportFlowTest.jokerRecoveryReadsDeclarersFreeDiscardInsteadOfOldPrimary`. 합병된 낮은 반환 처리기가 기존 공개 반환 요청의 분기를 가로챈다. 두 건은 요청 유형·높이가 서로 달라 둘 다 유지한다. 수정 방향은 반환 랭크 일괄 변경이 아니라 적용 순서와 확정 공개 요청 보존이다.
- **F-01 확인된 결과 변동**: `NoTrumpRebidRiskTest.liveLedgerStillAllowsASeventeenNoTrumpWithAnEstablishedSide`는 Core에서 실패, 같은 엔진의 선택 실행에서는 통과. 원인은 시간/표본 경로 계측 전에는 미확정이다. 기대값을 현재 선택으로 교체하지 않는다.
- **B-01 바닥 변경 시점**: 40판 전략 통합의 seed 2에서 15노→16♥은 바닥 전 합법 변경이었다. 원래 검사는 이력을 모조리 FRIEND 단계로 가정했다. 변경이 일어난 단계에서만 판정하도록 고쳤다. H-01의 예외는 다른 경로다.
- **E-01 프렌드 공개 상태**: `CommonChoiceConsistencyTest.ordinaryOpeningSupportIsNotEquivalentWhenEnemiesCanRuffBehind`는 첫 구에 마이티가 아직 제출되지 않았는데 그 마이티로 지정된 프렌드가 공개된 것으로 넣었다. 합법 전체 배패와 실제 첫 제출로 재구성했다. HA/SA 후보의 합법성과 HA의 비확정을 확인하며, 관측된 카드가 무엇인지는 검증 후 별도로 판단한다.
