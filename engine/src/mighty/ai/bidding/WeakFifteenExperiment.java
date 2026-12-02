package mighty.ai.bidding;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.LegalBiddingActions;
import mighty.game.observation.BiddingView;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 실험 전용. 손패 평가에서 한 장 보강으로 15에 닿는 후보만 선별합니다. */
final class WeakFifteenExperiment {

  private record Candidate(BidOffer offer, int repairs, int length, int highest) {}

  private WeakFifteenExperiment() {}

  static Optional<BidOffer> candidate(BiddingView view, BiddingHand hand) {
    var highest = view.bidding().highestBid();
    if (highest.isEmpty() || view.bidding().hasOffered(view.self())) return Optional.empty();
    int points = ((BidOffer) highest.orElseThrow().action()).bid().points();
    if (points != 13 && points != 14) return Optional.empty();
    var legal = LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
        .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
    var existing = new FirstBidPolicy(hand);
    if (Arrays.stream(Trump.values()).anyMatch(trump -> existing.genuine(new Bid(15, trump)))) {
      return Optional.empty();
    }
    return legal.stream()
        .filter(offer -> offer.bid().points() == 15 && offer.bid().trump() != Trump.NO_TRUMP)
        .map(offer -> assess(offer, view.hand(), hand))
        .filter(candidate -> candidate.repairs() > 0)
        .max(Comparator.comparingInt(Candidate::repairs)
            .thenComparingInt(Candidate::length)
            .thenComparingInt(Candidate::highest))
        .map(Candidate::offer);
  }

  private static Candidate assess(BidOffer offer, List<Card> cards, BiddingHand hand) {
    Trump trump = offer.bid().trump();
    var resources = CandidateResources.from(hand, trump);
    int length = resources.length();
    int highest = resources.holding().ranks().stream().mapToInt(Rank::value).max().orElse(0);
    if (length < 3 || highest < Rank.JACK.value()) {
      return new Candidate(offer, 0, length, highest);
    }
    var repairs = new ArrayList<StandardCard>();
    for (Suit suit : Suit.values()) {
      if (trump.matches(suit)) {
        // 부족한 기루 장수를 상위 보너스 없이 보강하는 경우만 셉니다.
        Arrays.stream(Rank.values())
            .filter(rank -> rank.value() < Rank.TEN.value())
            .map(rank -> new StandardCard(suit, rank))
            .filter(card -> !hand.contains(card))
            .forEach(repairs::add);
      } else if (length >= 4 && !resources.hasSideOpening()) {
        var entry = new StandardCard(suit, Rank.ACE);
        if (!hand.contains(entry) && !entry.equals(Rules.mighty(trump))) repairs.add(entry);
      }
    }
    int count = 0;
    for (var add : repairs) {
      for (var drop : cards) {
        if (!(drop instanceof StandardCard side) || trump.matches(side.suit())
            || drop.points() != 0 || drop.equals(Rules.gun(trump))) continue;
        var changed = new ArrayList<>(cards);
        changed.remove(drop);
        changed.add(add);
        if (SuitBidEvaluator.assess(CandidateResources.from(BiddingHand.from(changed), trump))
            .canCompete()) {
          count++;
          break;
        }
      }
    }
    return new Candidate(offer, count, length, highest);
  }

  static boolean accepts(int percent, int roll) {
    return roll < percent;
  }
}
