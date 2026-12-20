package mighty.ai.bidding;

import java.util.List;
import java.util.Optional;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingAction;
import mighty.game.deal.DealFormat;
import mighty.game.observation.BiddingView;
import mighty.model.Rank;
import mighty.model.Trump;
import mighty.model.Suit;

/** Personal five-player entry only. Do not apply this to opponents or post-kitty plans. */
final class PersonalSuitEntry {
  private PersonalSuitEntry() {}

  static Optional<BidOffer> splitOpening(BiddingView view, BiddingHand hand, BiddingAction personal) {
    if (!Boolean.parseBoolean(System.getProperty("mighty.experimental.splitFifteenEntry", "true"))
        || !view.bidding().history().isEmpty()
        || !(personal instanceof BidOffer offer) || offer.bid().points() < 14) return Optional.empty();
    var main = CandidateResources.from(hand, offer.bid().trump());
    if (main.length() != 4 || !main.has(Rank.KING) || main.has(Rank.ACE)
        || !main.hasSideOpening() || main.mighty() || main.joker()) return Optional.empty();
    return Optional.of(new BidOffer(new mighty.game.bidding.Bid(14, offer.bid().trump())));
  }

  static Optional<BiddingAction> decision(BiddingView view, BiddingHand hand) {
    if (view.bidding().participants().format() != DealFormat.FIVE_PLAYER_OPENING
        || view.hand().size() != 10) return Optional.empty();
    CandidateResources main = null;
    for (var suit : Trump.values()) {
      if (suit == Trump.NO_TRUMP || hand.trumpCount(suit) < 4) continue;
      // Leave competing long suits to the normal plan comparison.
      if (main != null) return Optional.empty();
      main = CandidateResources.from(hand, suit);
    }
    // Special cards outrank side winners. Resolve Mighty for this suit before counting entries.
    if (main == null || main.joker() || main.mighty()) return Optional.empty();
    if (main.length() > 5 || main.has(Rank.ACE)
        || main.length() == 5 && main.has(Rank.KING))
      return Optional.empty();

    // At Q or below, length matters more than whether the top is Q, J or 10.
    boolean weakFour = main.length() == 4 && !main.has(Rank.KING);
    boolean avoid = weakFour || !main.hasSideOpening();
    // An independent no-trump plan must still be evaluated.
    var nt = NoTrumpBidEvaluator.assess(CandidateResources.from(hand, Trump.NO_TRUMP), List.of());
    if (nt.canCompete() && nt.ceilingPoints() >= 15) return Optional.empty();
    int winners = 0;
    for (var side : Suit.values()) {
      if (side != main.primary()) winners += hand.ordinaryTopRunLength(side, main.trump());
    }
    // Provisional boundary for the compulsory opening. Do not force an overcall.
    int points = avoid ? 13 : winners >= 2 ? 15 : 14;
    if (view.bidding().history().isEmpty()) {
      return Optional.of(new BidOffer(new Bid(points, main.trump())));
    }
    if (view.bidding().hasOffered(view.self()) || points < 15
        || view.bidding().highestBid().filter(p -> p.action() instanceof BidOffer o
            && o.bid().points() >= 15).isPresent()) {
      return Optional.of(BidPass.INSTANCE);
    }
    return Optional.empty();
  }
}
