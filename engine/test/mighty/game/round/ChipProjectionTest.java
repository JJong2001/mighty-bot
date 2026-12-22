package mighty.game.round;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class ChipProjectionTest {
  private static final Seat D = new Seat(0),
      F = new Seat(1),
      A = new Seat(2),
      B = new Seat(3),
      C = new Seat(4);

  private RoundResult result() {
    return new RoundResult(
        D, new Bid(20, Trump.NO_TRUMP), Optional.of(F), Map.of(D, 20, F, 0, A, 0, B, 0, C, 0), 0);
  }

  @Test
  void noLedgerDoesNotInventTerminationOrActualPayout() {
    var p = ChipEvaluation.projection(result(), false, D);
    assertEquals(RoundSettlement.nominal(result(), false).get(D), p.nominal());
    assertEquals(p.nominal(), p.immediate());
    assertTrue(p.gameEnds().isEmpty());
  }

  @Test
  void reportsTheExistingLimitedPaymentAndTermination() {
    var balances = Map.of(D, 40, F, 70, A, 2, B, 100, C, 100);
    try (var scope =
        ChipEvaluation.bind(new ChipEvaluation.Table(List.of(D, F, A, B, C), balances, 0), D)) {
      var p = ChipEvaluation.projection(result(), false, D);
      var actual = RoundSettlement.settle(result(), false, balances, 0, new Random(0));
      assertEquals(actual.net(D), p.immediate());
      assertTrue(p.gameEnds().orElseThrow());
      assertNotEquals(p.nominal(), p.immediate());
    }
  }

  @Test
  void sufficientBalancesDoNotCountAsGameEnd() {
    var balances = Map.of(D, 1000, F, 1000, A, 1000, B, 1000, C, 1000);
    try (var scope =
        ChipEvaluation.bind(new ChipEvaluation.Table(List.of(D, F, A, B, C), balances, 0), D)) {
      var projection = ChipEvaluation.projection(result(), false, D);
      assertFalse(projection.gameEnds().orElseThrow());
      assertEquals(112, projection.immediate());
    }
  }
}
