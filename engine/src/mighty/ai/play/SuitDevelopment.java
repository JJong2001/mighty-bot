package mighty.ai.play;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import mighty.game.Seat;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Suit;

/** 자기 패와 공개 카드로 부기루의 상위 소모·길이 육성 가능성을 분석합니다. */
public record SuitDevelopment(Suit suit, List<StandardCard> held, List<StandardCard> blockers) {

  public SuitDevelopment {
    held = List.copyOf(held);
    blockers = List.copyOf(blockers);
  }

  public static SuitDevelopment analyze(View view, PlayFacts facts, Suit suit) {
    return facts.development(view, suit);
  }

  static SuitDevelopment compute(View view, PlayFacts facts, Suit suit) {
    var mighty = Rules.mighty(view.contract().trump());
    List<StandardCard> held =
        view.hand().stream()
            .filter(
                card ->
                    card instanceof StandardCard standard
                        && standard.suit() == suit
                        && !card.equals(mighty))
            .map(StandardCard.class::cast)
            .sorted(Comparator.comparingInt((StandardCard card) -> card.rank().value()).reversed())
            .toList();
    int highest = held.isEmpty() ? 0 : held.get(0).rank().value();
    List<StandardCard> blockers =
        facts.cards().outsideCards().stream()
            .filter(
                card ->
                    card instanceof StandardCard standard
                        && standard.suit() == suit
                        && !card.equals(mighty)
                        && standard.rank().value() > highest)
            .map(StandardCard.class::cast)
            .toList();
    return new SuitDevelopment(suit, held, blockers);
  }

  /** 외부 상위를 빼는 동안 남길 길이가 있는지 확인합니다. 상대 소유·분산은 확정하지 않습니다. */
  public boolean canDevelop() {
    return held.size() >= 2
        && !blockers.isEmpty()
        && blockers.size() < held.size()
        && (held.get(0).rank().value() >= Rank.TEN.value() || held.size() >= 4);
  }

  public StandardCard probingCard() {
    return held.get(held.size() - 1);
  }

  /** 야당의 간 위험을 확인한 선출 경로에서, 한 구에 상위를 함께 뺄 수 있는지 봅니다. */
  public Optional<StandardCard> middleProbe(View view, PlayFacts facts) {
    if (held.size() < 3 || blockers.isEmpty()) {
      return Optional.empty();
    }
    var outside = facts.cards().outsideCards();
    var mighty = Rules.mighty(view.contract().trump());
    if (outside.contains(mighty) || outside.contains(Joker.INSTANCE)) {
      return Optional.empty();
    }
    List<StandardCard> outsideSuit =
        facts.cards().outsideCards(suit).stream()
            .sorted(Comparator.comparingInt(card -> card.rank().value()))
            .toList();
    int low = probingCard().rank().value();
    for (StandardCard middle : held.subList(1, held.size() - 1)) {
      int rank = middle.rank().value();
      // 그 사이의 외부 카드가 남으면 다음 구에서 낮은 카드만으로 버티기 어렵습니다.
      if (outsideSuit.stream()
          .anyMatch(card -> card.rank().value() > low && card.rank().value() < rank)) {
        continue;
      }
      List<StandardCard> higher =
          outsideSuit.stream().filter(card -> card.rank().value() > rank).toList();
      if (higher.size() >= 2 && canFollowTogether(facts, higher)) {
        return Optional.of(middle);
      }
    }
    return Optional.empty();
  }

  private boolean canFollowTogether(PlayFacts facts, List<StandardCard> higher) {
    List<Seat> followers = facts.remainingSeats();
    CardLocationInference locations = facts.locations();
    Set<Seat> holders = new HashSet<>();
    int previousLast = -1;
    boolean ordered = true;
    for (StandardCard card : higher) {
      Set<Seat> possible = locations.possibleHolders(card);
      if (possible.isEmpty() || !followers.containsAll(possible)) {
        return false;
      }
      int first = possible.stream().mapToInt(followers::indexOf).min().orElseThrow();
      ordered &= first > previousLast;
      previousLast = possible.stream().mapToInt(followers::indexOf).max().orElseThrow();
      holders.addAll(possible);
    }
    if (ordered) {
      return true;
    }
    // 순서가 불명확해도 각 보유자가 부기루를 한 장만 가질 수 있다면 그 장을 따라야 합니다.
    return holders.size() >= higher.size()
        && holders.stream()
            .allMatch(
                seat -> {
                  int otherSuits = 0;
                  for (Suit other : Suit.values()) {
                    if (other != suit) {
                      otherSuits += locations.countRange(seat, other).minimum();
                    }
                  }
                  return facts.cards().trumps().remainingHand(seat) - otherSuits <= 1;
                });
  }
}
