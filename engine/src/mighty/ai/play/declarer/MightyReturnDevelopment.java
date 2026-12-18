package mighty.ai.play.declarer;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import mighty.ai.play.PlayDecision;
import mighty.game.action.StandardPlay;
import mighty.game.rule.Rules;
import mighty.game.observation.DeclarerInfo;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Values Mighty as a useful entry, but not when the same control is needed elsewhere. */
final class MightyReturnDevelopment {
  private MightyReturnDevelopment() {}

  static Optional<PlayDecision> choose(DeclarerPosition p) {
    var v = p.view();
    var facts = p.facts();
    if (v.contract().trump() != Trump.NO_TRUMP || v.trick().isEmpty()
        || !v.hand().contains(Joker.INSTANCE)
        || !(v.trick().get(0).action() instanceof StandardPlay lead) || lead.call()
        || facts.teams().friendSeat().filter(v.trick().get(0).seat()::equals).isEmpty()
        || facts.isAllyTrickSecured()) return Optional.empty();
    int securedPoints = ((DeclarerInfo) v.privateInfo()).discardedCards().stream()
        .mapToInt(c -> c.points()).sum()
        + v.context().history().stream().filter(t -> facts.teams().isAlly(t.winner()))
            .mapToInt(t -> t.points()).sum();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var mightyAction = facts.winningActions().stream().filter(a -> a.card().equals(mighty)).findFirst();
    if (mightyAction.isEmpty()) return Optional.empty();

    Suit main = lead.card().suit();
    List<StandardCard> held = held(p, main);
    if (held.size() < 3) return Optional.empty();
    var ordinary = p.inSuit(main).stream().filter(facts.winningActions()::contains)
        .filter(a -> facts.isSecured(new PublicPlay(v.self(), a)))
        .filter(a -> !a.card().equals(mighty) && facts.isSuitTop(a.card()))
        .findFirst();
    if (ordinary.isEmpty()) return Optional.empty();

    var takeNormally = ordinary.map(a -> new PlayDecision(a,
        "프렌드의 반환을 확실한 일반 승구로 받고 마이티와 조커를 남깁니다.", true));
    if (securedPoints >= v.contract().points()) return takeNormally;
    // Another long suit competes only when it still actually needs control.
    if (Arrays.stream(Suit.values()).filter(s -> s != main).anyMatch(s -> {
      var side = held(p, s);
      return side.size() >= held.size() && side.stream().anyMatch(c -> !facts.isSuitTop(c));
    })) return takeNormally;

    // The retained top must actually bridge a gap below it. A ready main can
    // receive the return with its ordinary winner and save both special cards.
    var outsiders = facts.cards().outsideCards(main).stream().filter(c -> !c.equals(mighty))
        .filter(c -> facts.locations().possibleHolders(c).stream().anyMatch(s -> !facts.teams().isAlly(s)))
        .toList();
    long blocked = held.stream().filter(c -> outsiders.stream()
        .anyMatch(o -> o.rank().value() > c.rank().value())).count();
    if (blocked < 2 || blocked >= held.size()) return takeNormally;

    // A long blocked side (including the ordinary spades under Mighty), or
    // two exposed point honors on the side, can still need Mighty as insurance.
    int exposedSidePoints = 0;
    for (var suit : Suit.values()) {
      if (suit == main) continue;
      var side = held(p, suit);
      if (side.size() >= 3 && side.stream().noneMatch(facts::isSuitTop)) return takeNormally;
      exposedSidePoints += side.stream().filter(c -> c.points() > 0 && !facts.isSuitTop(c)).count();
    }
    if (exposedSidePoints >= 2) return takeNormally;
    return mightyAction.map(a -> new PlayDecision(a,
        "프렌드가 되돌린 유일한 주력이 아직 막혀 있어서 마이티로 선을 받고, 주력 탑과 조커는 소거에 남깁니다.",
        true, PlayDecision.Purpose.MIGHTY_MAIN_DEVELOPMENT));
  }

  private static List<StandardCard> held(DeclarerPosition p, Suit suit) {
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    return p.view().hand().stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(c -> c.suit() == suit && !c.equals(mighty)).toList();
  }
}
