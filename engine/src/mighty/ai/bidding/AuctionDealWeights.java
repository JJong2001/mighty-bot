package mighty.ai.bidding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicBid;
import mighty.model.Card;
import mighty.model.Suit;
import mighty.model.Trump;

/**
 * Soft auction evidence for a complete proposed deal, not an independent prediction for each card.
 * Weights are relative likelihood scores (not empirical probabilities). Hard card-location rules
 * and sampling are left to the caller. A deal that disagrees with the auction retains support.
 */
public final class AuctionDealWeights {
  private static final int MIN_SIGNAL = 15;
  private static final double MAX_ABS_HAND_EVIDENCE = 0.65;
  private static final double MAX_ABS_DEAL_EVIDENCE = 0.90;

  private record Signal(Seat seat, Bid offer) {}

  private final List<Signal> signals;
  private final boolean hybrid;

  private AuctionDealWeights(List<Signal> signals, boolean hybrid) {
    this.signals = List.copyOf(signals);
    this.hybrid = hybrid;
  }

  public static AuctionDealWeights from(List<PublicBid> auction, Seat observer) {
    return from(auction, observer, false);
  }

  public static AuctionDealWeights hybridFrom(List<PublicBid> auction, Seat observer) {
    return from(auction, observer, true);
  }

  private static AuctionDealWeights from(List<PublicBid> auction, Seat observer, boolean hybrid) {
    var bySeat = new TreeMap<Seat, Bid>(Comparator.comparingInt(Seat::index));
    for (var entry : auction) {
      // Repeated offers from one player are correlated. Keep the last meaningful
      // denomination and height; passing itself does not prove a weak holding.
      if (!entry.seat().equals(observer) && entry.action() instanceof BidOffer offer
          && offer.bid().points() >= MIN_SIGNAL) {
        bySeat.put(entry.seat(), offer.bid());
      }
    }
    var signals = new ArrayList<Signal>();
    bySeat.forEach((seat, bid) -> signals.add(new Signal(seat, bid)));
    return new AuctionDealWeights(signals, hybrid);
  }

  public boolean hasEvidence() {
    return !signals.isEmpty();
  }

  /** Hands are initial ten-card auction holdings, not the post-kitty or current trick hands. */
  public double weight(Map<Seat, ? extends List<Card>> fullHands) {
    double logWeight = 0;
    for (var signal : signals) {
      var cards = fullHands.get(signal.seat());
      if (cards == null || cards.size() != 10) continue;
      var hand = BiddingHand.from(cards);
      var bid = signal.offer();
      double evidence = bid.trump() == Trump.NO_TRUMP ? noTrump(hand, bid) : suited(hand, bid, hybrid);
      logWeight += MAX_ABS_HAND_EVIDENCE * evidence;
    }
    return Math.exp(Math.max(-MAX_ABS_DEAL_EVIDENCE, Math.min(MAX_ABS_DEAL_EVIDENCE, logWeight)));
  }

  /**
   * Score each matched-deal bank member once. Returned probabilities sum to one
   * and keep at least 75% effective sample size by shrinking toward uniform.
   */
  public WeightedBank softenedWeights(List<? extends Map<Seat, ? extends List<Card>>> deals) {
    if (deals.isEmpty()) return new WeightedBank(List.of(), 0);
    var raw = new ArrayList<Double>(deals.size());
    double total = 0;
    for (var deal : deals) {
      double score = weight(deal);
      raw.add(score);
      total += score;
    }
    double uniform = 1.0 / deals.size();
    double square = 0;
    for (double score : raw) {
      double probability = score / total;
      square += probability * probability;
    }
    double maxSquare = 1.0 / (.75 * deals.size());
    double retain = square <= maxSquare ? 1.0
        : Math.sqrt((maxSquare - uniform) / (square - uniform));
    var normalized = new ArrayList<Double>(deals.size());
    double softenedSquare = 0;
    for (double score : raw) {
      double probability = uniform + retain * (score / total - uniform);
      normalized.add(probability);
      softenedSquare += probability * probability;
    }
    return new WeightedBank(normalized, 1.0 / softenedSquare);
  }

  public record WeightedBank(List<Double> probabilities, double effectiveSampleSize) {
    public WeightedBank {
      probabilities = List.copyOf(probabilities);
    }
  }

  private static double suited(BiddingHand hand, Bid bid, boolean hybrid) {
    var r = CandidateResources.from(hand, bid.trump());
    var assessment = SuitBidEvaluator.assess(r);
    // Several joint paths can support a bid (length, higher trumps, side
    // winners, specials), rather than requiring any particular card.
    double resources = .55 * r.length() + .22 * r.pointsAtTop()
        + .35 * r.sideAces() + (r.mighty() ? .50 : 0) + (r.joker() ? .44 : 0);
    double target = 2.40 + .56 * (bid.points() - MIN_SIGNAL);
    double margin = (assessment.canCompete() ? assessment.ceilingPoints() : 13) - bid.points();
    // The ordinary bidding policy is a useful guide, not an auction filter.
    double soft = Math.tanh(.72 * (resources - target) + .20 * margin);
    if (!hybrid || bid.points() < 16) return soft;
    // The competitive suited screen treats this as a genuine bid if the
    // assessed ceiling supports it. Blend, rather than condition on that
    // screen: bluffs or a different real trump still have positive support.
    double genuine = assessment.canCompete() && assessment.ceilingPoints() >= bid.points()
        ? 1.0 : -.65;
    return .55 * soft + .45 * genuine;
  }

  private static double noTrump(BiddingHand hand, Bid bid) {
    int cashing = 0;
    int longestRun = 0;
    int cashingSuits = 0;
    for (var suit : Suit.values()) {
      int run = hand.ordinaryTopRunLength(suit, Trump.NO_TRUMP);
      cashing += run;
      longestRun = Math.max(longestRun, run);
      if (run > 0) cashingSuits++;
    }
    double resources = .60 * cashing + .20 * longestRun + .18 * cashingSuits
        + (hand.hasMighty(Trump.NO_TRUMP) ? .72 : 0) + (hand.hasJoker() ? .65 : 0);
    // Don't run the recursive/expensive NT assessment once per sampled deal.
    return Math.tanh(.72 * (resources - (2.50 + .58 * (bid.points() - MIN_SIGNAL))));
  }
}
