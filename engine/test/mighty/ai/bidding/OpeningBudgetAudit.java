package mighty.ai.bidding;

import java.util.*;
import java.util.stream.IntStream;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.game.round.ChipEvaluation;
import mighty.model.Trump;

/** Reproducible opening hands. Timing and completed pairs depend on the host. */
public final class OpeningBudgetAudit {
  public static void main(String[] args) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var state = BiddingState.start(
        new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), seats.get(0));
    var balances = new HashMap<Seat, Integer>();
    seats.forEach(seat -> balances.put(seat, 40));
    var legal = LegalBiddingActions.bidAndPassActions(state).stream()
        .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
    var nt = new BidOffer(new Bid(15, Trump.NO_TRUMP));
    var random = new Random(12142026);
    try (var scope = ChipEvaluation.bind(
        new ChipEvaluation.Table(seats, balances, 0), seats.get(0))) {
      System.out.println("draw\tpick\tbasePairs\trebidPairs\tms\tstop\tbase\trebid\thand");
      for (int i = 0, n = 0; i < 20000 && n < 24; i++) {
        var deck = new ArrayList<>(DeckFactory.create());
        Collections.shuffle(deck, random);
        var hand = List.copyOf(deck.subList(0, 10));
        var policy = new FirstBidPolicy(BiddingHand.from(hand));
        var offers = policy.genuineOffers(legal);
        var development = policy.kittyDevelopmentOffer(legal, offers);
        var candidates = new HashSet<>(offers);
        development.ifPresent(candidates::add);
        if (!candidates.contains(nt) || candidates.size() < 2) continue;
        n++;
        var view = new BiddingView(seats.get(0), hand, 40, state);
        var trace = new AuctionDiagnostics();
        long start = System.nanoTime();
        var pick = new RuleBiddingPolicy().choose(view, trace);
        System.out.printf(Locale.ROOT, "%d\t%s\t%d\t%d\t%.2f\t%s\t%s\t%s\t%s%n",
            i, pick, trace.counts.get(AuctionDiagnostics.Counter.BASE_PAIRS.ordinal()),
            trace.counts.get(AuctionDiagnostics.Counter.EXTRA_PAIRS.ordinal()),
            (System.nanoTime() - start) / 1e6, trace.stop, trace.baseline, trace.additional,
            hand.stream().map(card -> card.toCode()).toList());
      }
    }
  }
}
