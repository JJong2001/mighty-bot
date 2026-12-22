# mighty.ai.play.HonorGambleTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| ordinaryCandidatesDoNotRequireSpecificSpadeInsuranceOrKingEvidence() | 유지 | 트J 위 K 또는 Q를 시도할 기회는 삽 보험이나 특정 앞선 비딩 유무만으로 막지 않는다. 후보 생성 검사다. |
| recommendsInsuredHonorsInDifficultConvertedContract() | 유지 | 어려운 전환 공약에서 다른 선 회수와 분포가 뒷받침될 때 트K·Q를 시도하고 보장이 필요한 패에는 마이티를 쓴다. 세 고정 패의 정책 회귀다. |
| keepsGuaranteedJokerWhenHonorsFailConfirmation() | 유지 | 끌J에 K나 Q 후보가 있어도 뒤에 A가 남아 확정되지 않으면 조커로 승리한다. |
| protectsPartnersWinningTrumpWithoutSpendingQueenOrKing() | 유지 | 추정 프렌드의 끌J에 4로 선을 지키거나 조커로 뒤 A를 막는다. KQ로 불필요하게 덮지 않는다. |
| confirmedSuccessesMustAlsoPayForLossesAcrossTheSameDeals() | 유지 | 승수 증가만으로 큰 손실을 덮지 못한다. 정산 개선이 확인되는 동일 배분 결과만 인정한다. |
| comparesPairedImprovementWithoutAnAbsoluteSuccessThreshold() | 유지 | 24쌍에서 8→12승 개선처럼 절대 승률이 낮아도 실익이 있으면 허용한다. 한 판 차이와 순손실은 제외한다. |
