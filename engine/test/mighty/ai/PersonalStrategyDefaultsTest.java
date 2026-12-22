package mighty.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import mighty.ai.evaluation.EvaluationOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class PersonalStrategyDefaultsTest {
  @Test void adoptedPoliciesDefaultOnAndExplicitOffSeparatesCacheKeys() {
    for (String key : List.of(PersonalStrategyDefaults.D15_R, PersonalStrategyDefaults.D08_R2,
        PersonalStrategyDefaults.D16, PersonalStrategyDefaults.D17, PersonalStrategyDefaults.D18, PersonalStrategyDefaults.D19)) {
      String previous = System.getProperty(key);
      try {
        System.clearProperty(key);
        assertTrue(PersonalStrategyDefaults.enabled(key), key);
        assertEquals(true, PersonalStrategyDefaults.report().get(key), key);
        Map<String, String> defaults = EvaluationOptions.snapshot();
        System.setProperty(key, "false");
        assertFalse(PersonalStrategyDefaults.enabled(key), key);
        assertEquals(false, PersonalStrategyDefaults.report().get(key), key);
        assertNotEquals(defaults, EvaluationOptions.snapshot(), key);
      } finally {
        if (previous == null) System.clearProperty(key);
        else System.setProperty(key, previous);
      }
    }
  }

  @Test void legacyYieldDoesNotRunAlongsideRefinedAndB08RIsNotEnabledByAdoption() {
    var report = PersonalStrategyDefaults.report();
    assertEquals(false, report.get("mighty.experimental.declarerFriendWinnerYield"));
    assertEquals(false, report.get("mighty.experimental.noTrumpRebidRevised"));
  }
}
