# D20-R 실전 최대 악화 및 원인 재현 전체 기보
좌석 0 주공, 나머지는 사후 분석용 공개 전체 배분. JK는 조커, JK(문양)는 지정 선출. 화살표는 승자.

## live-fresh E5 seed 23270015: 44→32칩
배패: {Seat[index=0]=[CA, CK, CQ, CJ, C8, C6, C4, HK, H3, JK], Seat[index=1]=[SA, H5, S8, H2, HJ, C5, C3, S5, SQ, S2], Seat[index=2]=[D7, S10, S9, S3, H6, SK, D4, H10, SJ, H7], Seat[index=3]=[HQ, D6, D5, C7, DQ, HA, H9, C10, S4, D10], Seat[index=4]=[D3, C9, D8, D9, DA, H8, DJ, S7, C2, DK]}
버림: [H4, D2, S6]

| 기존 B | 변경 C |
|---|---|
| 1. 0:CA 1:C5 2:D4 3:C7 4:C2 -> 0 | 1. 0:CA 1:C5 2:D4 3:C7 4:C2 -> 0 |
| 2. 0:CK 1:C3 2:D7 3:C10 4:C9 -> 0 | 2. 0:CK 1:C3 2:D7 3:C10 4:C9 -> 0 |
| 3. 0:CQ 1:H2 2:H6 3:S4 4:S7 -> 0 | 3. 0:HK 1:SA 2:H6 3:H9 4:H8 -> 1 |
| 4. 0:CJ 1:S5 2:S3 3:D5 4:H8 -> 0 | 4. 1:HJ 2:H7 3:HA 4:S7 0:JK -> 0 |
| 5. 0:C8 1:HJ 2:H7 3:H9 4:D3 -> 0 | 5. 0:CQ 1:SQ 2:S3 3:S4 4:D3 -> 0 |
| 6. 0:C6 1:S8 2:S9 3:HQ 4:D8 -> 0 | 6. 0:CJ 1:H2 2:S9 3:D5 4:D8 -> 0 |
| 7. 0:C4 1:H5 2:H10 3:HA 4:D9 -> 0 | 7. 0:C8 1:H5 2:H10 3:D6 4:D9 -> 0 |
| 8. 0:JK(CLUB) 1:SQ 2:S10 3:D6 4:DJ -> 0 | 8. 0:C6 1:S2 2:S10 3:D10 4:DJ -> 0 |
| 9. 0:HK 1:S2 2:SJ 3:D10 4:DK -> 0 | 9. 0:C4 1:S5 2:SJ 3:DQ 4:DK -> 0 |
| 10. 0:H3 1:SA 2:SK 3:DQ 4:DA -> 1 | 10. 0:H3 1:S8 2:SK 3:HQ 4:DA -> 3 |

## live-new N1 seed 23310000: 44→32칩
배패: {Seat[index=0]=[CA, CK, CQ, C10, C9, C8, C6, HQ, H7, JK], Seat[index=1]=[DJ, D6, H5, S10, S7, D5, S2, SK, C7, C2], Seat[index=2]=[HA, HK, D9, S8, D7, H10, SA, D10, DA, S3], Seat[index=3]=[D4, DQ, CJ, D3, H6, C3, D2, H8, H4, S9], Seat[index=4]=[S6, HJ, SJ, SQ, C4, D8, C5, H2, S4, DK]}
버림: [S5, H9, H3]

| 기존 B | 변경 C |
|---|---|
| 1. 0:CA 1:C2 2:H10 3:C3 4:C4 -> 0 | 1. 0:CA 1:C2 2:H10 3:C3 4:C4 -> 0 |
| 2. 0:CK 1:C7 2:D10 3:CJ 4:C5 -> 0 | 2. 0:CK 1:C7 2:D10 3:CJ 4:C5 -> 0 |
| 3. 0:CQ 1:H5 2:S3 3:S9 4:S6 -> 0 | 3. 0:HQ 1:H5 2:HA 3:H4 4:H2 -> 2 |
| 4. 0:C10 1:D5 2:D7 3:H4 4:H2 -> 0 | 4. 2:DA 3:D2 4:D8 0:H7 1:DJ -> 2 |
| 5. 0:C9 1:S2 2:D9 3:H6 4:S4 -> 0 | 5. 2:HK 3:H6 4:HJ 0:C6 1:S10 -> 2 |
| 6. 0:C8 1:D6 2:S8 3:H8 4:HJ -> 0 | 6. 2:D9 3:DQ 4:DK 0:JK 1:D5 -> 0 |
| 7. 0:C6 1:S7 2:HK 3:D2 4:SJ -> 0 | 7. 0:C10 1:S2 2:SA 3:H8 4:S6 -> 2 |
| 8. 0:JK(CLUB) 1:DJ 2:HA 3:D3 4:SQ -> 0 | 8. 2:D7 3:D3 4:S4 0:CQ 1:D6 -> 2 |
| 9. 0:HQ 1:S10 2:DA 3:D4 4:D8 -> 0 | 9. 2:S3 3:S9 4:SQ 0:C8 1:SK -> 1 |
| 10. 0:H7 1:SK 2:SA 3:DQ 4:DK -> 2 | 10. 1:S7 2:S8 3:D4 4:SJ 0:C9 -> 4 |

## live-rep D seed 23220031: 44→32칩
배패: {Seat[index=0]=[DA, DK, DQ, D9, D7, D5, D2, CK, C3, JK], Seat[index=1]=[DJ, H8, HA, C6, D10, C10, SJ, SK, CJ, C2], Seat[index=2]=[S6, D6, S7, H10, C9, H3, D3, SA, C7, H6], Seat[index=3]=[S10, HQ, C8, SQ, D4, S3, S9, H9, S2, D8], Seat[index=4]=[CQ, HJ, H5, H7, HK, S4, CA, S5, H4, C4]}
버림: [C5, S8, H2]

| 기존 B | 변경 C |
|---|---|
| 1. 0:DA 1:D10 2:D6 3:D4 4:S4 -> 0 | 1. 0:DA 1:D10 2:D6 3:D4 4:S4 -> 0 |
| 2. 0:DK 1:DJ 2:D3 3:D8 4:H4 -> 0 | 2. 0:DK 1:DJ 2:D3 3:D8 4:H4 -> 0 |
| 3. 0:DQ 1:H8 2:H10 3:C8 4:S5 -> 0 | 3. 0:CK 1:C10 2:SA 3:C8 4:C4 -> 2 |
| 4. 0:D9 1:SJ 2:H3 3:S3 4:C4 -> 0 | 4. 2:C9 3:S3 4:CA 0:JK 1:C2 -> 0 |
| 5. 0:D7 1:C6 2:S6 3:S9 4:H5 -> 0 | 5. 0:DQ 1:H8 2:H10 3:S9 4:S5 -> 0 |
| 6. 0:D5 1:C2 2:C7 3:H9 4:H7 -> 0 | 6. 0:D9 1:SJ 2:H3 3:H9 4:H7 -> 0 |
| 7. 0:D2 1:C10 2:H6 3:S2 4:CQ -> 0 | 7. 0:D7 1:SK 2:S6 3:S2 4:H5 -> 0 |
| 8. 0:JK(DIAMOND) 1:CJ 2:S7 3:HQ 4:HJ -> 0 | 8. 0:D5 1:HA 2:H6 3:HQ 4:HJ -> 0 |
| 9. 0:CK 1:SK 2:SA 3:S10 4:CA -> 2 | 9. 0:D2 1:C6 2:S7 3:S10 4:CQ -> 0 |
| 10. 2:C9 3:SQ 4:HK 0:C3 1:HA -> 2 | 10. 0:C3 1:CJ 2:C7 3:SQ 4:HK -> 1 |

## 원인 재현 seed 23260010 : 32→44칩
배패: {Seat[index=0]=[HA, HK, HQ, H9, H7, H4, H3, D10, D5, JK], Seat[index=1]=[H8, SA, D3, D6, C7, CQ, SJ, H6, D9, S10], Seat[index=2]=[H5, CJ, S6, C6, C4, DA, S7, C2, SQ, D7], Seat[index=3]=[C5, HJ, SK, H2, DK, DQ, S8, C9, CK, D8], Seat[index=4]=[C8, CA, S9, H10, C3, D4, DJ, S3, S4, C10]}
버림: [S5, S2, D2]

| 기존 B | 변경 C |
|---|---|
| 1. 0:HA 1:H8 2:H5 3:H2 4:H10 -> 0 | 1. 0:HA 1:H8 2:H5 3:H2 4:H10 -> 0 |
| 2. 0:HK 1:H6 2:S7 3:HJ 4:C8 -> 0 | 2. 0:HK 1:H6 2:S7 3:HJ 4:C8 -> 0 |
| 3. 0:HQ 1:D3 2:D7 3:C9 4:C3 -> 0 | 3. 0:D10 1:SA 2:D7 3:D8 4:D4 -> 1 |
| 4. 0:H9 1:S10 2:C4 3:S8 4:S3 -> 0 | 4. 1:D9 2:DA 3:DQ 4:DJ 0:JK -> 0 |
| 5. 0:H7 1:SJ 2:C2 3:D8 4:S4 -> 0 | 5. 0:HQ 1:S10 2:C4 3:S8 4:S3 -> 0 |
| 6. 0:H4 1:CQ 2:C6 3:C5 4:S9 -> 0 | 6. 0:H9 1:SJ 2:C2 3:C9 4:S4 -> 0 |
| 7. 0:H3 1:C7 2:CJ 3:SK 4:D4 -> 0 | 7. 0:H7 1:CQ 2:C6 3:C5 4:S9 -> 0 |
| 8. 0:JK(HEART) 1:D6 2:S6 3:CK 4:DJ -> 0 | 8. 0:H4 1:C7 2:CJ 3:CK 4:C3 -> 0 |
| 9. 0:D10 1:SA 2:DA 3:DQ 4:C10 -> 1 | 9. 0:H3 1:D3 2:S6 3:DK 4:C10 -> 0 |
| 10. 1:D9 2:SQ 3:DK 4:CA 0:D5 -> 3 | 10. 0:D5 1:D6 2:SQ 3:SK 4:CA -> 1 |

## 원인 재현 seed 23270006 : 44→32칩
배패: {Seat[index=0]=[CA, CK, CQ, CJ, C8, C6, C4, HK, H3, JK], Seat[index=1]=[DJ, S6, C2, DQ, S3, D9, SA, DK, C10, C7], Seat[index=2]=[H8, D7, D10, D3, S7, S2, C3, DA, HJ, D5], Seat[index=3]=[H10, D2, H7, H2, C5, S5, S10, C9, SJ, S9], Seat[index=4]=[D4, S4, H5, HQ, H9, SK, SQ, S8, H4, HA]}
버림: [D8, H6, D6]

| 기존 B | 변경 C |
|---|---|
| 1. 0:CA 1:C10 2:C3 3:C5 4:D4 -> 0 | 1. 0:CA 1:C10 2:C3 3:C5 4:D4 -> 0 |
| 2. 0:CK 1:C7 2:S2 3:C9 4:S4 -> 0 | 2. 0:CK 1:C7 2:S2 3:C9 4:S4 -> 0 |
| 3. 0:CQ 1:C2 2:S7 3:D2 4:H4 -> 0 | 3. 0:CQ 1:C2 2:S7 3:D2 4:H4 -> 0 |
| 4. 0:CJ 1:S3 2:D3 3:H2 4:H5 -> 0 | 4. 0:HK 1:SA 2:H8 3:H2 4:H5 -> 1 |
| 5. 0:C8 1:DJ 2:D5 3:S9 4:H9 -> 0 | 5. 1:DK 2:DA 3:H10 4:S8 0:JK -> 0 |
| 6. 0:C6 1:DQ 2:D7 3:H7 4:S8 -> 0 | 6. 0:CJ 1:S3 2:HJ 3:H7 4:H9 -> 0 |
| 7. 0:C4 1:S6 2:H8 3:H10 4:HQ -> 0 | 7. 0:C8 1:S6 2:D3 3:S9 4:SQ -> 0 |
| 8. 0:JK(CLUB) 1:DK 2:HJ 3:S5 4:HA -> 0 | 8. 0:C6 1:DJ 2:D5 3:S5 4:HQ -> 0 |
| 9. 0:HK 1:D9 2:D10 3:S10 4:SQ -> 0 | 9. 0:C4 1:DQ 2:D7 3:S10 4:SK -> 0 |
| 10. 0:H3 1:SA 2:DA 3:SJ 4:SK -> 1 | 10. 0:H3 1:D9 2:D10 3:SJ 4:HA -> 4 |
