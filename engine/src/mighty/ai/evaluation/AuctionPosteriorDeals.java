package mighty.ai.evaluation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import mighty.ai.bidding.AuctionDealWeights;
import mighty.game.Seat;
import mighty.game.bidding.PublicBid;
import mighty.model.Card;

/** Opt-in samples complete legal opponent deals for a known post-kitty holding. */
final class AuctionPosteriorDeals {
  static final String EXPERIMENT = "mighty.experimental.auctionPosterior";
  static final String HYBRID_EXPERIMENT = "mighty.experimental.auctionPosteriorHybrid";
  static final int PROPOSALS = 4;
  private static final Seat DECLARER = new Seat(0);
  private final AuctionDealWeights model;
  private final List<Card> unseen;

  static Optional<AuctionPosteriorDeals> experimental(List<Card> unseen, List<PublicBid> virtualAuction) {
    boolean hybrid = Boolean.parseBoolean(System.getProperty(HYBRID_EXPERIMENT, "true"));
    if (!hybrid && !Boolean.parseBoolean(System.getProperty(EXPERIMENT, "true"))) return Optional.empty();
    return forPublicAuction(unseen, virtualAuction, hybrid);
  }

  static Optional<AuctionPosteriorDeals> forPublicAuction(List<Card> unseen, List<PublicBid> virtualAuction) {
    return forPublicAuction(unseen, virtualAuction, false);
  }

  private static Optional<AuctionPosteriorDeals> forPublicAuction(
      List<Card> unseen, List<PublicBid> virtualAuction, boolean hybrid) {
    if (unseen.size() != 40 || virtualAuction.stream().anyMatch(e -> e.seat().index() >= 5))
      return Optional.empty();
    var weights = hybrid ? AuctionDealWeights.hybridFrom(virtualAuction, DECLARER)
        : AuctionDealWeights.from(virtualAuction, DECLARER);
    return weights.hasEvidence() ? Optional.of(new AuctionPosteriorDeals(weights, unseen)) : Optional.empty();
  }

  private AuctionPosteriorDeals(AuctionDealWeights model, List<Card> unseen) {
    this.model = model;
    this.unseen = List.copyOf(unseen);
  }

  List<Card> next(Random random) {
    var pools = new ArrayList<List<Card>>(PROPOSALS);
    var hands = new ArrayList<java.util.Map<Seat, List<Card>>>(PROPOSALS);
    for (int pick = 0; pick < PROPOSALS; pick++) {
      var pool = new ArrayList<>(unseen);
      Collections.shuffle(pool, random);
      pools.add(pool);
      var layout = new LinkedHashMap<Seat, List<Card>>();
      for (int i = 0; i < 4; i++) layout.put(new Seat(i + 1), pool.subList(10 * i, 10 * (i + 1)));
      hands.add(layout);
    }
    var bank = model.softenedWeights(hands);
    double roll = random.nextDouble();
    for (int i = 0; i < pools.size() - 1; i++) {
      roll -= bank.probabilities().get(i);
      if (roll < 0) return pools.get(i);
    }
    return pools.get(pools.size() - 1);
  }
}