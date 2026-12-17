package mighty.ai.evaluation;

import java.util.List;

/** 같은 가상 배분의 정산 차이로 기본 운영을 바꿀 근거가 충분한지 비교합니다. */
public final class PairedSettlementComparison {

  // 작은 표본의 우연한 우위를 그대로 채택하지 않는 정책이며 성공 보장은 아닙니다.
  private static final double REQUIRED_STANDARD_ERRORS = 2.0;

  private PairedSettlementComparison() {}

  /** 정상 위험 비교에 필요한 세 배분을 못 채웠으면 일관된 개선이 있어야 전환한다. */
  public static boolean enoughForSwitch(List<Integer> baseline, List<Integer> alternative) {
    return baseline.size() == alternative.size()
        && (baseline.size() >= 3 || hasClearGain(baseline, alternative));
  }

  public static boolean hasClearGain(List<? extends Number> baseline, List<? extends Number> alternative) {
    return lowerGainBound(baseline, alternative) > 0;
  }

  /** 기존 두 표준오차 기준으로 구한 후보 개선분의 보수적인 하한입니다. */
  public static double lowerGainBound(List<? extends Number> baseline, List<? extends Number> alternative) {
    int count = baseline.size();
    if (count < 2 || alternative.size() != count) {
      return Double.NEGATIVE_INFINITY;
    }
    double sum = 0;
    double squares = 0;
    for (int i = 0; i < count; i++) {
      double difference = alternative.get(i).doubleValue() - baseline.get(i).doubleValue();
      sum += difference;
      squares += difference * difference;
    }
    double mean = sum / count;
    double error = Math.sqrt(Math.max(0, squares - sum * mean) / (count * (count - 1.0)));
    return mean - REQUIRED_STANDARD_ERRORS * error;
  }
}
