package mighty.ai.play.friend;

import java.util.Comparator;
import java.util.List;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** F11: prepare a late ordinary winner without turning speculative promotion into a setting point. */
public final class MightyFriendLateWinnerManagement {
  public static final String OPTION = "mighty.experimental.mightyFriendLateWinnerManagement";

  private MightyFriendLateWinnerManagement() {}

  public static PlayDecision protect(View view, PlayFacts facts, PlayDecision selected) {
    var mighty = Rules.mighty(view.contract().trump());
    if (!Boolean.getBoolean(OPTION) || view.role() != Role.FRIEND
        || view.contract().trump() != Trump.NO_TRUMP
        || !(view.friendSelection() instanceof CardFriend friend) || !friend.card().equals(mighty)
        || view.trick().isEmpty() || !view.trick().get(0).seat().equals(view.context().declarer())
        || !(selected.action().card() instanceof StandardCard chosen) || chosen.equals(mighty)) return selected;

    var passing = facts.passingActions(PlaySupport.ordinary(facts.legalActions(), view));

    int lost = view.context().history().stream()
        .filter(t -> !facts.teams().isAlly(t.winner())).mapToInt(t -> t.points()).sum();
    int allowance = 20 - view.contract().points() - lost;
    if (allowance < 0) return selected;
    int opponents = (int) view.context().playOrder().seats().stream()
        .filter(seat -> !facts.teams().isAlly(seat)).count();
    boolean danger = allowance >= 0 && allowance <= opponents;
    var winner = facts.currentWinner().orElseThrow();
    boolean secured = facts.allyWinning() && facts.isSecured(winner);
    // After a long public main cash, a penultimate side lead is a direct
    // invitation to enter with Mighty if that trick can still escape.
    // Do this before requiring two ordinary discards: Mighty + one card is
    // the very situation in which waiting until the last trick is too late.
    if (!secured && view.hand().size() == 2 && view.hand().contains(mighty)
        && lateSideRequest(view, facts)
        && facts.winningActions().stream().noneMatch(a -> a.card() instanceof StandardCard
            && !a.card().equals(mighty) && facts.isSecured(new mighty.game.trick.PublicPlay(view.self(),a)))) {
      var entry=facts.winningActions().stream().filter(a -> a.card().equals(mighty)).findFirst();
      if(entry.isPresent()) return new PlayDecision(entry.get(),
          "F11: take the direct penultimate side request with Mighty.",true);
    }
    if (facts.winningActions().contains(selected.action()) || passing.size() < 2) return selected;

    // If this trick can actually be lost, do not add the point that turns a
    // tolerable loss into defeat. Never replace a winning play or special call.
    if (!secured && chosen.points() > 0 && allowance >= 0
        && view.hand().size() <= 3) {
      int behind = (int) facts.remainingSeats().stream().filter(s -> !facts.teams().isAlly(s)).count();
      int possibleLost = facts.trickPoints() + behind;
      if (facts.trickPoints() <= allowance && possibleLost + chosen.points() > allowance) {
        return passing.stream().filter(a -> a.card().points() == 0)
            .min(Comparator.comparingInt(a -> retention(view, facts, (StandardCard) a.card(), danger)))
            .map(a -> new PlayDecision(a, "F11: avoid adding the setting point to a late uncertain trick.", true))
            .orElse(selected);
      }
    }

    // Only infer a developing late plan after visible consecutive master cashes.
    // Waiting for Mighty is a candidate, not a reason to cover our partner.
    if (!secured || !winner.seat().equals(view.context().declarer())
        || !view.hand().contains(mighty) || !continuingMainRun(view, facts)
        || view.hand().size() > 6) return selected;

    var best = passing.stream()
        .min(Comparator.comparingInt(a -> retention(view, facts, (StandardCard) a.card(), danger)))
        .orElse(selected.action());
    if (retention(view, facts, (StandardCard) best.card(), danger)
        >= retention(view, facts, chosen, danger)) return selected;
    return new PlayDecision(best,
        "F11: bank speculative points now and retain the strongest late winner.", true);
  }

  private static boolean lateSideRequest(View view, PlayFacts facts) {
    var history=view.context().history();
    if(history.size()<3 || !(view.trick().get(0).action() instanceof mighty.game.action.StandardPlay lead)
        || lead.call() || lead.card().equals(Rules.mighty(Trump.NO_TRUMP))) return false;
    var last=history.get(history.size()-1);
    var previous=Rules.conditionsFor(Trump.NO_TRUMP,last.number(),last.cards().get(0).action()).leadSuit();
    if(previous==facts.conditions().leadSuit()) return false;
    int count=0;
    for(int i=history.size()-1;i>=0;i--){
      var t=history.get(i);
      if(!t.leader().equals(view.context().declarer()) || !t.winner().equals(view.context().declarer())
          || Rules.conditionsFor(Trump.NO_TRUMP,t.number(),t.cards().get(0).action()).leadSuit()!=previous) break;
      count++;
    }
    return count>=3;
  }

  private static boolean continuingMainRun(View view, PlayFacts facts) {
    var history = view.context().history();
    var declarer = view.context().declarer();
    var suit = facts.conditions().leadSuit();
    int cashes = 0;
    for (int i = history.size() - 1; i >= 0; i--) {
      var t = history.get(i);
      if (!t.leader().equals(declarer) || !t.winner().equals(declarer)
          || Rules.conditionsFor(Trump.NO_TRUMP, t.number(), t.cards().get(0).action()).leadSuit() != suit) break;
      cashes++;
    }
    return cashes >= 2;
  }

  /** Rank cards for retention, not for speculative guaranteed trick counts. */
  private static int retention(View view, PlayFacts facts, StandardCard card, boolean danger) {
    long blockers = facts.cards().outsideCards(card.suit()).stream()
        .filter(c -> !c.equals(Rules.mighty(Trump.NO_TRUMP)))
        .filter(c -> c.rank().value() > card.rank().value()).count();
    boolean top = blockers == 0;
    // Joker's existence is not a proof of a future ordinary win; reserve only
    // the strongest publicly supported candidate. A loser with a point is
    // more dangerous than a nonpoint even with identical promotion potential.
    int value = top ? 1000 : Math.max(0, 100 - (int) blockers * 15);
    if (danger && !top && card.points() > 0) value -= 200;
    if (!top && card.points() == 0) value += 15;
    return value + card.rank().value();
  }
}