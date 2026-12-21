# S00: 전략 설정 대조와 고정 표본 캐시 검증

기준 개인판 `e0558fe`. AGENTS.md, 전략 README·DEVELOPMENT와 입찰·주공·프렌드·야당 역할 문서를 기준으로 확인했다. 실전 기본값·시간은 변경하지 않았다.

## 현재 기본값

모든 속성은 별도 JVM 설정이 없는 코드 기준이다. 아래는 12개 전략 묶음이다. 공개 입찰 추론의 하이브리드와 기존 모델 대체 경로는 두 속성이지만 한 묶음이다.

| 기본 ON | 실제 속성 |
|---|---|
| 15 진입 자격·상대 낙찰 분리 | `mighty.experimental.splitFifteenEntry` |
| 공개 입찰 맥락 | `mighty.experimental.contextualAuction` |
| 바닥/상대 배분 추론 | `mighty.experimental.auctionPosteriorHybrid`, 하이브리드 OFF 시 `mighty.experimental.auctionPosterior` 폴백 |
| 조커 프렌드 호출·타이밍 | `mighty.experimental.noTrumpJokerFriendTiming` |
| 조커 프렌드 일반 카드 반환 | `mighty.experimental.noTrumpJokerOrdinaryReturn` |
| 주공 중간 토스 | `mighty.experimental.noTrumpMidToss` |
| 프렌드 중간 토스 연계 | `mighty.experimental.noTrumpMidTossFriend` |
| 20 낙찰 반환 신호 | `mighty.experimental.friendFullAwardReturn` |
| 승격 프렌드 비교 | `mighty.ai.promotionFriend` |
| 야당 잔여 승구 전망 | `mighty.experimental.oppositionForecast` |
| 득점 뒤 야당 공격 재평가 | `mighty.experimental.oppositionAttackRefresh` (전망 ON 필요) |
| 야당 경계·선 전달 | `mighty.experimental.oppositionGuardHandoff` |

연구 대상 10개는 모두 기본 OFF: `noTrumpRebidPaths`, `noTrumpNamedAcePromotion`, `friendEntryPlanning`, `trialJokerRecovery`, `declarerJokerManagement`, `friendJokerManagement`, `oppositionJokerManagement`, `oppositionSuitSharing`, `jointContractPlanning`, `preserveOperationalBurials`. E04-A는 E02와 실전 5인 준비 조건 필요. 이번 비교에서 제외된 기본 OFF 옵션은 O05의 `oppositionDefenseDeadline`·`oppositionResidualSuit`, E04의 `sharedPreparationDeadline`·`cacheCompletedRiskProofs`. E03은 재생 결과가 정확히 같은 계산의 기본 재사용으로, 실험 전략 하나 더 켜는 방식이 아니다.

## 고정 표본 대조

`S00CacheIsolation.java`에서 동일 13장·계약·배분 시드의 평가 함수를 직접 호출했다. 3개 완료 배분, 네 가지 준비 키(기본 지명·지명 강제·공개 ♣ 반환·공개 ♥ 반환), 두 정책 설정. **별도 JVM OFF·ON 각 1회, 동일 JVM OFF→ON→OFF 및 ON→OFF→ON**, 총 32개 기록에서 8개의 대응 그룹 결과가 완전히 일치했다. 각 동일 키의 반복과 원래 설정 복귀 시 같은 캐시 값을 얻었고, 다른 설정 또는 다른 지명/반환 계획끼리는 같은 캐시 객체를 재사용하지 않았다. ♥ 반환 신호는 해당 표본의 실제 재생 결괏값도 달랐다. 이 검증은 준비 정산 캐시 한 경로의 고정 계산 동등성이지, 벽시계 기반 선택의 순서 독립성이나 모든 진입점에 대한 증명은 아니다.

원자료: `s00-data/cache-parity.tsv`. Java 17에서 엔진 클래스와 함께 이 파일 및 `D08ResearchFlags.java`를 컴파일한 뒤 `mighty.ai.evaluation.S00CacheIsolation 0|1|0,1,0|1,0,1`. 종단/준비 실험에서 동일 JVM으로 서로 다른 옵션을 번갈았던 D08 이전 D06·B08·E02/E04 등의 자율 준비 평가와 외부 테스트의 평균은 후보 발견 자료로만 취급한다. 준비를 고정한 순수 플레이·법률 테스트는 같은 정산 캐시 문제의 직접 증거가 아니다. D08 소스 캐시 분리 이후라도 시간 제한 측정은 별도 계측한다.

## 좌석별 정책 범위

S01/S02 실제 플레이에서 카드를 내는 좌석 직전에 실험 프로퍼티를 설정하고 검증한다. S05는 입찰·준비·플레이 각 실제 호출을 직렬화하고 워커 종료를 확인한 뒤 다음 좌석 설정으로 바꾼다. 내 정책 내부의 가상 상대가 같은 평가 정책을 따르는 것과 실제 상대 네 명이 기본 정책으로 판단하는 것은 별개다. 실제 엔진과 배포기의 전역 기본값을 바꾸는 장치가 아니다.
