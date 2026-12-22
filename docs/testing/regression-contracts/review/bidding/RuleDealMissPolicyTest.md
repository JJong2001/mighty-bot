# mighty.ai.bidding.RuleDealMissPolicyTest

| 메서드와 순번 | 판정 | 개별 검수 근거 |
|---|---|---|
+| evaluatesProtection(String, boolean, int)[1] | 유지 | 삽 받침 없는 마이티는 긴 다리로 보호되지 않아 선언 |
| evaluatesProtection(String, boolean, int)[2] | 유지 | 삽2가 있어 강제 소모를 피하므로 유지 |
| evaluatesProtection(String, boolean, int)[3] | 유지 | 삽이 없어도 마쪼의 회수 두 경로를 보전 |
| evaluatesProtection(String, boolean, int)[4] | 유지 | 트T와 다리T 모두 고립돼 보호 0점으로 선언 |
| evaluatesProtection(String, boolean, int)[5] | 유지 | 트T만 받쳐 보호 1점으로 부족 |
| evaluatesProtection(String, boolean, int)[6] | 유지 | 각각 받침이 생긴 두 T는 지원 두 점이라 유지 |
| evaluatesProtection(String, boolean, int)[7] | 유지 | 트 한 문양의 JT도 물패가 받쳐 두 점으로 유지 |
| evaluatesProtection(String, boolean, int)[8] | 유지 | 트 JT만 있고 물패가 없어 서로를 받침으로 세지 않는다 |
| evaluatesProtection(String, boolean, int)[9] | 유지 | 트가 다섯 장이어도 T 한 점만 보호해 선언 |
| evaluatesProtection(String, boolean, int)[10] | 유지 | 트A는 보호 한 점이지만 조커 외 회수가 있어 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[1] | 유지 | 삽2 한 장으로 마이티를 지키면 두 정책 모두 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[2] | 유지 | 삽23으로 받침이 늘어도 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[3] | 유지 | 다리 네 장과 무관하게 삽2로 마이티 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[4] | 유지 | 다리 다섯 장으로 늘어도 마이티 보호가 근거 |
| followsModeSpecificCriteria(boolean, String, boolean)[5] | 유지 | 조커 외 점수나 승구가 없어 선언 |
| followsModeSpecificCriteria(boolean, String, boolean)[6] | 유지 | 삽K 하나는 A가 아니므로 조커와도 선언 |
| followsModeSpecificCriteria(boolean, String, boolean)[7] | 유지 | 트A2가 별도 회수라 다리 길이와 무관하게 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[8] | 유지 | 다리T 네 장 문양 한 점만으로는 선언 |
| followsModeSpecificCriteria(boolean, String, boolean)[9] | 유지 | 다리 저점 네 장은 공격 근거가 안 돼 선언 |
| followsModeSpecificCriteria(boolean, String, boolean)[10] | 유지 | 트A 네 장 문양의 독립 승구를 보전 |
| followsModeSpecificCriteria(boolean, String, boolean)[11] | 유지 | 트A 세 장 문양과 긴 다리 조합도 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[12] | 유지 | 끌T 반점으로 오마 자격을 충족해 선언 |
| followsModeSpecificCriteria(boolean, String, boolean)[13] | 유지 | 끌Q 한 점은 오마 기준 미만이 아니어서 불가 |
| followsModeSpecificCriteria(boolean, String, boolean)[14] | 유지 | 조커와 두 T를 각 두 물패로 지켜 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[15] | 유지 | 조커와 트J 다리T 보호 두 점을 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[16] | 유지 | 트A23과 두 장 삽에서도 회수력 보전 |
| followsModeSpecificCriteria(boolean, String, boolean)[17] | 유지 | 마쪼 동시 보유로 유지하는 실전 진입 확인 |
| followsModeSpecificCriteria(boolean, String, boolean)[18] | 유지 | 육마 8장 마이티 보유 시 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[19] | 유지 | 육마 8장 조커만 있어도 오마와 달리 유지 |
| followsModeSpecificCriteria(boolean, String, boolean)[20] | 유지 | 육마 물패만으로 0점 경계 선언 |
| followsModeSpecificCriteria(boolean, String, boolean)[21] | 유지 | 육마 끌A 한 점으로 자격 미달 |
| respectsEligibilityAndPriorOffer() | 수정 | 삽2가 마이티를 받치면 자격과 무관하게 유지해 오탐했다. 물패만으로 6칩 선언과 5칩 금지 및 선입찰 후 금지를 분리한다. 13끌은 자격 검사용 합성 이력이다. |
| sixPlayerRestingRoundKeepsSpecials() | 유지 | 육마 휴식은 10장이어도 마이티와 조커를 각각 보전하고 전부 물패인 경우만 선언한다. |
| keepsFourCardJokerHandForBiddingOrPassing() | 수정 | 점수가 있는 문양은 트 두 장이다. 다리 네 장의 닷다리 개시와 상대 곱노 뒤 패스는 현 동작으로 보존하고 명칭을 교정했다. |
