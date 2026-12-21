package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 공개된 간과 무문양으로 확인한 연결만 사용한다. 프렌드의 잔여 기루는 추정이다. */
final class TrumpExchange {
  private TrumpExchange() {}

  static Optional<PlayDecision> continueRuffs(View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    var history = view.context().history();
    if (view.role() != Role.DECLARER || trump == Trump.NO_TRUMP
        || history.size() < 2 || !(view.context().friendStatus() instanceof RevealedFriend known))
      return Optional.empty();
    var friend = known.seat();
    var outside = facts.cards().trumps().outside();
    if (!view.trick().isEmpty()) {
      // 막자리에서 동료만 기루를 보유하고, 다음 물패를 간할 수 있는 경우.
      if (view.trick().size() != view.context().playOrder().seats().size() - 1
          || !view.trick().get(0).seat().equals(friend)
          || facts.currentWinner().orElseThrow().seat().equals(friend)
          || trump.matches(facts.conditions().leadSuit()) || outside.isEmpty()
          || !outside.stream().allMatch(c -> facts.locations().guaranteedInHand(friend, c))
          || view.hand().stream().noneMatch(c -> c instanceof StandardCard side
              && !side.equals(Rules.mighty(trump)) && !trump.matches(side.suit())
              && side.points() == 0 && !facts.isSuitTop(side)
              && facts.cards().isVoid(friend, side.suit()))) return Optional.empty();
      int winning = Rules.strength(facts.currentWinner().orElseThrow().action().card(), facts.conditions());
      return legal.stream().filter(a -> a instanceof StandardPlay play
              && trump.matches(play.card().suit())
              && Rules.strength(play.card(), facts.conditions()) > winning)
          .min(Comparator.comparingInt(a -> Rules.strength(a.card(), facts.conditions())))
          .map(a -> new PlayDecision(a, "남은 외부 기루는 프렌드에게 있어 간으로 선을 잡고 물패를 넘깁니다.", true));
    }
    var last = history.get(history.size() - 1);
    if (last.leader().equals(friend) && last.winner().equals(view.self())
        && !outside.isEmpty() && outside.stream().allMatch(c -> facts.locations().guaranteedInHand(friend, c))
        && last.cards().stream().anyMatch(p -> p.seat().equals(view.self())
            && p.action().card() instanceof StandardCard c && trump.matches(c.suit()))
        && last.cards().get(0).action().card() instanceof StandardCard first && !trump.matches(first.suit())) {
      return legal.stream().filter(a -> a instanceof StandardPlay play && !play.call()
              && !trump.matches(play.card().suit()) && play.card().points() == 0
              && !facts.isSuitTop(play.card()) && facts.cards().isVoid(friend, play.card().suit()))
          .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
          .map(a -> new PlayDecision(a, "프렌드만 간할 수 있는 문양을 돌립니다.", true));
    }
    var previous = history.get(history.size() - 2);
    if (!previous.leader().equals(view.self()) || !previous.winner().equals(friend)
        || !last.leader().equals(friend) || !last.winner().equals(view.self())
        || !(previous.cards().get(0).action().card() instanceof StandardCard lead)
        || !(last.cards().get(0).action().card() instanceof StandardCard returned)
        || trump.matches(lead.suit()) || trump.matches(returned.suit())
        || !facts.cards().isVoid(friend, lead.suit())
        || !facts.cards().isVoid(view.self(), returned.suit())
        || facts.cards().trumps().own().isEmpty()
        || facts.cards().trumps().outside().stream()
            .noneMatch(c -> facts.locations().possibleHolders(c).contains(friend))) return Optional.empty();
    for (var trick : List.of(previous, last)) {
      if (trick.cards().stream().noneMatch(p -> p.seat().equals(trick.winner())
          && p.action().card() instanceof StandardCard c && trump.matches(c.suit())))
        return Optional.empty();
    }
    // 이미 야당의 오버간 위험을 확인한 경우 일반 판단을 유지한다.
    for (var seat : view.context().playOrder().seats()) {
      if (!seat.equals(friend) && !seat.equals(view.self())
          && facts.locations().countRange(seat, lead.suit()).maximum() == 0
          && facts.cards().trumps().outside().stream()
              .anyMatch(c -> facts.locations().possibleHolders(c).contains(seat))) return Optional.empty();
    }
    return legal.stream().filter(a -> a instanceof StandardPlay play && !play.call()
            && play.card().suit() == lead.suit() && play.card().points() == 0
            && !facts.isSuitTop(play.card()))
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "서로 간으로 선을 주고받았으므로 프렌드가 없는 문양의 물패를 돌립니다.", true));
  }

  static List<Action> reserveMighty(View view, PlayFacts facts, List<Action> legal) {
    var trump = view.contract().trump();
    if (view.role() != Role.FRIEND || trump == Trump.NO_TRUMP || view.trick().isEmpty()
        || view.trickNumber().isLast() || !trump.matches(facts.conditions().leadSuit())
        || !view.trick().get(0).seat().equals(view.context().declarer())
        || !facts.currentWinner().orElseThrow().seat().equals(view.context().declarer())
        || !view.hand().contains(Rules.mighty(trump))) return legal;
    var suit = facts.conditions().leadSuit();
    for (var seat : view.context().playOrder().seats()) {
      if (!seat.equals(view.self()) && !seat.equals(view.context().declarer())
          && facts.locations().countRange(seat, suit).maximum() > 0) return legal;
    }
    // 조커가 이미 이기는 경우 위에서 제외된다. 미공개 조커의 소유를 단정하지 않는다.
    var ordinary = PlaySupport.ordinary(legal, view);
    return ordinary.isEmpty() ? legal : ordinary;
  }
}
