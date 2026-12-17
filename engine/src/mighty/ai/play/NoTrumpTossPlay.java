package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.*;

/** Late NT transfer: cash the declarer's run first, then let the friend keep the lead. */
final class NoTrumpTossPlay {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final StandardCard MIGHTY = Rules.mighty(NT);

  private NoTrumpTossPlay() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (view.contract().trump() != NT || view.contract().points() < 15
        || !(view.friendSelection() instanceof CardFriend friend)
        || !(friend.card() instanceof StandardCard ace) || ace.rank() != Rank.ACE
        || ace.equals(MIGHTY) || view.context().history().isEmpty()) return Optional.empty();
    var history = view.context().history();
    var declarer = view.context().declarer();
    var first = history.get(0);
    if (!wonOwn(first, declarer) || !(first.cards().get(0).action() instanceof StandardPlay open)
        || open.card().equals(MIGHTY) || open.card().suit() == ace.suit()) return Optional.empty();
    var primary = open.card().suit();

    if (view.role() == Role.DECLARER && view.trick().isEmpty()
        && view.privateInfo() instanceof DeclarerInfo own
        && own.lateTossMain().filter(primary::equals).isPresent()
        && publicRun(history, declarer, primary)) {
      // The private plan lasts beyond the opening. Keep the
      // special controls in reserve while its actual ordinary tops can run.
      var main = bestTop(legal, facts, primary);
      if (main.isPresent())
        return decision(main.get(), "노기루 토스: 주공 메인 탑을 먼저 다 걷습니다.");
      if (view.hand().stream().anyMatch(c ->
          c instanceof StandardCard s && s.suit() == primary && !s.equals(MIGHTY)))
        return Optional.empty(); // An unestablished card in the main is not a toss.
      if (view.hand().contains(Joker.INSTANCE)) {
        var controlled = legal.stream().filter(a -> a instanceof JokerLead j
            && j.declaredSuit() == primary && !view.trickNumber().isLast()).findFirst();
        if (controlled.isPresent() && (hasSpent(history, MIGHTY) || view.hand().contains(MIGHTY)))
          return decision(controlled.get(), "노기루 토스: 남은 조커 승구를 먼저 씁니다.");
      }
      var mighty = legal.stream().filter(a -> a.card().equals(MIGHTY)).findFirst();
      if (mighty.isPresent()) return decision(mighty.get(), "노기루 토스: 남은 마이티 승구를 먼저 씁니다.");
      if (!readyToTransfer(history, declarer, primary)
          || history.stream().flatMap(t -> t.cards().stream()).anyMatch(p -> p.action().card().equals(ace))
          || legal.stream().anyMatch(a -> a instanceof StandardPlay s
              && !s.call() && facts.isSuitTop(s.card()))) return Optional.empty();
      return legal.stream().filter(a -> a instanceof StandardPlay low && !low.call()
          && low.card().suit() == ace.suit() && low.card().points() == 0
          && !low.card().equals(Rules.gun(NT)))
          .min(Comparator.comparingInt(a -> ((StandardCard)a.card()).rank().value()))
          .map(a -> new PlayDecision(a, "노기루 토스: 메인과 회수 수단을 다 썼으므로 프렌드에게 선을 넘깁니다.", true));
    }

    if (view.role() != Role.FRIEND) return Optional.empty();
    if (!view.trick().isEmpty()) {
      var lead = view.trick().get(0);
      if (!looksLikeHandoff(lead, declarer, ace) || !readyToTransfer(history, declarer, primary))
        return Optional.empty();
      // The partner recognises only the public run and the lead toward its Ace.
      return legal.stream().filter(a -> a.card().equals(ace) && facts.winningActions().contains(a)
          && facts.isSecured(new PublicPlay(view.self(), a))).findFirst()
          .map(a -> new PlayDecision(a, "노기루 토스: 주공에게서 선을 받아 내 승구를 이어갑니다.", true));
    }
    int i = history.size() - 1;
    while (i >= 0 && wonOwn(history.get(i), view.self())) i--;
    if (i < 0) return Optional.empty();
    var handoff = history.get(i);
    if (!looksLikeHandoff(handoff.cards().get(0), declarer, ace)
        || !handoff.winner().equals(view.self())
        || handoff.cards().stream().noneMatch(p -> p.seat().equals(view.self()) && p.action().card().equals(ace))
        || !readyToTransfer(history.subList(0,i), declarer, primary)) return Optional.empty();
    // No automatic return of the declarer's former main. Continue the
    // inferred suit when it is still established; take other real tops if not.
    return bestTop(legal, facts, ace.suit()).or(() -> legal.stream()
        .filter(a -> a instanceof StandardPlay top && !top.call() && facts.isSuitTop(top.card()))
        .max(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value())))
        .map(a -> new PlayDecision(a, "노기루 토스: 주공에게 반환하지 않고 내 탑을 잇습니다.", true));
  }

  private static Optional<Action> bestTop(List<Action> legal, PlayFacts facts, Suit suit) {
    return legal.stream().filter(a -> a instanceof StandardPlay top && !top.call()
        && top.card().suit() == suit && !top.card().equals(MIGHTY) && facts.isSuitTop(top.card()))
        .max(Comparator.comparingInt(a -> ((StandardCard)a.card()).rank().value()));
  }

  private static Optional<PlayDecision> decision(Action action, String reason) {
    return Optional.of(new PlayDecision(action, reason, true));
  }

  private static boolean wonOwn(PublicTrick t, mighty.game.Seat seat) {
    return t.leader().equals(seat) && t.winner().equals(seat);
  }

  private static boolean hasSpent(List<PublicTrick> history, Card card) {
    return history.stream().flatMap(t -> t.cards().stream()).anyMatch(p -> p.action().card().equals(card));
  }

  private static boolean publicRun(List<PublicTrick> history, mighty.game.Seat declarer, Suit suit) {
    return history.stream().allMatch(t -> wonOwn(t, declarer) && (
        t.cards().get(0).action() instanceof StandardPlay lead && !lead.call()
            && (lead.card().equals(MIGHTY) || lead.card().suit() == suit)
        || t.cards().get(0).action() instanceof JokerLead j && j.declaredSuit() == suit));
  }

  private static boolean readyToTransfer(List<PublicTrick> history, mighty.game.Seat declarer, Suit suit) {
    return history.size() >= 5 && publicRun(history, declarer, suit)
        && hasSpent(history, MIGHTY) && hasSpent(history, Joker.INSTANCE)
        && history.stream().filter(t -> t.cards().get(0).action() instanceof StandardPlay lead
            && !lead.card().equals(MIGHTY) && lead.card().suit() == suit).count() >= 3;
  }

  private static boolean looksLikeHandoff(PublicPlay play, mighty.game.Seat declarer, StandardCard ace) {
    return play.seat().equals(declarer) && play.action() instanceof StandardPlay low
        && !low.call() && low.card().suit() == ace.suit() && low.card().points() == 0
        && !low.card().equals(Rules.gun(NT));
  }
}
