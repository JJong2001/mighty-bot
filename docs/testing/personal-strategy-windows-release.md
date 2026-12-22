# Windows 개인판: 주공 전략 채택

기준 8c72759. 사용자 확정으로 D15-R, D08-R2, D16, D17 후보 생성 기본 ON, B08-R OFF 유지. D08-R2 발동 조건과 D17 확증·위험 확인은 그대로다. D16 반례 #16은 ♣K→♥4를 사용자 운영으로 채택한 것이다. 실제 그 배분의 −4칩은 숨기지 않는다.

## 기존 전략 대비

- 기존 ON 12개 그대로: contextualAuction, splitFifteenEntry, auctionPosterior, auctionPosteriorHybrid, noTrumpJokerFriendTiming, noTrumpJokerOrdinaryReturn, noTrumpMidTossFriend, friendFullAwardReturn, noTrumpMidToss, oppositionForecast, oppositionAttackRefresh, oppositionGuardHandoff. 기존 내부 promotionFriend도 그대로다. auctionPosterior 계열은 기존 하이브리드 우선순위, 야당 attackRefresh는 기존 forecast 의존성을 유지한다.
- 새 ON 4개: declarerFriendWinnerYieldRefined, declarerMightyJokerRotation, declarerNoTrumpSideLoss, noTrumpLongMainFullReturn. 실전·경량과 브리지가 같은 엔진 기본값을 읽는다. D15-R 활성화 시 구 D15 분기를 중복 실행하지 않는다.
- 나머지 OFF: noTrumpRebidRevised, noTrumpRebidPaths, declarerFriendWinnerYield, declarerMightyRotation, trialJokerRecovery, declarerJokerManagement, friendJokerManagement, oppositionJokerManagement, noTrumpDeficitHonorFriend, friendOrderedFullReturn, declarerOrderedFullReturn, noTrumpOpeningHonorSignal, noTrumpJokerReturnSignal, noTrumpNamedAcePromotion, friendEntryPlanning, oppositionSuitSharing, jointContractPlanning, preserveOperationalBurials, sharedPreparationDeadline, cacheCompletedRiskProofs, oppositionDefenseDeadline, oppositionResidualSuit. 기본 재입찰은 기존 경로로 작동한다.
- 준비·입찰 캐시는 같은 엔진의 미지정 기본값이 고정이고 명시적 옵션은 `EvaluationOptions.snapshot()`으로 키가 분리된다. 실행 JVM의 `/health`에서 알려진 옵션만 확인한다. 명시적 OFF는 시험용으로 계속 지원하며, 일반 실행에는 JVM 인자가 필요 없다.

## 배포

`bot/package_personal.ps1 -Jdk <Windows-x64-JDK17>`는 커밋한 작업 트리에서 새 폴더와 ZIP을 만든다. 기존 아티팩트와 업데이트 피드는 건드리지 않는다. 공개 업데이트 주소는 개인판에 넣지 않아 다른 빌드로 덮이지 않는다. ZIP 전체를 풀고 `MightyBot.exe`를 실행한다. `PERSONAL-BUILD.txt`의 커밋과 브리지 JAR 해시를 `/health`의 해시와 대조할 수 있다.

`personal-release-defaults.jvmargs`는 현재 채택 프로필 재현용이며 기본 실행에는 쓰지 않는다. 이전 `declarer-final-*.jvmargs`는 과거 실험 비교를 위해 그대로 보존한다. 후속 대상은 B08-R/B09 재입찰 재설계와 D16 조커 선사용의 손익 경계이며, 이번 빌드에서 바꾸지 않았다.
