# mighty.application.round.StrategicRoundIntegrationTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| strategicPoliciesCompleteAllTrumpCandidates() | 유지 | 강제로 부여한 닷 공약 전부에서 세팅 포함 50장과 20점 보존을 확인한다. |
| strategicAuctionToFinalScore() | 유지 | 실전 입찰 40판을 완주하며 딜미스 자격과 공약 변경 단계, 플레이 중 이력 고정을 확인한다. |
| recommendationsDoNotUseHiddenHands(Trump)[1] | 유지 | 닷삽 출발에서 상대 2·3의 패만 맞바꿔도 주공과 다음 자리 추천은 같아야 한다. |
| recommendationsDoNotUseHiddenHands(Trump)[2] | 유지 | 닷다리에서도 숨은 두 손 교환은 준비와 초구 관측에 영향을 주면 안 된다. |
| recommendationsDoNotUseHiddenHands(Trump)[3] | 유지 | 닷트 배분에서 상대 패를 바꿔도 공개된 첫 카드까지 같으면 응수도 같아야 한다. |
| recommendationsDoNotUseHiddenHands(Trump)[4] | 유지 | 닷끌은 총 문양 변경이 있어도 숨은 손 교환으로 추천이 바뀌면 안 된다. |
| recommendationsDoNotUseHiddenHands(Trump)[5] | 유지 | 닷노 개시에서도 비공개 상대 패를 추론에 직접 쓰는 회귀를 막는다. |
| publishesOnlyActualContractChanges() | 유지 | 풀삽→풀다리→풀삽→풀노의 반복 신호를 보존하고 플레이 중 추가 전환을 막는다. |
