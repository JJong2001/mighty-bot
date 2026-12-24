package mighty.ai.planning.distribution;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SoloSampleTest {
  @Test
  void countsOnlyEvaluatedDealsAndRejectsEmptyEvidence() {
    assertEquals(0, ceiling(0, 0, 0));
    assertEquals(19, ceiling(100, 80, 80));
    assertEquals(18, ceiling(100, 80, 79));
    assertEquals(0, ceiling(100, 79, 79));
  }

  private static int ceiling(int samples, int eighteen, int nineteen) {
    return NoTrumpDistributionEvaluator.soloCeiling(
        new NoTrumpDistribution(samples, samples, samples, 0, 0, eighteen, nineteen, samples));
  }
}
