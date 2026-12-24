package mighty.ai.play.declarer;

import java.util.Optional;
import java.util.Set;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** 노기루 주공의 선 양보 실험. 상대가 탑 문양을 돌려준다는 가정은 하지 않는다. */
final class NoTrumpLossTiming {
  private NoTrumpLossTiming() {}

  // 현재 구를 양보하면 회수는 빨라도 다음 구, 다시 양보한 뒤에는 세 구 뒤다.
  // 총이 살아 있으면 마이티가 조커를 보호하는 역할과 두 번째 회수를 겸하지 않는다.
  static int independentReturns(View view, PlayFacts facts, Set<Card> committed) {
    int trick = view.trickNumber().value();
    if (trick >= 10 || view.contract().trump() != Trump.NO_TRUMP) return 0;
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    boolean ownMighty = view.hand().contains(mighty) && !committed.contains(mighty);
    boolean joker = trick < 9 && view.hand().contains(Joker.INSTANCE)
        && !committed.contains(Joker.INSTANCE) && !facts.cards().outsideCards().contains(mighty);
    var gun = Rules.gun(Trump.NO_TRUMP);
    boolean canCall = facts.cards().outsideCards().contains(gun)
        && facts.locations().possibleHolders(gun).stream().anyMatch(s -> !facts.teams().isAlly(s));
    if (!joker || canCall) return ownMighty ? 1 : 0;
    // 조커로 먼저 회수하고 마이티는 마지막 구에도 쓸 수 있다.
    return ownMighty && trick <= 7 ? 2 : 1;
  }

  /** 주력을 정리한 뒤 독립 회수가 없으면 마지막 물패보다 확정 승구를 먼저 쓴다. */
  static Optional<PlayDecision> cashBeforeLastWater(DeclarerPosition position, PlayDecision planned) {
    var view = position.view();
    if (view.contract().trump() != Trump.NO_TRUMP || !view.trick().isEmpty()
        || !(view.context().friendStatus() instanceof RevealedFriend)
        || view.hand().size() < 2 || planned.action().card().points() > 0) return Optional.empty();
    var facts = position.facts();
    if (facts.isMasterLead(planned.action())) return Optional.empty();
    var ordinary = position.ordinary();
    // 조커 기한과 특수카드 운영은 해당 정책에서 처리한다.
    if (ordinary.size() != view.hand().size()) return Optional.empty();
    var loose = ordinary.stream().filter(a -> !facts.isMasterLead(a)).toList();
    if (loose.size() != 1 || !loose.contains(planned.action())
        || independentReturns(view, facts, Set.of(loose.get(0).card())) != 0) return Optional.empty();
    return ordinary.stream().filter(facts::isMasterLead)
        .findFirst()
        .map(a -> new PlayDecision(a,
            "독립 회수가 없어 확정 승구를 먼저 쓰고 유일한 물패는 마지막에 남깁니다.", true));
  }

  static Optional<PlayDecision> beforeReveal(DeclarerPosition position) {
    var view = position.view();
    var facts = position.facts();
    if (!(view.context().friendStatus() instanceof RevealedFriend)
        || view.trickNumber().value() >= 8 || new DeclarerPlan(position).lossAllowance() < 3
        || !view.hand().contains(Joker.INSTANCE)) return Optional.empty();
    var ordinary = position.ordinary();
    var losers = ordinary.stream().filter(a -> !facts.isMasterLead(a)).toList();
    if (losers.size() != 1 || !(losers.get(0).card() instanceof StandardCard water)
        || water.points() != 0 || water.equals(Rules.gun(Trump.NO_TRUMP))) return Optional.empty();
    var main = position.primarySuit();
    if (water.suit() == main || position.inSuit(main).size() < 2
        || facts.cards().outsideCards(water.suit()).stream().filter(c -> c.points() == 0).count() < 3
        || independentReturns(view, facts, Set.of(water)) == 0) return Optional.empty();
    long shown = view.context().history().stream()
        .filter(t -> t.leader().equals(view.self()) && t.winner().equals(view.self()))
        .filter(t -> t.cards().get(0).action().card() instanceof StandardCard c
            && c.suit() == main && !c.equals(Rules.mighty(Trump.NO_TRUMP))).count();
    if (shown >= 2) return Optional.empty();
    return Optional.of(new PlayDecision(losers.get(0),
        "주력 연속 선출 전 유일한 물패를 내고, 상대의 반환 없이 특수카드로 회수합니다.", true));
  }
}
