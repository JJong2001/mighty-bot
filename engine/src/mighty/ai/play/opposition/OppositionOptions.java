package mighty.ai.play.opposition;

import java.util.function.Function;

/** Personal-branch opposition defaults; JVM properties still allow a baseline replay. */
public record OppositionOptions(boolean forecast, boolean attackRefresh, boolean guardHandoff) {
  public static final String GUARD_HANDOFF = "mighty.experimental.oppositionGuardHandoff";

  public static OppositionOptions system() {
    return from(System::getProperty);
  }

  static OppositionOptions from(Function<String, String> properties) {
    boolean forecast = enabled(properties, OppositionFutureForecast.EXPERIMENT);
    return new OppositionOptions(
        forecast,
        forecast && enabled(properties, OppositionFutureForecast.ATTACK_REFRESH),
        enabled(properties, GUARD_HANDOFF));
  }

  private static boolean enabled(Function<String, String> properties, String key) {
    String configured = properties.apply(key);
    return configured == null || Boolean.parseBoolean(configured);
  }
}
