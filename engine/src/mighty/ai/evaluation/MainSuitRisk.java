package mighty.ai.evaluation;

import java.util.List;
import mighty.game.round.RoundResult;
import mighty.game.trick.PublicTrick;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Counts lost control in completed simulated rounds only. Never inspects the live deal. */
public final class MainSuitRisk {
  public static boolean collapsed(RoundResult result, List<PublicTrick> tricks) {
    if (result.succeeded() || tricks.size() < 3) return false;
    var trump = result.contract().trump();
    int[] lengths = new int[Suit.values().length];
    int longest = 0;
    if (trump == Trump.NO_TRUMP) {
      // A setting declaration may leave the main suit ambiguous.
      if (tricks.size() != 10) return false;
      for (var trick : tricks) for (var play : trick.cards()) {
        if (play.seat().equals(result.declarer()) && play.action().card() instanceof StandardCard c)
          longest = Math.max(longest, ++lengths[c.suit().ordinal()]);
      }
    }
    int run = 0;
    int[] beaten = new int[lengths.length];
    for (var trick : tricks) {
      if (trick.winner().equals(result.declarer()) || result.friend().filter(trick.winner()::equals).isPresent()) {
        run = 0;
        java.util.Arrays.fill(beaten, 0);
        continue;
      }
      run++;
      StandardCard own = null, winner = null;
      for (var play : trick.cards()) {
        if (!(play.action().card() instanceof StandardCard c)) continue;
        if (play.seat().equals(result.declarer())) own = c;
        if (play.seat().equals(trick.winner())) winner = c;
      }
      if (own != null && winner != null && own.suit() == winner.suit()
          && own.rank().value() < winner.rank().value()
          && (trump == Trump.NO_TRUMP ? lengths[own.suit().ordinal()] == longest : trump.matches(own.suit()))) {
        beaten[own.suit().ordinal()]++;
      }
      if (run >= 3) for (int losses : beaten) if (losses >= 2) return true;
    }
    return false;
  }

  private int collapses;
  private int backRuns;

  public void record(boolean collapsed, RoundResult result) {
    if (!collapsed) return;
    collapses++;
    if (result.teamPoints() <= result.contract().points() - 10) backRuns++;
  }

  public boolean needsConfirmationOver(MainSuitRisk other) {
    return backRuns > other.backRuns || collapses >= other.collapses + 2;
  }

  public boolean hasCollapse() {
    return collapses > 0;
  }

  public boolean hasCollapsedBackRun() {
    return backRuns > 0;
  }
}
