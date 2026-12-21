package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Executes only the declarer's accepted plan. The friend never sees the private plan. */
final class NoTrumpMidTossPlay {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final StandardCard MIGHTY = Rules.mighty(NT);

  private NoTrumpMidTossPlay() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != Role.DECLARER || view.contract().trump() != NT
        || !(view.privateInfo() instanceof DeclarerInfo own) || own.lateTossMain().isEmpty()
        || !view.friendSelection().equals(new CardFriend(MIGHTY))) return Optional.empty();
    var main = own.lateTossMain().orElseThrow();
    var ace = new StandardCard(main, Rank.ACE);
    if (!view.hand().contains(ace)) return Optional.empty();
    var history = view.context().history();
    var self = view.self();

    if (!view.trick().isEmpty()) {
      // A low return can be a deliberate lead transfer even when the friend
      // is momentarily winning. Do not cover a secured point honor as if it were that signal.
      if (!(view.context().friendStatus() instanceof RevealedFriend friend)
          || !view.trick().get(0).seat().equals(friend.seat())
          || !(view.trick().get(0).action() instanceof StandardPlay returned) || returned.call()
          || facts.conditions().leadSuit() != main
          || returned.card().points() > 0 && facts.isAllyTrickSecured()) return Optional.empty();
      int call = -1;
      for (int i = 0; i < history.size(); i++) {
        var trick = history.get(i);
        if (trick.leader().equals(self) && trick.winner().equals(friend.seat())
            && trick.cards().get(0).action() instanceof StandardPlay led
            && !led.call() && led.card().suit() == main && led.card().points() == 0
            && trick.cards().stream().anyMatch(p -> p.seat().equals(friend.seat())
                && p.action().card().equals(MIGHTY))) call = i;
      }
      if (call < 0 || history.subList(call + 1, history.size()).stream().anyMatch(t -> t.winner().equals(self)))
        return Optional.empty();
      return legal.stream().filter(a -> a.card().equals(ace) && facts.winningActions().contains(a)
              && facts.isSecured(new PublicPlay(self, a)))
          .findFirst().map(a -> new PlayDecision(a, "중간 토스: 남긴 메인 탑으로 반환을 받습니다.", true));
    }
    if (history.isEmpty())
      return own.openingLead().flatMap(card -> legal.stream()
          .filter(a -> a.card().equals(card) && a instanceof StandardPlay s && !s.call()
              && facts.isSuitTop(card)).findFirst())
          .map(a -> new PlayDecision(a, "중간 토스: 먼저 사이드 윗장을 걷습니다.", true));

    if (!view.hand().contains(Joker.INSTANCE)
        || history.stream().flatMap(t -> t.cards().stream()).anyMatch(p -> p.action().card().equals(MIGHTY))
        || !(history.get(0).cards().get(0).action() instanceof StandardPlay open)
        || open.card().suit() == main) return Optional.empty();
    var side = open.card().suit();
    if (!history.stream().allMatch(t -> t.leader().equals(self) && t.winner().equals(self)
        && t.cards().get(0).action() instanceof StandardPlay s && !s.call()
        && s.card().suit() == side)) return Optional.empty();

    var low = legal.stream().filter(a -> a instanceof StandardPlay s && !s.call()
        && s.card().suit() == main && s.card().points() == 0
        && !s.card().equals(Rules.gun(NT)) && !facts.isSuitTop(s.card()))
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
    if (low.isEmpty()) return Optional.empty();

    // Give the bid suit room to run, not every ordinary winner in the hand.
    var sideTop = legal.stream().filter(a -> a instanceof StandardPlay s && !s.call()
        && s.card().suit() == side && facts.isSuitTop(s.card())
        && !facts.cards().outsideCards(side).isEmpty())
        .max(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
    if (sideTop.isPresent()) return sideTop.map(a ->
        new PlayDecision(a, "중간 토스: 공개된 분포에서 사이드 탑을 한 번 더 걷습니다.", true));
    return low.map(a -> new PlayDecision(a, "중간 토스: 메인 회수 탑을 남긴 채 프렌드를 부릅니다.", true));
  }
}
