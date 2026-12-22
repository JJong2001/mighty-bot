# 대응 비교 최대 악화 사례
Seat 0 = 주공. Seat 1~4 = 나머지 좌석. 카드 JK = 조커, JK(DIAMOND) = 다이아 지정 선출. 화살표 이후는 승자. 숨은 배패 전체는 사후 분석에만 표시한다.

## d20 / live-rep / D / seed 23220001 / 32 -> -4 chips

배패: {Seat[index=0]=[DA, DK, DQ, D9, D7, D5, D2, CK, C3, JK], Seat[index=1]=[D4, C8, SK, HJ, HQ, S3, H8, H6, SQ, D10], Seat[index=2]=[HA, H10, HK, H3, DJ, C6, H5, D8, C10, H9], Seat[index=3]=[CJ, C9, D3, S9, SJ, CQ, C7, S5, SA, H7], Seat[index=4]=[S2, S10, C4, D6, C5, S7, H4, CA, S8, S4]}
버림: [S6, C2, H2]

| 기존 | 변경 |
|---|---|
| 1. 0:DA 1:D4 2:D8 3:D3 4:D6 -> 0 | 1. 0:DA 1:D4 2:D8 3:D3 4:D6 -> 0 |
| 2. 0:DK 1:D10 2:DJ 3:CJ 4:S2 -> 0 | 2. 0:DK 1:D10 2:DJ 3:CJ 4:S2 -> 0 |
| 3. 0:CK 1:C8 2:C10 3:C7 4:CA -> 4 | 3. 0:DQ 1:H6 2:H3 3:H7 4:H4 -> 0 |
| 4. 4:H4 0:C3 1:HQ 2:H10 3:SA -> 3 | 4. 0:D9 1:C8 2:H5 3:SJ 4:S4 -> 0 |
| 5. 3:CQ 4:C4 0:D2 1:S3 2:C6 -> 3 | 5. 0:D7 1:S3 2:H9 3:S5 4:C4 -> 0 |
| 6. 3:C9 4:C5 0:D5 1:H8 2:H3 -> 3 | 6. 0:D5 1:H8 2:C6 3:S9 4:C5 -> 0 |
| 7. 3:S5 4:S7 0:JK 1:SQ 2:H5 -> 0 | 7. 0:D2 1:HJ 2:C10 3:CQ 4:S8 -> 0 |
| 8. 0:DQ 1:H6 2:H9 3:SJ 4:S8 -> 0 | 8. 0:JK(DIAMOND) 1:HQ 2:H10 3:C7 4:S7 -> 0 |
| 9. 0:D9 1:HJ 2:HK 3:H7 4:S4 -> 0 | 9. 0:CK 1:SQ 2:HK 3:C9 4:CA -> 4 |
| 10. 0:D7 1:SK 2:HA 3:S9 4:S10 -> 0 | 10. 4:S10 0:C3 1:SK 2:HA 3:SA -> 3 |

## f11 : 실전 자율 표본에서 악화 없음

## d20f11 / live-fresh / E4 / seed 23260010 / 44 -> 32 chips

배패: {Seat[index=0]=[HA, HK, HQ, H9, H7, H4, H3, D10, D5, JK], Seat[index=1]=[H8, SA, D3, D6, C7, CQ, SJ, H6, D9, S10], Seat[index=2]=[H5, CJ, S6, C6, C4, DA, S7, C2, SQ, D7], Seat[index=3]=[C5, HJ, SK, H2, DK, DQ, S8, C9, CK, D8], Seat[index=4]=[C8, CA, S9, H10, C3, D4, DJ, S3, S4, C10]}
버림: [S5, S2, D2]

| 기존 | 변경 |
|---|---|
| 1. 0:HA 1:H8 2:H5 3:H2 4:H10 -> 0 | 1. 0:HA 1:H8 2:H5 3:H2 4:H10 -> 0 |
| 2. 0:HK 1:H6 2:S7 3:HJ 4:C8 -> 0 | 2. 0:HK 1:H6 2:S7 3:HJ 4:C8 -> 0 |
| 3. 0:D10 1:SA 2:D7 3:D8 4:D4 -> 1 | 3. 0:HQ 1:D3 2:D7 3:C9 4:C3 -> 0 |
| 4. 1:D9 2:DA 3:DQ 4:DJ 0:JK -> 0 | 4. 0:H9 1:S10 2:C4 3:S8 4:S3 -> 0 |
| 5. 0:HQ 1:S10 2:C4 3:S8 4:S3 -> 0 | 5. 0:H7 1:SJ 2:C2 3:D8 4:S4 -> 0 |
| 6. 0:H9 1:SJ 2:C2 3:C9 4:S4 -> 0 | 6. 0:H4 1:CQ 2:C6 3:C5 4:S9 -> 0 |
| 7. 0:H7 1:CQ 2:C6 3:C5 4:S9 -> 0 | 7. 0:H3 1:C7 2:CJ 3:SK 4:D4 -> 0 |
| 8. 0:H4 1:C7 2:CJ 3:CK 4:C3 -> 0 | 8. 0:JK(HEART) 1:D6 2:S6 3:CK 4:DJ -> 0 |
| 9. 0:H3 1:D3 2:S6 3:DK 4:C10 -> 0 | 9. 0:D10 1:SA 2:DA 3:DQ 4:C10 -> 1 |
| 10. 0:D5 1:D6 2:SQ 3:SK 4:CA -> 1 | 10. 1:D9 2:SQ 3:DK 4:CA 0:D5 -> 3 |

## d20f11-vs-d20 : 실전 자율 표본에서 악화 없음

## all / live-fresh / E4 / seed 23260010 / 44 -> 32 chips

배패: {Seat[index=0]=[HA, HK, HQ, H9, H7, H4, H3, D10, D5, JK], Seat[index=1]=[H8, SA, D3, D6, C7, CQ, SJ, H6, D9, S10], Seat[index=2]=[H5, CJ, S6, C6, C4, DA, S7, C2, SQ, D7], Seat[index=3]=[C5, HJ, SK, H2, DK, DQ, S8, C9, CK, D8], Seat[index=4]=[C8, CA, S9, H10, C3, D4, DJ, S3, S4, C10]}
버림: [S5, S2, D2]

| 기존 | 변경 |
|---|---|
| 1. 0:HA 1:H8 2:H5 3:H2 4:H10 -> 0 | 1. 0:HA 1:H8 2:H5 3:H2 4:H10 -> 0 |
| 2. 0:HK 1:H6 2:S7 3:HJ 4:C8 -> 0 | 2. 0:HK 1:H6 2:S7 3:HJ 4:C8 -> 0 |
| 3. 0:D10 1:SA 2:D7 3:D8 4:D4 -> 1 | 3. 0:HQ 1:D3 2:D7 3:C9 4:C3 -> 0 |
| 4. 1:D9 2:DA 3:DQ 4:DJ 0:JK -> 0 | 4. 0:H9 1:S10 2:C4 3:S8 4:S3 -> 0 |
| 5. 0:HQ 1:S10 2:C4 3:S8 4:S3 -> 0 | 5. 0:H7 1:SJ 2:C2 3:D8 4:S4 -> 0 |
| 6. 0:H9 1:SJ 2:C2 3:C9 4:S4 -> 0 | 6. 0:H4 1:CQ 2:C6 3:C5 4:S9 -> 0 |
| 7. 0:H7 1:CQ 2:C6 3:C5 4:S9 -> 0 | 7. 0:H3 1:C7 2:CJ 3:SK 4:D4 -> 0 |
| 8. 0:H4 1:C7 2:CJ 3:CK 4:C3 -> 0 | 8. 0:JK(HEART) 1:D6 2:S6 3:CK 4:DJ -> 0 |
| 9. 0:H3 1:D3 2:S6 3:DK 4:C10 -> 0 | 9. 0:D10 1:SA 2:DA 3:DQ 4:C10 -> 1 |
| 10. 0:D5 1:D6 2:SQ 3:SK 4:CA -> 1 | 10. 1:D9 2:SQ 3:DK 4:CA 0:D5 -> 3 |

## D18-R 조건부 prefix / seed 231950028 / 16 -> 14 chips

배패: {Seat[index=0]=[SA, JK, HA, CA, CK, CQ, CJ, C10, C9, D2], Seat[index=1]=[S8, DJ, HJ, SJ, H3, C2, D7, S10, H5, S7], Seat[index=2]=[C3, H9, C7, D9, D5, C4, S6, H2, S2, H7], Seat[index=3]=[HQ, SQ, DA, D8, HK, S4, C6, S9, DQ, H4], Seat[index=4]=[C8, C5, H6, H10, H8, DK, D6, SK, D10, S5]}
버림: [S3, D3, D4]

| 기존 | 변경 |
|---|---|
| 1. 0:HA 1:HJ 2:H2 3:H4 4:H8 -> 0 | 1. 0:HA 1:HJ 2:H2 3:H4 4:H8 -> 0 |
| 2. 0:SA 1:S10 2:S2 3:S9 4:S5 -> 0 | 2. 0:SA 1:S10 2:S2 3:S9 4:S5 -> 0 |
| 3. 0:JK(CLUB) 1:C2 2:C3 3:C6 4:C5 -> 0 | 3. 0:JK(CLUB) 1:C2 2:C3 3:C6 4:C5 -> 0 |
| 4. 0:CA 1:DJ 2:C4 3:D8 4:C8 -> 0 | 4. 0:CA 1:DJ 2:C4 3:D8 4:C8 -> 0 |
| 5. 0:CK 1:SJ 2:C7 3:DQ 4:H6 -> 0 | 5. 0:D2 1:D7 2:D9 3:DQ 4:D10 -> 3 |
| 6. 0:D2 1:D7 2:D9 3:DA 4:D6 -> 3 | 6. 3:HK 4:H10 0:C10 1:H3 2:H7 -> 0 |
| 7. 3:HK 4:H10 0:C10 1:H3 2:H7 -> 0 | 7. 0:CK 1:SJ 2:C7 3:S4 4:H6 -> 0 |
| 8. 0:CQ 1:H5 2:D5 3:S4 4:SK -> 0 | 8. 0:CQ 1:H5 2:D5 3:SQ 4:SK -> 0 |
| 9. 0:CJ 1:S7 2:S6 3:HQ 4:D10 -> 0 | 9. 0:CJ 1:S7 2:S6 3:HQ 4:D6 -> 0 |
| 10. 0:C9 1:S8 2:H9 3:SQ 4:DK -> 0 | 10. 0:C9 1:S8 2:H9 3:DA 4:DK -> 0 |
