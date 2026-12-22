# 개인판 F01·F02·B08-R2 적용

기준 `5f4b707` (기존 B08-R2 검증 `c977072` 이후 변경 보존). 사용자 채택에 따라 새 기본값을 적용했다. 연구에서 수익성이 동등함을 확정했다는 뜻은 아니다.

| 전략 | JVM 속성 (`mighty.experimental.` 뒤) | 개인판 |
|---|---|---|
| F01 | `trumpJokerFriendWaitForCall` | ON |
| F02 | `noTrumpJokerOpeningWinnerRequired` | ON |
| B08-R2 | `noTrumpRebidPriority` | ON |
| B08-R | `noTrumpRebidRevised` | OFF |
| B08 | `noTrumpRebidPaths` | OFF |

기존 ON 12개(입찰·운영)와 D15-R·D08-R2·D16·D17 및 `mighty.ai.promotionFriend`는 유지했다. 이외 실험 설정과 시간 상한은 바꾸지 않았다. 공장 기본값은 코드에 있고, 실험용 강제 true/false는 개별 JVM에서만 적용한다. 평가 및 브리지 준비안 캐시의 키가 전략 옵션을 구분한다. /health는 알려진 옵션만 공개한다.

## 동작

- **F01**: 기루에서 조커 지정 프렌드가 주공의 초구를 야당이 가져간 것을 봤다면, 그 뒤 실제 공개 리드와 승자를 추적한다. 야당의 선출에는 점수가 많아도 조커를 대신 쓰지 않는다. 주공이 선을 회수하고 낮은 기루나 아직 확보되지 않은 사이드를 직접 선출하면, 합법적으로 승리할 수 있을 때 조커로 받아준다. 확정 승구 및 탑 명예 카드의 소진에는 조커를 남긴다. 명시적 조커콜과 9구 사용 판단, 마지막 구의 효력은 기존 규칙을 따른다. 주공의 실제 손패를 보지 않는다. 조커로 응답하여 선을 가진 동안에는 선택 가능한 기루를 높게 반환한다. 확인된 사이드 A를 한 번 쓰고 반환하는 것도 허용한다. 공개 정보로 주공이 기루가 없음을 알면 기존 반환 정책에 맡긴다.
- **F02**: 노기루+조커 지정은 버린 뒤 남은 패로 합법적인 첫 승구가 계획되어야 한다. 초구 조커는 승리 카드가 아니며, 외부 마이티가 살아 있으면 보통 A를 독립 확정 승구로 보지 않는다. 보유 마이티, 외부 상위가 없는 일반 카드 등은 보존한다. 후보 생성과 최종 준비, 브리지 연속/독립 요청에서 확인한다. 기록상의 15·17노 일부 마이티 드로우 경로는 외부 마이티에 의존해 기본 ON에서는 제외되며, F02 명시 OFF의 기존 경로는 선별 테스트로 보호한다. 자체 탑→호출 계획은 유지되고, 초구프·일반 프렌드 등이 대안이며 무조건 노프렌드로 돌리지 않는다.
- **B08-R2**: 첫 15노 선언에 상대가 16기루를 부른 최초 응수에서만 적격 16노 또는 직접 17기루를 우선한다. 적격 미달과 후속 재경쟁은 기존 판단을 사용한다. B08-R 이전 연구의 근소하거나 반대인 실칩 결과와 넓은 신뢰구간은 [원 연구](b08r2-validation.md)에 그대로 있다. 외부 상대의 공격 가설은 실행판에 넣지 않았고, A의 바닥 전 기존 전환 등은 새 정책에서 임의로 변경하지 않았다.

## 재현

- 선별: `TrumpJokerFriendHandoffTest`, `NoTrumpJokerOpeningTest`, `MightyDrawJokerPreparationTest`, `MightyDrawPlanTest`, `NoTrumpSideAcePreparationTest`, `B08R2Checks`, 기존 프렌드·승구·재입찰 전략 관련 검사. 브리지 `:bridge:policyParity`, `:bridge:decisionStatusCheck`.
- 진단 자료: `TrumpJokerFriendReleaseReplay.java`는 16기루 낙찰·조커 지정·낮은 초구를 고정한 독립 배분에서 최초 야당 승구 이후 F01 OFF/ON 전체 구와 칩을 대응 재생한다. 전체 자연 입찰의 분포나 수익을 추정하는 실험은 아니다. `F02Probe.java`는 새 강제 노기루 배분에서 준비 및 플레이의 차이를 확인하는 비교용이다.
- Windows 패키지: `bot/package_personal.ps1 -Jdk <JDK 17>`은 소스 커밋별 새 디렉터리와 ZIP을 만들고 기존 실행기 및 자동 업데이트 채널을 건드리지 않는다. `VerifyPersonalF01F02Release.ps1`로 번들 JAR 해시, Windows x64, 실행 중 전략 및 HTTP 응답을 확인한다.
