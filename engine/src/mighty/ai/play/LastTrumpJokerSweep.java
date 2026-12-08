package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 적의 마지막 기루만 제거하면 남은 일반 카드를 모두 이어서 이길 수 있는 선출입니다. */
final class LastTrumpJokerSweep {
  private LastTrumpJokerSweep() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    if (view.role() != Role.DECLARER
        || trump == Trump.NO_TRUMP
        || !view.trick().isEmpty()
        || view.trickNumber().isFirst()
        || view.trickNumber().isLast()
        || !view.hand().contains(Joker.INSTANCE)) return Optional.empty();

    var mighty = Rules.mighty(trump);
    var outside = facts.cards().trumps().outside();
    if (outside.size() != 1
        || view.hand().contains(mighty)
        || facts.cards().outsideCards().contains(mighty)) return Optional.empty();

    var sides = view.hand().stream()
        .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(c -> !trump.matches(c.suit())).toList();
    if (sides.isEmpty() || !sides.stream().allMatch(facts::isSuitTop)) return Optional.empty();

    var lastTrump = outside.get(0);
    var opponents = facts.locations().possibleHolders(lastTrump).stream()
        .filter(seat -> !facts.teams().isAlly(seat)).toList();
    var jokerLeads = legal.stream().filter(JokerLead.class::isInstance).toList();
    var sweep = jokerLeads.stream().map(JokerLead.class::cast)
        .filter(a -> trump.matches(a.declaredSuit())).findFirst();
    if (opponents.isEmpty() || sweep.isEmpty()) return Optional.empty();

    var usual = (JokerLead) PlaySupport.jokerLead(jokerLeads, view, facts);
    if (!trump.matches(usual.declaredSuit()) && sides.stream().map(StandardCard::suit).distinct()
        .noneMatch(suit -> {
          long ownRun = sides.stream().filter(c -> c.suit() == suit).count();
          return opponents.stream().anyMatch(seat -> {
            // 마지막 기루의 보유자에게는 사이드가 최대 손패 수보다 한 장 적습니다.
            int sideMaximum = Math.min(
                facts.locations().countRange(seat, suit).maximum(), view.hand().size() - 1);
            int afterSideLead = usual.declaredSuit() == suit ? Math.max(0, sideMaximum - 1) : sideMaximum;
            return ownRun > afterSideLead;
          });
        })) return Optional.empty();

    return legal.stream()
        .filter(a -> a.card() instanceof StandardCard c
            && trump.matches(c.suit()) && c.rank().value() > lastTrump.rank().value())
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "일반 기루로 야당의 마지막 기루를 빼고 조커와 사이드 탑을 남깁니다.", true))
        .or(() -> Optional.of(new PlayDecision(
            sweep.get(), "조커로 야당의 마지막 기루를 빼고 남은 사이드 탑을 이어서 냅니다.", true)));
  }
}
