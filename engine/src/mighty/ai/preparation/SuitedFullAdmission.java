package mighty.ai.preparation;

import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicBid;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Suit;
import mighty.model.Trump;

/** Screen optional suited upgrades by the continuation they can actually control. */
final class SuitedFullAdmission {
  private SuitedFullAdmission() {}

  /**
   * Extra main-suit exposure for a generic recovery plan. This is an admission
   * floor, not a number of points already lost or a claim that a bidder owns a
   * particular honor. Named operations account for their own return separately.
   */
  static int contestedRecoveryFloor(Bid current, Bid proposed, Seat self, List<PublicBid> auction,
      DiscardLine main, int ownedControls, boolean genericRecovery) {
    if (!genericRecovery || proposed.trump() == Trump.NO_TRUMP || proposed.equals(current)
        || proposed.points() < 15 || proposed.points() >= Bid.MAX_POINTS
        || ownedControls >= 2 || main.tops() >= 2) return 0;
    boolean pressure = auction.stream().anyMatch(p -> !p.seat().equals(self)
        && p.action() instanceof BidOffer offered
        && offered.bid().trump() == proposed.trump() && offered.bid().points() >= 16);
    if (!pressure) return 0;
    if (main.size() <= main.tops()) return 0;
    int continuation = main.held().get(main.tops()).rank().value();
    long blockers = main.outside().stream().filter(c -> c.rank().value() > continuation).count();
    // The remaining high cards might share a seat; an anticipated special
    // friend entry does not pull a separate high card for free.
    return (int) Math.max(0, blockers - ownedControls + (blockers > ownedControls ? 1 : 0));
  }

  static boolean allows(Bid current, Bid proposed, List<Card> kept, List<Card> buried) {
    var trump = proposed.trump();
    if (proposed.points() != Bid.MAX_POINTS || trump == Trump.NO_TRUMP || proposed.equals(current))
      return true;
    var line = DiscardLine.analyze(Suit.valueOf(trump.name()), trump, kept, buried);
    // 문양을 바꿔 마이티를 잃는 경우, 외부 조커와 기루 공백, 부기루 공백을
    // 하나의 마이티 프렌드로 모두 해결했다고 볼 수 없다.
    if (current.trump() != trump && (kept.contains(Rules.mighty(current.trump()))
        || buried.contains(Rules.mighty(current.trump())))
        && !kept.contains(Rules.mighty(trump)) && !kept.contains(Joker.INSTANCE)
        && !buried.contains(Joker.INSTANCE) && !kept.contains(Rules.gun(trump))
        && line.loose() > 0 && line.outside().stream()
            .filter(c -> c.rank().value() > line.held().get(line.tops()).rank().value()).count() > 1
        && java.util.Arrays.stream(Suit.values()).filter(s -> !trump.matches(s))
            .map(s -> DiscardLine.analyze(s, trump, kept, buried))
            .anyMatch(side -> side.loose() > 0)) return false;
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
