package mighty.game.round;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class ActualChipSettlementTest {
  private static final Seat D = new Seat(0), F = new Seat(1), A = new Seat(2),
      B = new Seat(3), C = new Seat(4);

  @Test
  void oppositionPaysAtMostItsBalance() {
    var result = winning(F);
    var settlement = settle(result, false, balances(40, 15, 2, 20, 25), 0);
    var nominalDebit = RoundSettlement.nominal(result, false).get(A);
    assertEquals(-7, nominalDebit);
    mighty.testing.PolicyOracleProbe.verify("BID-04 charge nominal instead of real balance",
        settlement.net(A), nominalDebit, debit -> assertEquals(-2, debit));
    assertEquals(16, settlement.net(D) + settlement.net(F));
  }

  @Test
  void failedDeclarerPaysInFullAndFriendHasLimitedLiability() {
    var settlement = settle(losing(), false, balances(1, 2, 10, 10, 20), 0);
    assertEquals(-12, settlement.net(D));
    assertEquals(-2, settlement.net(F));
  }

  @Test
  void collectionUsesTheVirtualDealsActualFriendSeat() {
    var balances = balances(35, 12, 2, 25, 20);
    var friendWithTwelve = settle(winning(F), false, balances, 0);
    var friendWithTwo = settle(winning(A), false, balances, 0);
    assertEquals(10, friendWithTwelve.net(D));
    assertEquals(14, friendWithTwo.net(D));
  }

  @Test
  void losingPotIsCarriedOrPaidToOppositionAtGameEnd() {
    var ending = settle(losing(), false, balances(1, 2, 10, 10, 20), 5);
    assertEquals(Map.of(A, 2, B, 2, C, 1), ending.bonus());
    assertEquals(0, ending.potRemaining());
    var continuing = settle(losing(), false, balances(40, 15, 10, 10, 20), 5);
    assertEquals(Map.of(), continuing.bonus());
    assertEquals(5, continuing.potRemaining());
  }

  @Test
  void winningPotUsesFloorAndFriendCapOrFullSoloPayment() {
    var balances = balances(40, 15, 10, 10, 20);
    assertEquals(Map.of(D, 3, F, 2), settle(winning(F), false, balances, 5).bonus());
    assertEquals(Map.of(D, 10, F, 5), settle(winning(F), false, balances, 15).bonus());
    assertEquals(Map.of(D, 15), settle(winning(null), true, balances, 15).bonus());
  }

  @Test
  void syntheticRoundUsesAbsoluteBalancesWithARestingSeat() {
    var resting = new Seat(5);
    var table = new ChipEvaluation.Table(
        List.of(D, A, B, C, resting), Map.of(D, 30, F, 40, A, 30, B, 30, C, 2, resting, 30), 0);
    try (var request = ChipEvaluation.bind(table, B);
        var synthetic = ChipEvaluation.synthetic()) {
      assertEquals(-7, ChipEvaluation.score(winning(A), false, B));
      assertEquals(-2, ChipEvaluation.score(winning(A), false, F));
    }
    assertNull(ChipEvaluation.current());
  }

  @Test
  void friendBankruptcyAwardsRemainderByPreSettlementBalance() {
    var ending = settle(losing(), false, balances(40, 1, 40, 10, 20), 5);
    assertEquals(Map.of(A, 1, B, 2, C, 2), ending.bonus());
    assertEquals(0, ending.potRemaining());
  }

  @Test
  void fullNoTrumpCollectsOnlyAvailableChips() {
    var win = new RoundResult(D, new Bid(20, Trump.NO_TRUMP), Optional.of(F),
        Map.of(D, 20, F, 0, A, 0, B, 0, C, 0), 0);
    var payment = settle(win, false, balances(40, 40, 40, 40, 40), 0);
    assertEquals(112, RoundSettlement.nominal(win, false).get(D));
    assertEquals(80, payment.net(D));
    assertEquals(40, payment.net(F));
  }

  private static RoundResult winning(Seat friend) {
    return new RoundResult(D, new Bid(16, Trump.HEART), Optional.ofNullable(friend),
        Map.of(D, 17, F, 0, A, 0, B, 2, C, 1), 0);
  }

  private static RoundResult losing() {
    return new RoundResult(D, new Bid(16, Trump.HEART), Optional.of(F),
        Map.of(D, 9, F, 1, A, 4, B, 4, C, 2), 0);
  }

  private static Map<Seat, Integer> balances(int d, int f, int a, int b, int c) {
    return Map.of(D, d, F, f, A, a, B, b, C, c);
  }

  private static RoundSettlement.Actual settle(
      RoundResult result, boolean solo, Map<Seat, Integer> balances, int pot) {
    var actual = RoundSettlement.settle(result, solo, balances, pot, new Random(7));
    int net = balances.keySet().stream().mapToInt(actual::net).sum();
    assertEquals(pot, net + actual.potRemaining());
    return actual;
  }
}
