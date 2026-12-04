package mighty.game.round;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class ContinuationBiddingTest {
  private final Seat declarer = new Seat(0), friend = new Seat(1), payer = new Seat(2),
      fourth = new Seat(3), fifth = new Seat(4);
  private final RoundResult win = new RoundResult(declarer, new Bid(16, Trump.HEART),
      Optional.of(friend), Map.of(declarer, 17, friend, 0, payer, 0, fourth, 2, fifth, 1), 0);

  @Test
  void appliesFractionalFutureOnlyToBiddingAndUsesPublicAfterState() {
    var initial = table(11, 15);
    try (var actual = ChipEvaluation.bind(initial, friend, (next, self, opening) -> {
      assertEquals(friend, self);
      assertEquals(declarer, opening);
      assertEquals(0, next.pot());
      assertEquals(4, next.balances().get(payer));
      return -7.25;
    })) {
      assertEquals(12, ChipEvaluation.score(win,false,friend));
      assertEquals(4.75, ChipEvaluation.bidScore(win,false,friend));
      try (var prepare = ChipEvaluation.roundOnly()) {
        assertEquals(12.0, ChipEvaluation.bidScore(win,false,friend));
      }
    }
  }

  @Test
  void neverQueriesTerminalStateAndKeepsPotPayout() {
    var calls = new AtomicInteger();
    try (var actual = ChipEvaluation.bind(table(2,15), friend, (next,self,opening) -> {
      calls.incrementAndGet();
      return -100;
    })) {
      assertEquals(ChipEvaluation.score(win,false,friend), ChipEvaluation.bidScore(win,false,friend));
      assertEquals(0,calls.get());
    }
  }

  @Test
  void defaultsToImmediateAndKeepsExplicitContextBetweenCandidateDraws() {
    var table = table(11,0);
    try (var base = ChipEvaluation.bind(table,friend)) {
      var cache = ChipEvaluation.cacheKey();
      assertEquals(7.0,ChipEvaluation.bidScore(win,false,friend));
      try (var option = ChipEvaluation.bind(table,friend,(after,self,next) -> 1.25);
          var draw = ChipEvaluation.withDraw(List.of(),List.of())) {
        assertNotEquals(cache,ChipEvaluation.cacheKey());
        assertEquals(8.25,ChipEvaluation.bidScore(win,false,friend));
      }
      assertEquals(cache,ChipEvaluation.cacheKey());
    }
  }

  private ChipEvaluation.Table table(int low,int pot) {
    return new ChipEvaluation.Table(List.of(declarer,friend,payer,fourth,fifth),
        Map.of(declarer,35,friend,12,payer,low,fourth,25,fifth,20),pot);
  }
}
