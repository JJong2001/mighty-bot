package mighty.testing;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.function.Consumer;
import org.opentest4j.AssertionFailedError;

/** Counterfactual checks at the policy output boundary; no production injection or engine edit. */
public final class PolicyOracleProbe {
  private PolicyOracleProbe() {}

  public static <T> void verify(String fault, T realOutput, T badOutput, Consumer<T> oracle) {
    oracle.accept(realOutput);
    assertThrows(AssertionFailedError.class, () -> oracle.accept(badOutput),
        () -> "The same strategy assertion must reject: " + fault);
  }
}
