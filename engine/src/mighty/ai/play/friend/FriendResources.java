package mighty.ai.play.friend;

import java.util.Comparator;
import java.util.List;
import mighty.ai.play.*;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 점수가 강제로 빨려 나오는 것을 막을 물패와 주공 운영 문양의 연결을 구분합니다. */
final class FriendResources {

  private final View view;
  private final PlayFacts facts;

  FriendResources(View view, PlayFacts facts) {
    this.view = view;
    this.facts = facts;
  }

  private List<StandardCard> holding(Suit suit) {
    return view.hand().stream()
        .filter(
            c ->
                c instanceof StandardCard card
                    && card.suit() == suit
                    && !c.equals(Rules.mighty(view.contract().trump())))
        .map(StandardCard.class::cast)
        .toList();
  }

  boolean preserve(StandardCard card) {
    var held = holding(card.suit());
    var highest = held.stream().max(Comparator.comparingInt(c -> c.rank().value())).orElseThrow();
    long blockers =
        facts.cards().outsideCards(card.suit()).stream()
            .filter(other -> !other.equals(Rules.mighty(view.contract().trump())))
            .filter(other -> other.rank().value() > highest.rank().value())
            .count();
    // 상위 소모를 버티지 못하는 세컨탑카는 반환용 한 장이어도 점수로 처리합니다.
    if (card.points() > 0 && !facts.isSuitTop(card) && held.size() <= blockers) {
      return false;
    }
    if (FriendReturnReserve.protects(view, card)) {
      return true;
    }
    // 탑카도 실제로 선을 얻어 사용할 경로가 있어야 보존합니다.
    if (facts.isSuitTop(card)) {
      // 주공이 공개한 부기루 물패를 나중에 받아 줄 탑은 한 장이어도 연결 자원입니다.
      if (DeclarerOperations.contains(view, facts, card.suit())
          && !facts.cards().isVoid(view.context().declarer(), card.suit())) {
        return true;
      }
      boolean entry =
          view.hand().stream()
              .anyMatch(c -> c instanceof Joker || c.equals(Rules.mighty(view.contract().trump())));
      boolean canFollowLater =
          held.size() > 1
              && facts.cards().trumps().remainingHand(view.context().declarer()) > held.size()
              && !facts.cards().isVoid(view.context().declarer(), card.suit());
      if (entry || canFollowLater) {
        return true;
      }
    }
    if (!DeclarerOperations.contains(view, facts, card.suit())) {
      return false;
    }
    if (held.size() == 1) {
      return false;
    }
    if (held.size() <= blockers) {
      return false;
    }
    if (card.points() == 0) {
      return true;
    }
    return facts.cards().outsideCards().stream()
        .noneMatch(
            c ->
                c instanceof StandardCard other
                    && other.suit() == card.suit()
                    && !c.equals(Rules.mighty(view.contract().trump()))
                    && other.rank().value() > card.rank().value()
                    && other.rank().value() < highest.rank().value());
  }

  private long water(StandardCard card) {
    return holding(card.suit()).stream().filter(c -> c.points() == 0).count();
  }

  private long points(StandardCard card) {
    return holding(card.suit()).stream().filter(c -> c.points() > 0).count();
  }

  private static StandardCard standard(Action action) {
    return (StandardCard) action.card();
  }

  Comparator<Action> supportOrder() {
    // 점수를 실을 때는 이후 더 빨리 강제 추종하게 될 문양부터 쓴다.
    return Comparator.comparing(FriendResources::standard,
        Comparator.comparing(this::preserve)
            .thenComparing(facts::isSuitTop)
            .thenComparingLong(this::water)
            .thenComparing(Comparator.comparingLong(this::points).reversed())
            .thenComparingInt(card -> card.rank().value()));
  }

  Comparator<Action> discardOrder() {
    return Comparator.comparing(FriendResources::standard,
        Comparator.comparing(this::preserve)
            .thenComparing(card -> FriendReturnReserve.protects(view, card))
            .thenComparingLong(this::points)
            .thenComparingInt(card -> card.rank().value()));
  }
}
