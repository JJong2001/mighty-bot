# D15 안전한 기존 비덮기 수 보존 대조

프로덕션 변경 없음. 확보된 프렌드 승구에 D15가 양보를 골랐다면, 옵션을 잠시 끈 기존 수를 조회하고 일반 합법 비덮기라면 기존 수를 유지한다. 마이티·조커 소모는 보존하지 않는다.

| 초구만 고정한 기존 L6 32개 | 실전 실칩/공약성공수 | 경량 실칩/공약성공수 |
|---|---|---|
| 기존 | 0.000 / 10 | −0.125 / 10 |
| D08-R | −1.000 / 8 | −1.000 / 8 |
| 좁은 D15 | +10.875 / 18 | +8.125 / 16 |
| D08-R + 좁은 D15 | +9.875 / 16 | +7.250 / 14 |

좁은 D15 증분은 실전 +10.875 [4.039,17.711], 경량 +8.250 [1.119,15.381]칩(95% 대응 t 구간)이다. D08-R과 결합 시 D08-R 단독 대비 증분도 같다. 경량 +8.125는 해당 옵션 절대 실칩이며 +8.25가 기존 −0.125 대비 차이다. 최초 손패 한 개를 재배분한 조건부 실험이다.

L2 좁은 대조는 실전·경량 모두 기존과 같았다. 재입찰 −8칩(14점), 패스 +8칩. 넓은 D15가 실전에서 만든 L2 +32는 기존도 양보하던 카드의 순서 변경 효과로 분리한다.

## 재현
d15-ablation-data 패치는 D15ReturnReplay.java / D15LnReplay.java를 각각 D15ReturnAblation.java / D15LnAblation.java로 변환한 연구용 소스 차이다. 원본은 보존하고 복사본에서 차이를 적용한 뒤 Java 17과 엔진 클래스 경로로 빌드한다.
- mighty.ai.play.D15ReturnAblation archived combo 32 1 both
- mighty.ai.bidding.D15LnAblation docs/testing/fifteen-fight/ln-internal-fixtures.tsv L2 A,C trial
- 위 명령의 마지막 인자를 live로 교체해 실전 비교
- 세 명령 모두 -Dmighty.study.d15preserveBaseline=true
