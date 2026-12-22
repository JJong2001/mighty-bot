# mighty.ai.bidding.WeakFifteenExperimentTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| boundaryHasALegalFifteenAtBothHeightsAndCanUseOneRoll() | 유지 | 조커 다리KT4의 13트·14트 응수에서 닷다리 후보와 실제 혼합 선택을 구분한다. |
| clearlyWeakAndStrongHandsAreOutsideTheExperiment() | 유지 | 물패 위주 약패와 트 AKQ 장문양, 마쪼 풍부한 패는 약한 닷 실험에 편입하지 않는다. |
| normalBidChoiceIsPreserved() | 유지 | 트 AKQJ로 정상 닷트를 선택하면 실험 비율이 결과를 덮지 않는다. |
| noOfferPriorFifteenAndTimeoutDoNotTrigger() | 유지 | 의무 개시·기존 닷트·시간 소진에서 경계패 실험을 차단한다. |
| disabledExperimentMatchesTheOrdinaryPassAcrossEligibleHeights() | 유지 | 13트와 14트에 기본 실전과 실험 0% 모두 패스로 일치한다. |
| fixedSeedRollRecoversBothTargetFrequencies() | 유지 | 시드 2026의 1만 회 중 0·981·1971은 난수 재현성만 보호하며 전략 수익의 증거는 아니다. |
