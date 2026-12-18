package mighty.ai.preparation;

import java.util.List;
import mighty.game.bidding.Bid;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Suit;
import mighty.model.Trump;

/** Do not try a voluntary full suited contract on a short, exposed trump run. */
final class SuitedFullAdmission {
  private SuitedFullAdmission() {}

  static boolean allows(Bid current, Bid proposed, List<Card> kept, List<Card> buried) {
    var trump = proposed.trump();
    if (proposed.points() != Bid.MAX_POINTS || trump == Trump.NO_TRUMP || proposed.equals(current))
      return true;
    var line = DiscardLine.analyze(Suit.valueOf(trump.name()), trump, kept, buried);
    if (line.tops() >= 2) return true;
    int ownedControls = (kept.contains(Rules.mighty(trump)) ? 1 : 0)
        + (kept.contains(Joker.INSTANCE) ? 1 : 0);
    if (line.size() < 2) return false;
    // Natural length is not an opening entry. Even a long line still needs
    // a way past its top blockers before it can draw a concentrated opponent.
    if (line.tops() == 0 && line.blockers() > ownedControls + 1) return false;
    if (ownedControls == 2 || line.size() >= 5) return true;
    // A single top only wins its own round. Do not let generic friend relief
    // count as another reserved control on a short, broken continuation.
    int next = line.held().get(1).rank().value();
    return line.outside().stream().filter(c -> c.rank().value() > next).count() < 2;
  }
}
