# mighty.ai.preparation.BaselinePreparationTest

a637fcd.csv 기준. 후보 검사는 최종 선택과 구분한다.

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| discardsOnlyOwnedCardsAndPreservesSpecials() | 수정 | 모든 기루별 마이티와 조커 보존 외에 같은 카드 세 번도 통과하던 허점을 막는다. 합성 패로 기루별 버림의 기본 계약만 검증한다. |
| selectsFriendFromOwnInformation() | 유지 | 마쪼 보유 수 0·1·2에 따른 마이티프·조커프·초구프는 단순 비교 정책의 자기 정보 사용 확인용이다. 실전 최선 지정은 다룰 수 없다. |
