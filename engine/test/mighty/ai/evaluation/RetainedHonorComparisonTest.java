package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class RetainedHonorComparisonTest {
  @Test void rejectMissingPairsOutlierAndNetLoss() {
    var base = List.of(24,24,24,24,24,24,24,24);
    assertFalse(PreparedRoundEvaluator.acceptsHonor(base,base.subList(0,7)));
    assertFalse(PreparedRoundEvaluator.acceptsHonor(base,List.of(80,24,24,24,24,24,24,24)));
    assertFalse(PreparedRoundEvaluator.acceptsHonor(base,List.of(28,28,28,-8,24,24,24,24)));
    assertFalse(PreparedRoundEvaluator.acceptsHonor(base,List.of(40,40,20,20,24,24,24,24)));
    assertTrue(PreparedRoundEvaluator.acceptsHonor(base,List.of(32,32,32,20,24,24,24,24)));
  }
}
