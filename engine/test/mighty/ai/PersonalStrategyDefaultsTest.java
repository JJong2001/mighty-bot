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
    for (String key : List.of("mighty.experimental.returnedSuitRecovery", "mighty.experimental.preserveDenominationProof",
        "mighty.experimental.noTrumpNamedAceAlternatives", "mighty.experimental.controlledMainEarlyLoss",
        "mighty.experimental.friendOrderedFullReturn", "mighty.experimental.declarerOrderedFullReturn",
        "mighty.experimental.noTrumpOpeningHonorSignal", "mighty.experimental.noTrumpJokerReturnSignal",
        PersonalStrategyDefaults.D13_R, PersonalStrategyDefaults.S06_R, PersonalStrategyDefaults.STAGED_RECOVERY, PersonalStrategyDefaults.D15_R, PersonalStrategyDefaults.D08_R2,
        PersonalStrategyDefaults.D16, PersonalStrategyDefaults.D17, PersonalStrategyDefaults.D18, PersonalStrategyDefaults.D18_R, PersonalStrategyDefaults.D20_R, PersonalStrategyDefaults.F11, PersonalStrategyDefaults.D19,
        PersonalStrategyDefaults.SIDE_ACE_RECOVERY, PersonalStrategyDefaults.COVERED_SINGLETON,
        PersonalStrategyDefaults.LOW_SIDE_RETURN, PersonalStrategyDefaults.SHED_ON_RETURN)) {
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

  @Test void newResearchAndLegacyD20StayOffAndCanBeOverridden() {
    var keys = List.of(PersonalStrategyDefaults.D20, "mighty.experimental.noTrumpOrdinaryRaiseProof", "mighty.experimental.weakNoTrumpRecoveryAlternatives");
    var prior = new java.util.HashMap<String, String>();
    for (var key : keys) { prior.put(key, System.getProperty(key)); System.clearProperty(key); }
    try {
      var baseline = EvaluationOptions.snapshot();
      for (var key : keys) {
        assertFalse(PersonalStrategyDefaults.enabled(key));
        assertEquals(false, PersonalStrategyDefaults.report().get(key));
        System.setProperty(key, "true");
        assertTrue(PersonalStrategyDefaults.enabled(key));
        assertEquals(true, PersonalStrategyDefaults.report().get(key));
        for (var other : keys) if (!key.equals(other)) assertFalse(PersonalStrategyDefaults.enabled(other));
        assertNotEquals(baseline, EvaluationOptions.snapshot());
        System.clearProperty(key);
      }
      assertTrue(PersonalStrategyDefaults.enabled(PersonalStrategyDefaults.D18));
    } finally {
      for (var key : keys) { if (prior.get(key)==null) System.clearProperty(key); else System.setProperty(key, prior.get(key)); }
    }
  }
  @Test void legacyYieldDoesNotRunAlongsideRefinedAndB08RIsNotEnabledByAdoption() {
    var report = PersonalStrategyDefaults.report();
    assertEquals(false, report.get("mighty.experimental.declarerFriendWinnerYield"));
    assertEquals(false, report.get("mighty.experimental.noTrumpRebidRevised"));
  }
}
