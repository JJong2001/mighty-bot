package mighty.ai.play.declarer;

import java.util.Comparator;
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
    var covers = p.inSuit(main).stream().filter(facts.winningActions()::contains)
        .filter(a -> facts.isSecured(new PublicPlay(v.self(), a)))
        .filter(a -> !a.card().equals(mighty)).toList();
    var ordinary = covers.stream().filter(facts::isMasterLead).findFirst();
    if (ordinary.isEmpty()) return Optional.empty();

    var takeNormally = ordinary.map(a -> new PlayDecision(a,
        "프렌드의 반환을 확실한 일반 승구로 받고 마이티와 조커를 남깁니다.", true));
    if (securedPoints >= v.contract().points()) return takeNormally;
    // 마지막 자리에서 중간 승구까지 써 버리면 긴 주력의 후속 회전이 짧아진다.
    long water = held.stream().filter(c -> c.points() == 0).count();
    boolean separateEntry = java.util.Arrays.stream(Suit.values()).filter(s -> s != main)
        .anyMatch(s -> held(p, s).stream().anyMatch(facts::isSuitTop));
    if (facts.remainingSeats().isEmpty() && separateEntry && water >= 3
        && covers.stream().anyMatch(a -> !facts.isMasterLead(a)
            && facts.cards().outsideCards(main).stream().filter(c -> !c.equals(mighty)
                && c.rank().value() > ((StandardCard) a.card()).rank().value()).count() > 1)
        && facts.cards().outsideCards(main).stream()
            .anyMatch(c -> c.points() > 0 && !c.equals(mighty))) {
      return mightyAction.map(a -> new PlayDecision(a,
          "다른 문양의 회수 탑이 있어 마이티로 받고 긴 문양의 회전을 남깁니다.",
          true, PlayDecision.Purpose.MIGHTY_MAIN_DEVELOPMENT));
    }
    // A lone water card in another suit can still hand away the lead and
    // expose several points. It need not be a long suit or a point card.
    // Spend the only reactive control on development only when the rest
    // of our holding is already guaranteed without it.
    for (var suit : Suit.values()) {
      if (suit != main && held(p, suit).stream().anyMatch(c -> !facts.isSuitTop(c)))
        return takeNormally;
    }

    // If a card can win because the remaining seats cannot overtake, but
    // would not win as a lead, use that cheaper entry and retain the master.
    // This is not the case when an opponent's higher card forces the master out.
    var cheaper = covers.stream().filter(a -> !facts.isMasterLead(a))
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
    if (cheaper.isPresent()) return cheaper.map(a -> new PlayDecision(a,
        "지금은 낮은 일반 카드로도 확정 승구를 얻어, 주력 탑과 마이티를 모두 남깁니다.", true));

    // The retained top must actually bridge a gap below it. A ready main can
    // receive the return with its ordinary winner and save both special cards.
    var outsiders = facts.cards().outsideCards(main).stream().filter(c -> !c.equals(mighty))
        .filter(c -> facts.locations().possibleHolders(c).stream().anyMatch(s -> !facts.teams().isAlly(s)))
        .toList();
    long blocked = held.stream().filter(c -> outsiders.stream()
        .anyMatch(o -> o.rank().value() > c.rank().value())).count();
    if (blocked < 2 || blocked >= held.size()) return takeNormally;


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
