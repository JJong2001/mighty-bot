package mighty.ai.play.opposition;

import java.util.ArrayList;
import java.util.List;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.game.GameMode;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.StandardCard;

/** 같은 점수의 사이드 승구에서는 다음 구 마지막에 야당이 대응할 수 있는 선을 비교합니다. */
final class OppositionNextPosition {

  private OppositionNextPosition() {}

  static PlayDecision prefer(
      View view, PlayFacts facts, List<Action> legal, PlayDecision usual) {
    var suit = facts.conditions().leadSuit();
    if (view.trickNumber().isLast()
        || view.trick().size() != GameMode.PLAYING_PLAYER_COUNT - 1
        || !(view.context().friendStatus() instanceof RevealedFriend)
        || !facts.allyWinning()
        || suit == null
        || view.contract().trump().matches(suit)
        || !(usual.action() instanceof StandardPlay selected)
        || selected.card().suit() != suit
        || selected.card().equals(Rules.mighty(view.contract().trump()))) {
      return usual;
    }

    var baseline = finish(view, facts, usual.action());
    if (!facts.teams().isAlly(baseline.winner()) || canAnswerLast(view, facts, baseline.winner())) {
      return usual;
    }
    if (baseline.winner().equals(view.self()) && canCashOwnMaster(view, facts, selected.card())) {
      return usual;
    }
    var choices =
        PlaySupport.ordinary(legal, view).stream()
            .filter(action -> !action.equals(usual.action()))
            .filter(action -> ((StandardCard) action.card()).suit() == suit)
            .filter(action -> {
              var candidate = finish(view, facts, action);
              return !candidate.winner().equals(baseline.winner())
                  && facts.teams().isAlly(candidate.winner())
                  && candidate.points() == baseline.points()
                  && canAnswerLast(view, facts, candidate.winner())
                  && preservesDefense(view, facts, usual.action(), action);
            })
            .toList();
    if (choices.isEmpty()) {
      return usual;
    }
    return new PlayDecision(
        PlaySupport.cheapest(choices, view),
        "같은 야당 득점에서 다음 구에 주공과 프렌드 뒤로 야당이 남는 선을 택합니다.",
        true);
  }

  private record Finish(Seat winner, int points) {}

  private static Finish finish(View view, PlayFacts facts, Action action) {
    var plays = new ArrayList<>(view.trick());
    plays.add(new PublicPlay(view.self(), action));
    var winner = Rules.currentWinner(view.contract().trump(), view.trickNumber(), plays).orElseThrow();
    return new Finish(winner.seat(), facts.trickPoints() + action.card().points());
  }

  private static boolean canAnswerLast(View view, PlayFacts facts, Seat leader) {
    var order = view.context().playOrder();
    var last = leader;
    for (int i = 1; i < order.seats().size(); i++) {
      last = order.nextAfter(last);
    }
    return facts.teams().isAlly(last);
  }

  private static boolean canCashOwnMaster(View view, PlayFacts facts, StandardCard used) {
    var mighty = Rules.mighty(view.contract().trump());
    return view.hand().stream()
        .filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast)
        .filter(card -> !card.equals(used) && !card.equals(mighty))
        .anyMatch(card -> facts.isMasterLead(new StandardPlay(card, false)));
  }

  private static boolean preservesDefense(View view, PlayFacts facts, Action usual, Action alternative) {
    if (facts.isSuitTop(alternative.card()) && !facts.isSuitTop(usual.card())) {
      return false;
    }
    var baseline = facts.board().planAfter(view, usual);
    var changed = facts.board().planAfter(view, alternative);
    return changed.securedLater() >= baseline.securedLater()
        && changed.sideGuards().containsAll(baseline.sideGuards());
  }
}
