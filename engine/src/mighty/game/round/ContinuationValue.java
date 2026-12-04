package mighty.game.round;

import mighty.game.Seat;

/** Expected change from a public, non-terminal ledger until the game ends. */
@FunctionalInterface
public interface ContinuationValue {
  double estimate(ChipEvaluation.Table after, Seat self, Seat nextBidder);
}
