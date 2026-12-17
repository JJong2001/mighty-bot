package mighty.ai.play.opposition;

import java.util.*;
import mighty.ai.play.PlayFacts;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * 동료가 버리는 문양은 확정 무문양이 아닌 수비 분담 신호로만 사용합니다.
 */
public final class OppositionGuards {

  private OppositionGuards() {
  }

  /**
   * 공개된 운영 문양은 높은 카드와 받쳐 줄 장수를 함께 남깁니다.
   */
  public static boolean protectsDevelopment(View view, PlayFacts facts, Suit suit) {
    var inference = facts.declarerSuits().assess(suit);
    if (view.role() != mighty.game.Role.OPPOSITION
        || inference.shownVoid()
        || (!inference.operating() && inference.ordinaryLeads() == 0)) {
      return false;
    }
    return holdsStopper(view, facts, suit, null);
  }

  private static boolean holdsStopper(View view, PlayFacts facts, Suit suit, Card spent) {
    List<StandardCard> held =
        view.hand().stream()
            .filter(c -> !c.equals(spent))
            .filter(
                c ->
                    c instanceof StandardCard s
                        && s.suit() == suit
                        && !c.equals(Rules.mighty(view.contract().trump())))
            .map(StandardCard.class::cast)
            .toList();
    if (held.isEmpty()) {
      return false;
    }
    int highest = held.stream().mapToInt(c -> c.rank().value()).max().orElseThrow();
    long threats =
        facts.cards().outsideCards().stream()
            .filter(
                c ->
                    c.equals(Rules.mighty(view.contract().trump()))
                        || c instanceof Joker
                        || c instanceof StandardCard s
                        && s.suit() == suit
                        && s.rank().value() > highest)
            .count();
    // 프렌드에게 주력이 없어 반환하지 못할 수 있으므로 마이티 소모처를 주력으로 확정하지 않습니다.
    // 보존 가능성과 확정 승리는 다릅니다. 일반 상위만으로도 받침이 소진될 약한 묶음은 버릴 수 있습니다.
    long ordinaryBlockers =
        facts.cards().outsideCards().stream()
            .filter(
                c ->
                    c instanceof StandardCard other
                        && other.suit() == suit
                        && !c.equals(Rules.mighty(view.contract().trump()))
                        && other.rank().value() > highest)
            .count();
    boolean possibleDefense =
        facts.declarerSuits().assess(suit).reinforced()
            && held.size() >= 2
            && held.size() > ordinaryBlockers
            && held.stream().anyMatch(c -> c.points() > 0);
    return held.size() > threats || possibleDefense;
  }

  public static long releasedBy(View view, PlayFacts facts, Suit suit) {
    var allies = new HashSet<mighty.game.Seat>();
    for (var trick : view.context().history()) {
      Suit leadSuit =
          Rules.conditionsFor(
                  view.contract().trump(), trick.number(), trick.cards().get(0).action())
              .leadSuit();
      for (var play : trick.cards()) {
        if (!play.seat().equals(view.self())
            && facts.teams().isAlly(play.seat())
            && play.action().card() instanceof StandardCard c
            && c.suit() == suit
            && c.suit() != leadSuit
            && !c.equals(Rules.mighty(view.contract().trump()))) {
          allies.add(play.seat());
        }
      }
    }
    return allies.size();
  }

  /**
   * 점수를 지원할 수 없는 자유 버림에서 마지막 방어 묶음을 끊지 않는다.
   */
  public static Optional<Action> discard(View view, PlayFacts facts, List<Action> choices) {
    if (view.role() != mighty.game.Role.OPPOSITION || view.contract().trump() != Trump.NO_TRUMP
        || facts.allyWinning() || choices.size() < 2) {
      return Optional.empty();
    }
    var cost = new HashMap<Action, Boolean>();
    for (var action : choices) {
      if (!(action.card() instanceof StandardCard c) || c.suit() == facts.conditions().leadSuit()
          || c.equals(Rules.mighty(Trump.NO_TRUMP)) || c.equals(Rules.gun(Trump.NO_TRUMP))) {
        return Optional.empty();
      }
      cost.put(action,
          holdsStopper(view, facts, c.suit(), null) && !holdsStopper(view, facts, c.suit(), c));
    }
    if (!cost.containsValue(true)) {
      return Optional.empty();
    }
    return choices.stream().min(Comparator.comparing((Action a) -> cost.get(a))
        .thenComparingLong(a -> releasedBy(view, facts, ((StandardCard) a.card()).suit()))
        .thenComparingInt(a -> ((StandardCard) a.card()).rank().value()));
  }
}
