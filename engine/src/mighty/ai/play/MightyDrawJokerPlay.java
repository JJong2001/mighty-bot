package mighty.ai.play;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.planning.MightyDrawJokerPlan;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

final class MightyDrawJokerPlay {
  private MightyDrawJokerPlay() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (!view.contract().equals(MightyDrawJokerPlan.CONTRACT)
        || !view.friendSelection().equals(new CardFriend(Joker.INSTANCE))) return Optional.empty();
    if (view.role() == Role.DECLARER) return declarer(view, facts, legal);
    if (view.role() == Role.FRIEND) return friend(view, facts, legal);
    return Optional.empty();
  }

  private static Optional<PlayDecision> declarer(View view, PlayFacts facts, List<Action> legal) {
    if (!(view.privateInfo() instanceof DeclarerInfo info)) return Optional.empty();
    var original = new ArrayList<Card>(view.hand());
    var history = view.context().history();
    history.forEach(t -> t.cards().stream().filter(p -> p.seat().equals(view.self()))
        .map(p -> p.action().card()).forEach(original::add));
    var opening = MightyDrawJokerPlan.opening(original, info.discardedCards());
    if (opening.isEmpty() || view.played().contains(Joker.INSTANCE)) return Optional.empty();
    if (view.trick().isEmpty()) {
      if (history.isEmpty()) return legal.stream()
          .filter(a -> a instanceof StandardPlay p && !p.call() && opening.get().equals(p.card()))
          .map(a -> new PlayDecision(a, "스페이드 상위로 마이티를 빼고 조커 프렌드가 선을 회수할 수순을 엽니다.", true))
          .findFirst();
      if (!spadePrefix(view, history.size(), false)) return Optional.empty();
      return legal.stream().filter(a -> a instanceof StandardPlay p && !p.call()
              && p.card().suit() == Suit.SPADE && facts.isSuitTop(p.card()))
          .max(Comparator.comparingInt(MightyDrawJokerPlay::rank))
          .map(a -> new PlayDecision(a, "스페이드 상위를 이어 내며 마이티를 압박합니다.", true));
    }
    if (!spadePrefix(view, history.size(), true) || facts.isAllyTrickSecured()
        || facts.conditions().jokerCalled() || view.trickNumber().isLast()
        || view.trick().stream().anyMatch(p -> p.action().card().equals(Joker.INSTANCE))) return Optional.empty();
    var led = facts.conditions().leadSuit();
    var gun = Rules.gun(Trump.NO_TRUMP);
    return legal.stream().filter(a -> a instanceof StandardPlay p && !p.call()
            && p.card().suit() != led && !p.card().equals(gun) && recoveryTops(view, facts, a) > 0)
        .min(Comparator.comparingInt((Action a) -> -recoveryTops(view, facts, a))
            .thenComparingInt(a -> a.card().points()).thenComparingInt(MightyDrawJokerPlay::rank)
            .thenComparing(a -> a.card().toCode()))
        .map(a -> new PlayDecision(a, "받아서 먹을 탑카를 남기고, 돌려받을 문양을 보여줍니다.", true));
  }

  private static int recoveryTops(View view, PlayFacts facts, Action signal) {
    var suit = ((StandardCard) signal.card()).suit();
    return (int) view.hand().stream().filter(c -> c instanceof StandardCard s && s.suit() == suit)
        .filter(c -> !c.equals(signal.card()) && facts.isSuitTop(c)).count();
  }

  private static Optional<PlayDecision> friend(View view, PlayFacts facts, List<Action> legal) {
    var history = view.context().history();
    int n = history.size();
    if (view.trick().isEmpty()) {
      if (!spadePrefix(view, n - 1, true)) return Optional.empty();
      var entry = history.get(n - 1);
      if (!entry.winner().equals(view.self()) || entry.cards().stream().noneMatch(p ->
          p.seat().equals(view.self()) && p.action().card().equals(Joker.INSTANCE))) return Optional.empty();
      var led = Rules.conditionsFor(Trump.NO_TRUMP, entry.number(), entry.cards().get(0).action()).leadSuit();
      return returnSuit(view, entry.cards(), led).flatMap(suit -> legal.stream()
          .filter(a -> a instanceof StandardPlay p && !p.call() && p.card().suit() == suit)
          .max(Comparator.comparingInt(MightyDrawJokerPlay::rank)))
          .map(a -> new PlayDecision(a, "조커로 먹은 구에 주공이 버린 문양을 돌려줍니다.", true));
    }
    if (!view.hand().contains(Joker.INSTANCE) || !spadePrefix(view, n, true)
        || facts.isAllyTrickSecured() || view.trickNumber().isLast()
        || facts.conditions().jokerCalled()) return Optional.empty();
    var request = returnSuit(view, view.trick(), facts.conditions().leadSuit());
    if (request.isEmpty() || view.hand().stream().noneMatch(c ->
        c instanceof StandardCard s && s.suit() == request.get())) return Optional.empty();
    return facts.winningActions().stream().filter(legal::contains)
        .filter(a -> a.card().equals(Joker.INSTANCE))
        .map(a -> new PlayDecision(a, "주공이 원하는 문양을 돌려줄 수 있으므로 조커로 선을 가져옵니다.", true))
        .findFirst();
  }

  private static Optional<Suit> returnSuit(View view, List<PublicPlay> cards, Suit lead) {
    return cards.stream().filter(p -> p.seat().equals(view.context().declarer()))
        .map(p -> p.action().card()).filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(c -> c.suit() != lead && !c.equals(Rules.gun(Trump.NO_TRUMP)))
        .map(StandardCard::suit).findFirst();
  }

  private static boolean spadePrefix(View view, int length, boolean captured) {
    if (length < 1) return false;
    var declarer = view.context().declarer();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    int previous = 14;
    for (int i = 0; i < length; i++) {
      var trick = view.context().history().get(i);
      if (!trick.leader().equals(declarer) || !(trick.cards().get(0).action() instanceof StandardPlay lead)
          || lead.call() || lead.card().suit() != Suit.SPADE
          || (i == 0 && lead.card().rank() != Rank.KING)
          || lead.card().rank().value() >= previous) return false;
      previous = lead.card().rank().value();
      if (captured && i == length - 1) {
        if (trick.winner().equals(declarer) || trick.cards().stream().noneMatch(p ->
            p.seat().equals(trick.winner()) && p.action().card().equals(mighty))) return false;
      } else if (!trick.winner().equals(declarer)) return false;
    }
    return true;
  }

  private static int rank(Action a) {
    return ((StandardCard) a.card()).rank().value();
  }
}