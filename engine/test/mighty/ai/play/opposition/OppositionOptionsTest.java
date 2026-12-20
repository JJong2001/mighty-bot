package mighty.ai.play.opposition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;

class OppositionOptionsTest {
  @Test
  void personalBranchEnablesAllThreeWithoutJvmArguments() {
    assertEquals(new OppositionOptions(true, true, true), OppositionOptions.from(key -> null));
  }

  @Test
  void explicitFalseRestoresTheOldPolicyAndRefreshDependsOnForecast() {
    assertEquals(new OppositionOptions(false, false, false), OppositionOptions.from(Map.of(
        OppositionFutureForecast.EXPERIMENT, "false",
        OppositionFutureForecast.ATTACK_REFRESH, "true",
        OppositionOptions.GUARD_HANDOFF, "false")::get));
    assertEquals(new OppositionOptions(true, false, true), OppositionOptions.from(Map.of(
        OppositionFutureForecast.ATTACK_REFRESH, "false")::get));
  }
}
