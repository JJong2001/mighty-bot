package mighty.ai.play.friend;

import java.util.List;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RoleStrategy;
import mighty.game.action.Action;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Trump;

/**
 * 프렌드의 선은 반환, 후수는 주공 요청과 승리 지원을 책임집니다.
 */
public final class FriendStrategy implements RoleStrategy {

  public static java.util.Optional<PlayDecision> unblock(
      View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != mighty.game.Role.FRIEND || view.trick().isEmpty())
      return java.util.Optional.empty();
    return FriendFollowStrategy.unblockDeclarer(view, facts, legal);
  }

  /**
   * 조커 선언을 포함한 공통 선출 경로에서도 반환 중단을 유지합니다.
   */
  public static List<Action> leadCandidates(View view, PlayFacts facts, List<Action> legal) {
    if (view.contract().trump() == Trump.NO_TRUMP) {
      return legal;
    }
    var candidates = returnCandidates(view, facts, legal);
    // 반환을 고른 뒤 조커나 점수 확보 비교에서 마공이 다시 들어오지 않게 한다.
    var safe = candidates.stream()
        .filter(action -> !FriendReturnSafety.risksMightyAttack(
            Rules.conditionsFor(view.contract().trump(), view.trickNumber(), action).leadSuit(),
            view, facts))
        .toList();
    return safe.isEmpty() ? candidates : safe;
  }

  private static List<Action> returnCandidates(View view, PlayFacts facts, List<Action> legal) {
    if (FriendReturnPlan.trumpReturn(view, facts).continues()) {
      return protectTenOnReturn(view, facts, legal);
    }
    var sides = legal.stream()
        .filter(action -> !view.contract().trump().matches(
            Rules.conditionsFor(view.contract().trump(), view.trickNumber(), action).leadSuit()))
        .toList();
    return sides.isEmpty() ? legal : sides;
  }

  // An early declarer may have to cover our point before the joker acts.
  // Keep all other leads available, including the normal high trump return.
  private static List<Action> protectTenOnReturn(View view, PlayFacts facts, List<Action> legal) {
    if (view.trickNumber().value() != 2 || view.hand().contains(Joker.INSTANCE)
        || view.publicCardHistory().hasBeenPlayed(Joker.INSTANCE)) {
      return legal;
    }
    var declarer = view.context().declarer();
    var order = facts.remainingSeats();
    int index = order.indexOf(declarer);
    if (index < 0 || order.size() - index - 1 < 2) {
      return legal;
    }
    var trump = view.contract().trump();
    StandardCard ten = null;
    boolean lower = false;
    for (var action : legal) {
      if (!(action.card() instanceof StandardCard card) || !trump.matches(card.suit())) {
        continue;
      }
      if (card.rank().value() > Rank.TEN.value()) {
        return legal;
      }
      if (card.rank() == Rank.TEN) {
        ten = card;
      } else {
        lower = true;
      }
    }
    if (ten == null || !lower) {
      return legal;
    }
    var locations = facts.locations();
    var behind = order.subList(index + 1, order.size());
    var suit = ten.suit();
    if (behind.stream().noneMatch(locations.possibleHolders(Joker.INSTANCE)::contains)
        || !locations.possibleHolders(new StandardCard(suit, Rank.ACE)).contains(declarer)) {
      return legal;
    }
    boolean laterThreat = List.of(Rank.KING, Rank.QUEEN).stream()
        .flatMap(rank -> locations.possibleHolders(new StandardCard(suit, rank)).stream())
        .anyMatch(seat -> !seat.equals(declarer) && !seat.equals(view.self()));
    if (!laterThreat) {
      return legal;
    }
    var protectedCard = ten;
    return legal.stream().filter(action -> !action.card().equals(protectedCard)).toList();
  }

  @Override
  public PlayDecision choose(View view, PlayFacts facts, List<Action> legal) {
    return view.trick().isEmpty()
        ? FriendLeadStrategy.choose(view, facts, legal)
        : FriendFollowStrategy.choose(view, facts, legal);
  }
}
