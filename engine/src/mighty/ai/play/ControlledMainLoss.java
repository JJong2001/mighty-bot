package mighty.ai.play;

import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.game.Role;
import mighty.game.action.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** Keep an independent entry when conceding a side loser after a named honor transfer. */
final class ControlledMainLoss {
  private ControlledMainLoss() {}

  static Optional<PlayDecision> choose(View v, PlayFacts facts, List<Action> legal) {
    if (!PersonalStrategyDefaults.enabled("mighty.experimental.controlledMainEarlyLoss")
        || v.role() != Role.DECLARER || v.contract().trump() != Trump.NO_TRUMP
        || v.contract().points() != 16 || v.hand().size() < 5
        || !(v.friendSelection() instanceof CardFriend cf)
        || !(cf.card() instanceof StandardCard honor) || honor.rank().value() < Rank.QUEEN.value()
        || facts.teams().friendSeat().isEmpty()) return Optional.empty();
    var main = honor.suit();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (main == mighty.suit())
      return Optional.empty();
    var hist = v.context().history();
    var friend = facts.teams().friendSeat().orElseThrow();
    if (hist.stream().anyMatch(t -> !facts.teams().isAlly(t.winner()))
        || hist.stream().noneMatch(t -> t.leader().equals(v.self()) && t.winner().equals(friend)
            && t.cards().get(0).action() instanceof StandardPlay p && !p.call()
            && p.card().suit() == main && p.card().points() == 0
            && t.cards().stream().anyMatch(x -> x.action().card().equals(honor)))) return Optional.empty();
    var cards = v.hand().stream().filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast).filter(c -> !c.equals(mighty)).toList();
    var held = cards.stream().filter(c -> c.suit()==main).toList();
    if (held.isEmpty()) return Optional.empty();
    int high = facts.cards().outsideCards(main).stream().mapToInt(c -> c.rank().value()).max().orElse(0);
    boolean controlled = held.stream().allMatch(c -> c.rank().value() > high);
    if (!v.hand().contains(mighty) && !v.hand().contains(Joker.INSTANCE)) {
      if (!controlled || !v.trick().isEmpty() || !v.publicCardHistory().hasBeenPlayed(mighty)
          || !v.publicCardHistory().hasBeenPlayed(Joker.INSTANCE)) return Optional.empty();
      return legal.stream().filter(a -> a instanceof StandardPlay s && !s.call() && s.card().suit()==main)
          .max(Comparator.comparingInt(a -> ((StandardCard)a.card()).rank().value()))
          .map(a -> new PlayDecision(a,"Cash the controlled main while there is no special entry.",true));
    }
    var loose = cards.stream().filter(c -> c.suit()!=main && !facts.isSuitTop(c)).toList();
    if (loose.size()<2 || loose.stream().anyMatch(c -> c.points()!=0)) return Optional.empty();
    if (!v.trick().isEmpty()) {
      // Follow partner cheaply instead of covering a side loser with a special.
      var lead = v.trick().get(0);
      if (hist.stream().noneMatch(t -> t.leader().equals(v.self()) && t.winner().equals(v.self())
          && t.cards().get(0).action() instanceof StandardPlay cash && cash.card().rank()==Rank.ACE
          && cash.card().suit()==facts.conditions().leadSuit())
          || !lead.seat().equals(friend) || !(lead.action() instanceof StandardPlay p)
          || p.call() || p.card().points()!=0 || facts.conditions().jokerCalled()
          || !v.hand().contains(mighty) || !v.hand().contains(Joker.INSTANCE)
          || held.stream().noneMatch(facts::isSuitTop)
          || cards.stream().filter(c -> c.suit()==p.card().suit()).count()!=1)
        return Optional.empty();
      return legal.stream().filter(a -> a instanceof StandardPlay s && !s.call()
          && s.card().suit()==p.card().suit() && loose.contains(s.card())).findFirst()
          .map(a -> new PlayDecision(a,"Follow the side return without spending an entry.",true));
    }
    if (!controlled) {
      if (held.size()<2 || !v.hand().contains(mighty) || !v.hand().contains(Joker.INSTANCE))
        return Optional.empty();
      return legal.stream().filter(a -> a instanceof StandardPlay s && !s.call()
          && s.card().suit()==main && s.card().rank()==Rank.ACE).findFirst()
          .map(a -> new PlayDecision(a,"Cash the main ace before reassessing outside ranks.",true));
    }
    return legal.stream().filter(a -> a instanceof StandardPlay s && !s.call() && loose.contains(s.card())
        && cards.stream().filter(c -> c.suit()==s.card().suit()).count()==1).findFirst()
        .map(a -> new PlayDecision(a,"Concede a singleton while retaining an entry.",true));
  }
}
