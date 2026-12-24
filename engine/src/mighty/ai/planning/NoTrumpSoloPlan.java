package mighty.ai.planning;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.distribution.NoTrumpDistributionEvaluator;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 첫 물패 손실 뒤 마이티로 회수하는 솔과, 회수 후 주력을 개발하는 조건부 솔을 구분합니다. */
public record NoTrumpSoloPlan(StandardCard opening, double fourPointRisk) {

  private static final int DEAL_SAMPLES = 256;
  private static final double MIN_SEVENTEEN_SUCCESS = 0.70;

  public static boolean supports(Bid contract) {
    return contract.trump() == Trump.NO_TRUMP
        && (contract.points() == 16 || contract.points() == 17);
  }

  public static Optional<NoTrumpSoloPlan> find(List<Card> hand, List<Card> buried, Bid contract) {
    if (!supports(contract) || hand.size() != 10 || buried.size() != 3) return Optional.empty();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!hand.contains(mighty) || !hand.contains(Joker.INSTANCE)) return Optional.empty();
    var seen = new HashSet<>(hand);
    seen.addAll(buried);
    var outside = DeckFactory.create().stream().filter(card -> !seen.contains(card)).toList();
    if (outside.size() != 40) return Optional.empty();
    var losers =
        hand.stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(card -> !card.equals(mighty) && blockedByOutside(card, outside))
            .toList();
    if (losers.size() != 1 || losers.get(0).points() != 0)
      return developedOpening(hand, buried, outside, contract);
    var opening = losers.get(0);
    return assessOpening(outside, opening, contract);
  }

  /** 낮은 주력도 개발 후 승리 카드가 되는 운영은 정적 탑 개수만으로 배제하지 않습니다. */
  private static Optional<NoTrumpSoloPlan> developedOpening(
      List<Card> hand, List<Card> buried, List<Card> outside, Bid contract) {
    var resources = NoTrumpControlPlan.analyze(hand, buried);
    if (!resources.runBeforeSupport()) return Optional.empty();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var side =
        hand.stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(c -> c.suit() != resources.primary() && !c.equals(mighty))
            .filter(c -> blockedByOutside(c, outside))
            .toList();
    if (side.size() != 1 || side.get(0).points() != 0) return Optional.empty();
    var distribution = NoTrumpDistributionEvaluator.evaluateSolo(BiddingHand.from(hand), buried);
    int successes =
        contract.points() == 16 ? distribution.sixteenWins() : distribution.seventeenWins();
    if (distribution.samples() == 0) return Optional.empty();
    double risk = 1.0 - (double) successes / distribution.samples();
    return 1 - risk >= MIN_SEVENTEEN_SUCCESS
        ? Optional.of(new NoTrumpSoloPlan(side.get(0), risk))
        : Optional.empty();
  }

  /** 둘 다 가진 특수카드와 일반 탑 7장을 남기고 초구에 내줄 카드 하나를 고릅니다. */
  public static Optional<List<Card>> discard(List<Card> hand, Bid contract) {
    if (!supports(contract) || hand.size() != 13) return Optional.empty();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!hand.contains(mighty) || !hand.contains(Joker.INSTANCE)) return Optional.empty();
    var seen = new HashSet<>(hand);
    var outside = DeckFactory.create().stream().filter(card -> !seen.contains(card)).toList();
    if (outside.size() != 40) return Optional.empty();
    var tops =
        hand.stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(card -> !card.equals(mighty) && !blockedByOutside(card, outside))
            .toList();
    // 일반 탑을 여덟 장 남길 수 있으면 한 구도 내주지 않는 기존 준비를 유지합니다.
    if (tops.size() != 7) return Optional.empty();
    return hand.stream()
        .filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast)
        .filter(card -> card.points() == 0 && !tops.contains(card))
        .flatMap(card -> assessOpening(outside, card, contract).stream())
        .min(
            Comparator.comparingDouble(NoTrumpSoloPlan::fourPointRisk)
                .thenComparing(plan -> plan.opening().toCode()))
        .map(
            plan ->
                hand.stream()
                    .filter(card -> !card.equals(mighty) && !(card instanceof Joker))
                    .filter(card -> !tops.contains(card) && !card.equals(plan.opening()))
                    .toList());
  }

  private static Optional<NoTrumpSoloPlan> assessOpening(
      List<Card> outside, StandardCard opening, Bid contract) {
    double risk = estimateFourPointRisk(outside, opening.suit());
    // 엿노는 네 점을 내줘도 성공합니다. 곱노는 기존 곱노 후보와 같은 달성률 기준을 씁니다.
    return contract.points() == 16 || 1 - risk >= MIN_SEVENTEEN_SUCCESS
        ? Optional.of(new NoTrumpSoloPlan(opening, risk))
        : Optional.empty();
  }

  private static boolean blockedByOutside(StandardCard card, List<Card> outside) {
    return outside.stream()
        .anyMatch(
            other ->
                other instanceof StandardCard higher
                    && higher.suit() == card.suit()
                    && higher.rank().value() > card.rank().value());
  }

  private static double estimateFourPointRisk(List<Card> outside, Suit suit) {
    var deal = new ArrayList<>(outside);
    var random = new Random(outside.stream().map(Card::toCode).toList().hashCode());
    int traps = 0;
    for (int sample = 0; sample < DEAL_SAMPLES; sample++) {
      Collections.shuffle(deal, random);
      boolean allCanScore = true;
      for (int seat = 0; seat < 4 && allCanScore; seat++) {
        boolean follows = false;
        boolean suitPoint = false;
        boolean otherPoint = false;
        for (Card card : deal.subList(seat * 10, (seat + 1) * 10)) {
          if (card instanceof StandardCard ordinary && ordinary.suit() == suit) {
            follows = true;
            suitPoint |= card.points() > 0;
          } else {
            otherPoint |= card.points() > 0;
          }
        }
        allCanScore = follows ? suitPoint : otherPoint;
      }
      if (allCanScore) traps++;
    }
    return (double) traps / DEAL_SAMPLES;
  }
}
