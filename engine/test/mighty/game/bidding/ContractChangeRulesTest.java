package mighty.game.bidding;

import static org.junit.jupiter.api.Assertions.*;

import mighty.game.GamePhase;
import mighty.model.Trump;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ContractChangeRulesTest {

  @Test
  void sameTrumpRaisesDependOnStageAndMinimumIncrease() {
    for (var trump : Trump.values()) {
      for (int from = Bid.MIN_POINTS; from < Bid.MAX_POINTS; from++) {
        var current = new Bid(from, trump);
        for (int to = from + 1; to <= Bid.MAX_POINTS; to++) {
          var next = new Bid(to, trump);
          boolean allowed = trump == Trump.NO_TRUMP || to - from >= 2;
          assertEquals(allowed,
              ContractChangeRules.canChange(current, current, next, GamePhase.DISCARD));
          assertEquals(allowed,
              ContractChangeRules.canChange(current, current, next, GamePhase.FRIEND));
          assertEquals(to == Bid.MAX_POINTS,
              ContractChangeRules.canChange(current, current, next, GamePhase.BEFORE_KITTY));
          assertFalse(ContractChangeRules.canChange(current, current, next, GamePhase.PLAY));
        }
      }
    }
  }

  @Test
  @DisplayName("풀 낙찰은 20점을 유지하며 기루와 노기루를 반복 변경할 수 있다")
  void fullAwardAllowsRepeatedSuitChanges() {
    Bid award = new Bid(20, Trump.SPADE);
    assertTrue(
        ContractChangeRules.canChange(award, award, new Bid(20, Trump.DIAMOND), GamePhase.DISCARD));
    assertTrue(
        ContractChangeRules.canChange(
            award, new Bid(20, Trump.DIAMOND), new Bid(20, Trump.NO_TRUMP), GamePhase.FRIEND));
    assertFalse(
        ContractChangeRules.canChange(award, award, new Bid(19, Trump.HEART), GamePhase.FRIEND));
    assertFalse(
        ContractChangeRules.canChange(award, award, new Bid(20, Trump.HEART), GamePhase.PLAY));
  }

  @Test
  @DisplayName("바닥 전후 문양 변경에 필요한 공약 인상 폭을 구분한다")
  void respectsStageAndChangeDirection() {
    Bid award = new Bid(16, Trump.SPADE);
    assertTrue(
        ContractChangeRules.canChange(
            award, award, new Bid(16, Trump.NO_TRUMP), GamePhase.BEFORE_KITTY));
    assertFalse(
        ContractChangeRules.canChange(
            award, award, new Bid(16, Trump.NO_TRUMP), GamePhase.DISCARD));
    assertTrue(
        ContractChangeRules.canChange(
            award, award, new Bid(17, Trump.HEART), GamePhase.BEFORE_KITTY));
    assertFalse(
        ContractChangeRules.canChange(award, award, new Bid(17, Trump.HEART), GamePhase.DISCARD));
    assertTrue(
        ContractChangeRules.canChange(
            award, award, new Bid(17, Trump.NO_TRUMP), GamePhase.DISCARD));
    Bid noTrump = new Bid(16, Trump.NO_TRUMP);
    assertFalse(
        ContractChangeRules.canChange(
            noTrump, noTrump, new Bid(17, Trump.SPADE), GamePhase.DISCARD));
    assertTrue(
        ContractChangeRules.canChange(
            noTrump, noTrump, new Bid(18, Trump.SPADE), GamePhase.DISCARD));
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.EnumSource(value = Trump.class, names = "NO_TRUMP",
      mode = org.junit.jupiter.params.provider.EnumSource.Mode.EXCLUDE)
  void fifteenNoTrumpMaySwitchToSixteenSuitOnlyBeforeKitty(Trump suit) {
    var award = new Bid(15, Trump.NO_TRUMP);
    var oneStep = new Bid(16, suit);
    var twoSteps = new Bid(17, suit);
    assertTrue(ContractChangeRules.canChange(award, award, oneStep, GamePhase.BEFORE_KITTY));
    for (var phase : java.util.List.of(GamePhase.DISCARD, GamePhase.FRIEND)) {
      assertFalse(ContractChangeRules.canChange(award, award, oneStep, phase));
      assertTrue(ContractChangeRules.canChange(award, award, twoSteps, phase));
    }
    assertFalse(ContractChangeRules.canChange(award, award, twoSteps, GamePhase.PLAY));
  }
}
