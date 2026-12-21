package mighty.ai.play;

import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** D08-R-M01: a safe Ace is also a full round of suit development on lead. */
final class NoTrumpMightyRotation {
  static final String OPTION = "mighty.experimental.declarerMightyRotation";

  private NoTrumpMightyRotation() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    if (!Boolean.getBoolean(OPTION) || view.role() != Role.DECLARER
        || view.contract().trump() != Trump.NO_TRUMP || view.trick().isEmpty()
        || view.context().history().isEmpty() || view.hand().size() < 4
        || !view.hand().contains(Joker.INSTANCE) || facts.conditions().jokerCalled()) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!view.hand().contains(mighty)) return Optional.empty();

    // Evidence of a planned entry followed by a same-suit return, not just being
    // able to win an opponent lead or a friend cashing a different side.
    var leader = view.trick().get(0);
    var previous = view.context().history().get(view.context().history().size()-1);
    if (!facts.teams().isAlly(leader.seat()) || !previous.winner().equals(leader.seat())
        || !previous.leader().equals(view.self())
        || !(previous.cards().get(0).action() instanceof StandardPlay entry)
        || !(leader.action() instanceof StandardPlay returned)
        || entry.call() || returned.call() || entry.card().points() != 0
        || entry.card().suit() != returned.card().suit()
        || facts.isAllyTrickSecured()) return Optional.empty();

    var suit = returned.card().suit();
    var main = SuitDevelopment.analyze(view, facts, suit).held();
    if (main.size() < 3 || main.get(0).rank() != Rank.ACE
        || main.get(1).rank().value() >= Rank.KING.value()) return Optional.empty();
    // The extra rotation is worth most in a clear running-suit project, not
    // in a second short suit competing with a stronger main.
    for (Suit side : Suit.values()) {
      if (side != suit && SuitDevelopment.analyze(view, facts, side).held().size() >= main.size())
        return Optional.empty();
    }
    var ace = main.get(0);
    boolean canWinOrdinary = legal.stream()
        .filter(a -> a instanceof StandardPlay p && p.card().equals(ace) && !p.call())
        .anyMatch(a -> facts.winningActions().contains(a) && facts.isSecured(new PublicPlay(view.self(),a)));
    if (!canWinOrdinary) return Optional.empty();
    var blockers = facts.cards().outsideCards(suit).stream()
        .filter(c -> c.rank().value() > main.get(1).rank().value()
            && facts.locations().possibleHolders(c).stream().anyMatch(s -> !facts.teams().isAlly(s)))
        .toList();
    // No live K means this very conservative rule has no reason to swap. Nor
    // does it claim two further rotations can rescue an arbitrarily weak tail.
    if (blockers.size() > 2 || blockers.stream().noneMatch(c -> c.rank() == Rank.KING))
      return Optional.empty();
    // An independent side-master makes the lost portable recovery less costly.
    boolean sideEntry = view.hand().stream()
        .anyMatch(c -> c instanceof StandardCard ordinary && !c.equals(mighty)
            && ordinary.suit() != suit && facts.isSuitTop(ordinary));
    if (!sideEntry) return Optional.empty();

    // The ace and Joker lead create distinct rounds of forced follow. They do
    // not make promotion certain: a blocker can survive if covered by length.
    return legal.stream().filter(a -> a.card().equals(mighty))
        .filter(facts.winningActions()::contains)
        .filter(a -> facts.isSecured(new PublicPlay(view.self(),a)))
        .findFirst().map(a -> new PlayDecision(a,
            "D08-R-M01: 마이티로 반환을 회수하고 A를 남겨 메인 문양을 한 번 더 돌립니다.", true));
  }
}
