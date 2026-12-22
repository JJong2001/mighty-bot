package mighty.ai.play.friend;

import java.util.Comparator;
import java.util.List;
import mighty.ai.PersonalStrategyDefaults;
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

  private static final String MAIN_CONTROL = "mighty.experimental.noTrumpMainControlMightyCall";
  private MightyFriendLateWinnerManagement() {}

  public static PlayDecision protect(View view, PlayFacts facts, PlayDecision selected) {
    if (PersonalStrategyDefaults.enabled(OPTION) && PersonalStrategyDefaults.enabled(MAIN_CONTROL)) {
      var adjusted = mainControlResponse(view, facts, selected);
      if (adjusted != selected) return adjusted;
    }
    var mighty = Rules.mighty(view.contract().trump());
    if (!PersonalStrategyDefaults.enabled(OPTION) || view.role() != Role.FRIEND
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

  /** Public response to a side point request after a visibly depleted main run.
   * No inference about the declarer's Joker or private remaining main cards. */
  private static PlayDecision mainControlResponse(View view, PlayFacts facts, PlayDecision selected) {
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (view.role() != Role.FRIEND || view.contract().trump() != Trump.NO_TRUMP
        || view.contract().points() > 17
        || !(view.friendSelection() instanceof CardFriend friend) || !friend.card().equals(mighty))
      return selected;
    int lost = view.context().history().stream()
        .filter(t -> !facts.teams().isAlly(t.winner())).mapToInt(t -> t.points()).sum();
    if (lost > 20 - view.contract().points()) return selected;
    var history = view.context().history();
    if (!view.trick().isEmpty()) {
      var bank = lastNonpointAfterRecovery(view, facts, selected, 20-view.contract().points()-lost);
      if (bank != selected) return bank;
      if (!view.hand().contains(mighty)
          || !view.trick().get(0).seat().equals(view.context().declarer())
          || !(view.trick().get(0).action() instanceof mighty.game.action.StandardPlay lead)
          || lead.call() || lead.card().points() == 0
          || !mainControlSignal(view, history.size(), lead.card().suit())) return selected;
      var winner = facts.currentWinner().orElseThrow();
      if (facts.allyWinning() && facts.isSecured(winner)) {
        if (!selected.action().card().equals(mighty)) return selected;
        return facts.passingActions(PlaySupport.ordinary(facts.legalActions(), view)).stream()
            .min(Comparator.comparingInt(a -> retention(view, facts, (StandardCard)a.card(), true)))
            .map(a -> new PlayDecision(a, "F11 D20-R: preserve Mighty under a secured ally winner.",true))
            .orElse(selected);
      }
      var ordinaryWinner=facts.winningActions().stream()
          .filter(a -> a instanceof mighty.game.action.StandardPlay p && !p.call()
              && !a.card().equals(mighty) && facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), a)))
          .max(Comparator.comparingInt(a -> ((StandardCard)a.card()).rank().value()));
      if (ordinaryWinner.isPresent()) {
        if (facts.winningActions().contains(selected.action()) &&
            facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), selected.action()))) return selected;
        return new PlayDecision(ordinaryWinner.get(),"F11 D20-R: take with a secured ordinary winner.",true);
      }
      var entry=facts.winningActions().stream().filter(a -> a.card().equals(mighty)).findFirst();
      if (entry.isPresent() && !selected.action().equals(entry.get()))
        return new PlayDecision(entry.get(), "F11 D20-R: accept side point after a publicly depleted main run.",true);
      return selected;
    }
    // Once this actual Mighty entry has occurred, cash only independently
    // secured ordinary winners before returning; a live unknown Joker is not
    // treated as a declarer recovery guarantee.
    int i=history.size()-1;
    for (;i>=0;i--) {
      var t=history.get(i);
      if (!t.winner().equals(view.self())) return selected;
      if (!t.leader().equals(view.self())) break;
    }
    if(i<0) return selected;
    var entry=history.get(i);
    if (!entry.leader().equals(view.context().declarer())
        || !(entry.cards().get(0).action() instanceof mighty.game.action.StandardPlay lead)
        || lead.call() || lead.card().points()==0
        || entry.cards().stream().noneMatch(p -> p.seat().equals(view.self()) && p.action().card().equals(mighty))
        || !mainControlSignal(view,i,lead.card().suit())) return selected;
    if (facts.isMasterLead(selected.action())) return selected;
    return PlaySupport.ordinary(facts.legalActions(),view).stream()
        .filter(a -> a instanceof mighty.game.action.StandardPlay p && !p.call()
            && facts.isMasterLead(a))
        .max(Comparator.comparingInt(a -> ((StandardCard)a.card()).rank().value()))
        .map(a -> new PlayDecision(a, "F11 D20-R: cash an independent secured winner after entry.",true))
        .orElse(selected);
  }

  /** After the only special entry and recovery have both been publicly spent,
   * avoid leaving ourselves only points for the declarer's possible final loss. */
  private static PlayDecision lastNonpointAfterRecovery(View v, PlayFacts f,
      PlayDecision selected,int allowance) {
    if(allowance<0||allowance>3||v.hand().size()>3||v.hand().size()<2
        ||!(selected.action().card() instanceof StandardCard c)||c.points()!=0
        ||f.winningActions().contains(selected.action())||!f.isAllyTrickSecured()
        ||v.hand().stream().filter(x->x instanceof StandardCard&&x.points()==0).count()!=1
        ||!v.trick().get(0).seat().equals(v.context().declarer()))return selected;
    var hist=v.context().history();var mightyCard=Rules.mighty(Trump.NO_TRUMP);
    int entry=-1;
    mighty.model.Suit main=null;
    for(int i=1;i<hist.size();i++){
      var t=hist.get(i);
      if(t.leader().equals(v.context().declarer())&&t.winner().equals(v.self())
          &&t.cards().get(0).action() instanceof mighty.game.action.StandardPlay lead
          &&lead.card().points()>0&&mainControlSignal(v,i,lead.card().suit())
          &&t.cards().stream().anyMatch(p->p.seat().equals(v.self())&&p.action().card().equals(mightyCard))){
        entry=i;var prev=hist.get(i-1);
        main=Rules.conditionsFor(Trump.NO_TRUMP,prev.number(),prev.cards().get(0).action()).leadSuit();break;
      }
    }
    if(entry<0||f.conditions().leadSuit()!=main)return selected;
    boolean recovered=false;
    for(int i=entry+1;i<hist.size();i++){
      var t=hist.get(i);
      if(t.winner().equals(v.context().declarer())&&
          t.cards().stream().anyMatch(p->p.seat().equals(v.context().declarer())&&p.action().card()==Joker.INSTANCE)){
        recovered=true;continue;
      }
      if(recovered&&(!t.leader().equals(v.context().declarer())||!t.winner().equals(v.context().declarer())
          ||Rules.conditionsFor(Trump.NO_TRUMP,t.number(),t.cards().get(0).action()).leadSuit()!=main))return selected;
    }
    if(!recovered)return selected;
    return f.passingActions(PlaySupport.ordinary(f.legalActions(),v)).stream()
        .filter(a->a.card().points()>0)
        .min(Comparator.comparingInt(a->retention(v,f,(StandardCard)a.card(),true)))
        .map(a->new PlayDecision(a,"F11 D20-R: bank a point on the secured main; retain one nonpoint for the possible last loss.",true))
        .orElse(selected);
  }
  private static boolean mainControlSignal(View view,int until,mighty.model.Suit side) {
    if (until<2) return false;
    var history=view.context().history();
    var last=history.get(until-1);
    var main=Rules.conditionsFor(Trump.NO_TRUMP,last.number(),last.cards().get(0).action()).leadSuit();
    if (main==side) return false;
    // The last cash reveals at least one opponent's exhaustion. This is a
    // public invitation cue, not proof that all hidden cards belong to declarer.
    boolean exhausted=last.cards().stream().anyMatch(p -> !p.seat().equals(view.context().declarer())
        && !p.seat().equals(view.self()) && p.action().card() instanceof StandardCard c
        && !c.equals(Rules.mighty(Trump.NO_TRUMP)) && c.suit()!=main);
    if (!exhausted) return false;
    int count=0;
    for(int i=until-1;i>=0;i--){
      var t=history.get(i);
      if(!t.leader().equals(view.context().declarer()) || !t.winner().equals(view.context().declarer())
          || Rules.conditionsFor(Trump.NO_TRUMP,t.number(),t.cards().get(0).action()).leadSuit()!=main) break;
      count++;
    }
    return count>=2;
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