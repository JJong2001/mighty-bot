# mighty.ai.bidding.BiddingExamplesTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
| opensAndAssessesExamples(Example)[1] | 유지 | 다리 KJ72와 끌A 회수로 닷다리 개시와 엿 상한 구분 |
| opensAndAssessesExamples(Example)[2] | 유지 | 다리 9832에도 트AK와 조커가 있어 닷 시작, 엿은 후보 한도 |
| opensAndAssessesExamples(Example)[3] | 유지 | 끌 KT63에 트A로 진입하지만 추가 상위가 부족해 닷 제한 |
| opensAndAssessesExamples(Example)[4] | 유지 | 마이티와 삽J83·다리J542로 닷삽과 닷다리 모두 허용 |
| opensAndAssessesExamples(Example)[5] | 유지 | 삽 JT95에 사이드 A가 없어 의무 13삽만 확인 |
| opensAndAssessesExamples(Example)[6] | 유지 | 끌 A842와 삽K 초구로 닷끌은 가능하나 엿 강제 안 함 |
| opensAndAssessesExamples(Example)[7] | 유지 | 삽 AT74와 다리 QJ9에서 사용자가 닷삽 시작을 확인했다. 엿은 기존 후보 생성 상한이며 실제로 응수하라는 뜻은 아니다. |
| opensAndAssessesExamples(Example)[8] | 유지 | 트 J982와 끌AK 덕에 닷트 가능하며 상한 엿은 실제 응수와 별개 |
| opensAndAssessesExamples(Example)[9] | 유지 | 끌 J842와 마이티로 닷끌 및 엿 상한 후보 확인 |
| opensAndAssessesExamples(Example)[10] | 유지 | 트 T763뿐이고 삽K 두 장 외 지원이 없어 의무 13트 |
| competesOnlyWhenSupported(Example)[1] | 유지 | 13다리는 닷다리 경쟁하되 상대 닷다리에는 겹침을 고려해 패스 허용 |
| competesOnlyWhenSupported(Example)[2] | 유지 | 낮은 다리 네 장으로 상대 닷다리에 닷노 전환 허용하며 엿다리 경쟁 강제 안 함 |
| competesOnlyWhenSupported(Example)[3] | 유지 | 13다리에는 닷끌이나 같은 닷끌에 추가 인상은 자원 부족 |
| competesOnlyWhenSupported(Example)[4] | 유지 | 다리 겹침이 강해지면 마이티프 가능성이 있어 패스 허용 |
| competesOnlyWhenSupported(Example)[5] | 유지 | 삽 JT95에서 의무 개시와 달리 13다리에도 자발 경쟁 배제 |
| competesOnlyWhenSupported(Example)[6] | 유지 | 끌A 네 장이어도 닷끌 상대로 올릴 사이드 회수가 부족 |
| competesOnlyWhenSupported(Example)[7] | 수정 | 상대 13다리에 처음 닷삽을 부르는 기존 검사와 별도로, 내가 닷삽을 부른 뒤 상대 닷노와 세 명의 패스를 거쳐 돌아온 차례에는 패스하는지 확인한다. |
| competesOnlyWhenSupported(Example)[8] | 유지 | 13다리 후 끌AK로 닷트 경쟁, 닷트 상대 패스는 별도 항목 |
| competesOnlyWhenSupported(Example)[9] | 유지 | 마이티 보유로 낮은 입찰에 패스도 허용하며 엿끌 넘기지 않음 |
| competesOnlyWhenSupported(Example)[10] | 유지 | 트 T763은 13다리나 13트에 자발 경쟁하지 않는다 |
| addingEntryChangesPassDecision() | 유지 | 트K를 A로 바꾸면 독립 승구가 생겨 삽 JT95도 13다리에 경쟁 |
| distinguishesIndependentReturns() | 유지 | 삽 KQJT7 단일 회수에서 트A를 더하면 닷노나 위장을 허용하되 복원 가능성 확인 |
| generalizesAcrossLowRanks() | 유지 | 삽·다리 물패만 교체해도 KJ와 끌A가 남아 엿 상한 보존 |
| generalizesAcrossSuits() | 유지 | 다리 대신 트 KJ72로 동일 회수와 닷 개시를 검증 |
| losingSideEntryChangesViability() | 유지 | 끌A 제거 시 삽K 초구는 남아 닷 가능하나 삽Q면 진입도 제거 |
| movingMightyChangesSuitPlan() | 유지 | 삽A를 K로 바꾸면 다리의 마이티 자원이 사라져 닷으로 제한 |
| opensFullAndSignalsTheMightySuitBeforeNoTrump() | 유지 | 삽 KQJ와 조커 및 복수 사이드 A로 풀삽 신호 후 풀노 전환, 자원 하나씩 빠진 반례 포함 |
| opensFullNoTrumpBeforeKittyWithBothSpecialsAndEstablishedHearts() | 유지 | 마쪼와 트 또는 다리 AKQJT6으로 선풀을 확인하고 조커 제거와 비교 |
| passesOverFifteenHeartsWithTheAdjudicatedFourHeartHand() | 유지 | 상대 닷트와 내 트 J982 겹침은 끌AK만으로 인상을 강제하지 않는다 |
| preservesEarlierTrumpLessons() | 유지 | 트 KQT7 조커와 끌 여섯 장 마이티의 과거 후보 한도를 구분하는 호환성 검사 |
| removingJokerChangesPlan() | 유지 | 다리 9832에서 조커가 빠지면 트AK만으로 기루 통제가 부족 |
| strongerNoTrumpDoesNotCreateAnEntryForAnUnsupportedSuit() | 유지 | 삽 AQ9754 등 물패 네 장 조합은 엿노 이상에서 상대 높이만으로 풀삽을 만들지 않는다 |
