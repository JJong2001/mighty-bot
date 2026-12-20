package mighty.ai.play;

import static mighty.ai.planning.MightyDrawPlan.MIGHTY;
import static mighty.ai.planning.MightyDrawPlan.PRIMARY;

import java.util.*;
import mighty.ai.planning.MightyDrawPlan;
import mighty.game.Role;
import mighty.game.action.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.*;
import mighty.game.trick.*;
import mighty.model.*;

/**
 * 삽으로 마이티를 끌어낸 직후 한 구에서만 조커프의 회수 신호를 해석한다.
 */
final class MightyDrawPlay {

  private MightyDrawPlay() {
  }

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (view.contract().trump() != Trump.NO_TRUMP
        || !view.friendSelection().equals(new CardFriend(Joker.INSTANCE))
        || (view.role() != Role.DECLARER && view.role() != Role.FRIEND)) {
      return Optional.empty();
    }
    var history = view.context().history();
    var declarer = view.context().declarer();
    if (view.role() == Role.FRIEND) {
      // 낮은 삽의 승리와 후속 선출은 공개 기록만으로 확인한다.
      var opening = history.isEmpty() ? view.trick() : history.get(0).cards();
      if (opening.isEmpty() || !opening.get(0).seat().equals(declarer)
          || !pressure(opening.get(0))) {
        return Optional.empty();
      }
      var first = (StandardCard) opening.get(0).action().card();
      if (first.rank() != Rank.KING && (first.points() > 0 || history.isEmpty())) {
        return Optional.empty();
      }
    }
    int draw = 0;
    for (var trick : history) {
      if (!trick.leader().equals(declarer) || !pressure(trick.cards().get(0))) {
        break;
      }
      draw++;
      if (!trick.winner().equals(declarer)) {
        break;
      }
    }
    var last = draw == 0 ? null : history.get(draw - 1);
    boolean took =
        last != null && last.cards().stream().anyMatch(p -> p.action().card().equals(MIGHTY)
            && !p.seat().equals(declarer));
    if (!took && draw != history.size()) {
      return Optional.empty();
    }

    if (view.role() == Role.DECLARER) {
      if (draw != history.size()) {
        return Optional.empty();
      }
      var initial = new ArrayList<>(view.hand());
      history.forEach(t -> initial.add(t.cards().get(0).action().card()));
      var info = (DeclarerInfo) view.privateInfo();
      if (history.isEmpty() && info.openingLead().isPresent()) {
        return Optional.empty();
      }
      var path = MightyDrawPlan.find(initial, info.discardedCards())
          .filter(p -> p.allows(view.contract()));
      if (path.isEmpty()) {
        return Optional.empty();
      }
      if (!took && view.trick().isEmpty() && draw < path.get().run().size()) {
        var order = draw > 0 && history.get(0).cards().get(0).action().card()
            .equals(path.get().run().get(0))
            ? path.get().run() : path.get().leads();
        for (int i = 0; i < draw; i++) {
          if (!history.get(i).cards().get(0).action().card().equals(order.get(i))) {
            return Optional.empty();
          }
        }
        var next = order.get(draw);
        return use(legal, next, "독립 회수 문양을 남기고 삽 상위로 마이티를 유도합니다.");
      }
      if (took && !view.trick().isEmpty() && !facts.conditions().jokerCalled()) {
        var ace = new StandardCard(facts.conditions().leadSuit(), Rank.ACE);
        if (view.hand().contains(ace) && !facts.allyWinning()) {
          return use(legal, ace, "마이티 이후 사이드 A로 직접 선을 회수합니다.");
        }
        boolean supported = facts.allyWinning() || facts.remainingSeats().stream()
            .anyMatch(facts.locations().possibleHolders(Joker.INSTANCE)::contains);
        if (supported) {
          for (var signal : path.get().signals()) {
            if (signal.suit() == facts.conditions().leadSuit()) {
              continue;
            }
            var choice = use(legal, signal, "A가 있는 문양의 물패로 조커프에게 반환을 요청합니다.");
            if (choice.isPresent()) {
              return choice;
            }
          }
        }
      }
      return Optional.empty();
    }

    // 프렌드는 주공의 손패나 준비 계획을 받지 않는다.
    if (!took && draw > 0 && !view.trick().isEmpty() && view.trick().get(0).seat().equals(declarer)
        && pressure(view.trick().get(0)) && facts.currentWinner().orElseThrow().seat()
        .equals(declarer)
        && view.hand().contains(Joker.INSTANCE) && !view.hand().contains(MIGHTY)) {
      var previous = (StandardCard) last.cards().get(0).action().card();
      var next = (StandardCard) view.trick().get(0).action().card();
      if (previous.points() == 0 && next.rank().value() > previous.rank().value()) {
        var ordinary = PlaySupport.ordinary(legal, view);
        if (!ordinary.isEmpty()) {
          return FollowStrategy.protectAlly(view, facts, ordinary)
              .or(() -> Optional.of(new PlayDecision(PlaySupport.cheapest(ordinary, view),
                  "이미 이긴 삽보다 높은 선출이므로 조커를 보존합니다.", true)));
        }
      }
    }
    if (!took && !view.trick().isEmpty() && view.trick().get(0).seat().equals(declarer)
        && pressure(view.trick().get(0)) && view.hand().contains(Joker.INSTANCE)
        && view.hand().contains(MIGHTY) && legal.stream()
        .anyMatch(a -> a.card() instanceof StandardCard c
            && c.suit() == PRIMARY && !c.equals(MIGHTY))) {
      return use(legal, MIGHTY, "마이티로 먼저 받고 삽 반환으로 조커 보유를 알립니다.");
    }
    if (!took || history.size() > draw + 1) {
      return Optional.empty();
    }
    if (last.winner().equals(view.self()) && history.size() == draw && view.trick().isEmpty()) {
      return send(legal, PRIMARY);
    }
    if (history.size() == draw && !view.trick().isEmpty() && view.hand().contains(Joker.INSTANCE)
        && !facts.conditions().jokerCalled() && view.trick().get(0).seat().equals(last.winner())) {
      var winner = facts.currentWinner().orElseThrow();
      if (winner.seat().equals(declarer) && facts.isSecured(winner)) {
        var ordinary = PlaySupport.ordinary(legal, view);
        if (!ordinary.isEmpty()) {
          return FollowStrategy.protectAlly(view, facts, ordinary);
        }
        return Optional.empty();
      }
      return use(legal, Joker.INSTANCE, "마이티를 뺀 직후 조커로 받아 주공의 반환 신호를 확인합니다.");
    }
    if (history.size() != draw + 1 || !view.trick().isEmpty()) {
      return Optional.empty();
    }
    var recovery = history.get(draw);
    if (!recovery.leader().equals(last.winner()) || !recovery.winner().equals(view.self())
        || !(recovery.cards().get(0).action() instanceof StandardPlay lead) || lead.call()
        || recovery.cards().stream()
        .noneMatch(p -> p.seat().equals(view.self()) && p.action() instanceof JokerFollow)) {
      return Optional.empty();
    }
    if (recovery.cards().stream().takeWhile(p -> !p.seat().equals(view.self()))
        .noneMatch(p -> p.seat().equals(declarer))) {
      // 이미 조커를 낸 뒤에 받은 신호는 낮은 카드로 돌려준다.
      return recovery.cards().stream().filter(p -> p.seat().equals(declarer))
          .map(p -> p.action().card()).filter(StandardCard.class::isInstance)
          .map(StandardCard.class::cast)
          .filter(c -> c.points() == 0 && c.suit() != lead.card().suit() && c.suit() != PRIMARY)
          .findFirst().flatMap(c -> send(legal, c.suit()));
    }
    return recovery.cards().stream().filter(p -> p.seat().equals(declarer))
        .map(p -> p.action().card()).filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast)
        .filter(c -> c.points() == 0 && c.suit() != lead.card().suit() && c.suit() != PRIMARY)
        .findFirst().flatMap(c -> legal.stream()
            .filter(a -> a instanceof StandardPlay p && !p.call() && p.card().suit() == c.suit())
            .max(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
            .map(a -> new PlayDecision(a, "주공이 자유롭게 버린 요청 문양을 위에서 반환합니다.", true)));
  }

  private static boolean pressure(PublicPlay play) {
    return play.action() instanceof StandardPlay p && p.card().suit() == PRIMARY
        && !p.card().equals(MIGHTY);
  }

  private static Optional<PlayDecision> send(List<Action> legal, Suit suit) {
    return legal.stream()
        .filter(a -> a instanceof StandardPlay p && !p.call() && p.card().suit() == suit)
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "마이티 소진 후 공개된 회수 문양을 반환합니다.", true));
  }

  private static Optional<PlayDecision> use(List<Action> legal, Card card, String reason) {
    return legal.stream().filter(a -> a.card().equals(card))
        .filter(a -> !(a instanceof StandardPlay p) || !p.call())
        .findFirst().map(a -> new PlayDecision(a, reason, true));
  }
}
