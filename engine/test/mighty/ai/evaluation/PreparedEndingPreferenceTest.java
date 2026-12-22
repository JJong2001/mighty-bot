package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PreparedEndingPreferenceTest {
  @Test
  void endingByTheDeclarersOwnBankruptcyIsNotAnAdvantage() {
    var bankrupt =
        Collections.nCopies(
            32, new PreparedRoundEvaluator.Outcome(-40, false, -40, Optional.of(true)));
    assertFalse(
        PreparedRoundEvaluator.prefersEnding(
            bankrupt, Collections.nCopies(32,
                new PreparedRoundEvaluator.Outcome(-40, false, -40, Optional.of(false)))));
  }

  private PreparedRoundEvaluator.Outcome outcome(int payment, boolean end) {
    return new PreparedRoundEvaluator.Outcome(payment, true, payment, Optional.of(end));
  }

  @Test
  void lockInSeventyInsteadOfContinuingWithNinetyOnlyWhenInProfit() {
    var end = Collections.nCopies(8, outcome(10, true));
    var playOn = Collections.nCopies(8, outcome(30, false));
    assertTrue(PreparedRoundEvaluator.securesProfit(60, end, playOn));
    assertFalse(PreparedRoundEvaluator.securesProfit(30, end, playOn));
    assertFalse(PreparedRoundEvaluator.securesProfit(10, end, playOn));
    assertFalse(PreparedRoundEvaluator.securesProfit(60, end, end));
  }

  @Test
  void establishedEndingCanBeatMoreMoneyWithoutTakingMoreDownside() {
    var end = Collections.nCopies(32, outcome(50, true));
    var money = Collections.nCopies(32, outcome(70, false));
    assertTrue(PreparedRoundEvaluator.prefersEnding(end, money));
  }

  @Test
  void rareEndingDoesNotJustifySacrificingIncome() {
    var gamble = new ArrayList<>(Collections.nCopies(32, outcome(50, false)));
    gamble.set(0, outcome(50, true));
    assertFalse(
        PreparedRoundEvaluator.prefersEnding(gamble, Collections.nCopies(32, outcome(70, false))));
  }

  @Test
  void largerPossibleLossBlocksTheEndingPreference() {
    var gamble = new ArrayList<>(Collections.nCopies(32, outcome(50, true)));
    gamble.set(0, new PreparedRoundEvaluator.Outcome(-100, false, -100, Optional.of(false)));
    assertFalse(
        PreparedRoundEvaluator.prefersEnding(gamble, Collections.nCopies(32, outcome(70, false))));
  }

  @Test
  void unknownPublicBalancesDoNotProvideEndingEvidence() {
    assertFalse(
        PreparedRoundEvaluator.prefersEnding(
            Collections.nCopies(32, new PreparedRoundEvaluator.Outcome(50, true)),
            Collections.nCopies(32, outcome(70, false))));
  }
}
