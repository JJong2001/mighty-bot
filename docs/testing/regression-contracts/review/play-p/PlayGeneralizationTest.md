# mighty.ai.play.PlayGeneralizationTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| independentOpeningSignalsUseTheSameSoftEvidenceForKQJ() | 유지 | 조커프의 끌 K·Q·J·T 초구가 모두 주공 상위의 약한 단서로만 들어오며 중복 집계되지 않는지 본다. |
| mightyAndSameSuitAceRequestsDoNotClaimIndependentUpperControl() | 유지 | 끌Q로 마이티나 끌A를 요청할 수 있으면 주공 자력 상위라는 독립 신호를 부여하지 않는다. |
| jackAfterAceKingHaveGoneIsAnOrdinaryAttemptInTrumpAndSideSuit() | 수정 | 끌 기루의 초구 끌A 위반을 다리A 선취 후 끌AK 소진으로 고쳤다. 막자리 프렌드가 기루와 외부 모두 남은 Q에 덮일 수 없어 J로 이긴다. |
| multipleLivingUppersAreNotEquivalentToOneRemainingBlocker() | 유지 | 트 기루에서 끌AK 소진 전후 프렌드 J 위에 남는 후보가 세 장에서 한 장으로 줄어드는지 본다. |
| movingTheSameHiddenUpperCandidatesBehindChangesTheAttemptRisk() | 유지 | 끌Q 하나가 남아도 막자리와 두 번째 자리의 J 뒤에 있는 위협 수가 달라야 한다. |
| originalKingAttemptStillUsesTheSameRelativeComparison() | 유지 | 초구 끌8에 막자리 K7로 K를 쓰면 마이티를 남기고 확실하게 이긴다. |
| developmentUsesRemainingBlockersRatherThanAbsoluteTenBoundary() | 유지 | 끌98은 외부 T만 남으면 승격될 수 있지만 TJ 둘이 버티면 자체 장수만으로는 부족하다. |
| bypassedOrdinaryControlWorksOutsideTrumpAndAfterRankPromotion() | 유지 | 마이티와 끌AK가 사라진 뒤 주공이 끌J에 조커를 쓴 행위는 승격된 Q를 우회한 정황으로만 기록한다. |
| tracingCannotChangeTheFinalPolicySelection() | 유지 | 트 기루에서 끌J 시도 시 기록 기능을 켜도 최종 선택이 같고 하나의 판단만 남아야 한다. |
| jokerReturnFallbackReadsQueenConnectedControlWithoutKingSpecificOpening() | 유지 | 곱노 조커프가 다리2 호출을 받은 뒤 초구 끌Q의 상위 연결을 읽고 89 중 높은 9를 반환한다. |
| bypassSignalComparesTheCurrentWinnerEvenThoughItIsAlreadyOnTheTable() | 유지 | 트A 소진 후 테이블 위 트Q를 기준으로 주공 조커 사용이 K 우회 단서가 되지만 K 보유 가능성은 남긴다. |
| sideControlSignalDoesNotActivateTheLegacyTrumpAceSupportFlag() | 유지 | 트 기루에서 끌K에 조커를 쓴 것은 외부 끌A 우회 단서로만 남아야 하며 기루A 지원 신호는 켜지지 않는다. |
