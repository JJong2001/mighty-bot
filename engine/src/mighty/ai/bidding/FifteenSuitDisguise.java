package mighty.ai.bidding;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import mighty.game.GamePhase;
import mighty.game.bidding.Bid;
import mighty.game.bidding.ContractChangeRules;
import mighty.model.Trump;

/** 실제 16문양이 가능한 자기 패로만 15문양을 위장합니다. */
public final class FifteenSuitDisguise {

  private static final int OPENING_POINTS = 15;

  private FifteenSuitDisguise() {}

  private record Plan(Bid advertised, Bid beforeKitty) {}

  static Optional<Bid> advertise(BiddingHand hand, Bid selected) {
    if (!isFifteenSuit(selected)) {
      return Optional.empty();
    }
    return forHand(hand).stream()
        .filter(plan -> plan.beforeKitty().trump() == selected.trump())
        .map(Plan::advertised)
        .findFirst();
  }

  public static Optional<Bid> recover(BiddingHand hand, Bid awarded, Bid current) {
    if (!awarded.equals(current) || !isFifteenSuit(awarded)) {
      return Optional.empty();
    }
    return forHand(hand).stream()
        .filter(plan -> plan.advertised().equals(awarded))
        .map(Plan::beforeKitty)
        .filter(next -> ContractChangeRules.canChange(awarded, current, next, GamePhase.BEFORE_KITTY))
        .findFirst();
  }

  private static List<Plan> forHand(BiddingHand hand) {
    var suits =
        Arrays.stream(Trump.values())
            .filter(trump -> trump != Trump.NO_TRUMP)
            .map(trump -> suitedAssessment(hand, trump))
            .toList();
    // 바닥 전에도 같은 열 장으로 실제 문양을 복원할 수 있도록 정렬 기준을 고정합니다.
    var intended =
        suits.stream()
            .filter(suit -> suit.canCompete() && suit.ceilingPoints() > OPENING_POINTS)
            .sorted(
                Comparator.comparingInt(BidAssessment::ceilingPoints)
                    .thenComparingInt(BidAssessment::preference)
                    .reversed())
            .toList();
    var disguises =
        suits.stream()
            .filter(suit -> !suit.canCompete() || suit.ceilingPoints() < OPENING_POINTS)
            .sorted(Comparator.comparingInt(suit -> hand.trumpCount(suit.trump())))
            .toList();
    return IntStream.range(0, Math.min(intended.size(), disguises.size()))
        .mapToObj(
            i ->
                new Plan(
                    new Bid(OPENING_POINTS, disguises.get(i).trump()),
                    new Bid(OPENING_POINTS + 1, intended.get(i).trump())))
        .toList();
  }

  private static BidAssessment suitedAssessment(BiddingHand hand, Trump trump) {
    return SuitBidEvaluator.assess(CandidateResources.from(hand, trump));
  }

  private static boolean isFifteenSuit(Bid bid) {
    return bid.points() == OPENING_POINTS && bid.trump() != Trump.NO_TRUMP;
  }
}
