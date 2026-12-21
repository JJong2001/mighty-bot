package mighty.ai.play.opposition;

import java.util.*;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Penultimate-trick point load vs a Joker capture; no private allocations or rollout. */
public final class D07Opposition {
  public static final String OPTION = "mighty.experimental.oppositionJokerManagement";
  private static final TrickNumber LAST = new TrickNumber(10);
  private D07Opposition() {}

  public static PlayDecision adjust(View view, PlayFacts facts, List<Action> legal, PlayDecision selected) {
    if (!Boolean.getBoolean(OPTION) || view.role() != Role.OPPOSITION || view.trickNumber().value() != 9
        || view.hand().size() != 2 || view.trick().isEmpty()
        || view.context().friendStatus() instanceof UnrevealedFriend
        || !legal.contains(selected.action())
        || !facts.allyWinning() || facts.conditions().jokerCalled()) return selected;
    var ordinary = legal.stream().filter(a -> a instanceof StandardPlay p && !p.call()
        && p.card().points() > 0 && !p.card().equals(Rules.mighty(view.contract().trump())))
        .findFirst().orElse(null);
    var joker = legal.stream().filter(a -> a.card() instanceof Joker).findFirst().orElse(null);
    boolean fromJoker = selected.action().card() instanceof Joker;
    if (ordinary == null || joker == null || !fromJoker && (!ordinary.equals(selected.action())
        || !facts.remainingSeats().isEmpty() || !facts.winningActions().contains(joker))) return selected;
    var ally = facts.currentWinner().orElseThrow();
    var pointWinner = winnerAfter(view, facts, ally, ordinary);
    var jokerWinner = winnerAfter(view, facts, ally, joker);
    if (!secureAgainstOpposition(facts, pointWinner)) return selected;
    int pointNow = facts.trickPoints() + ordinary.card().points();
    int jokerNow = facts.trickPoints() + joker.card().points();
    int needed = ContractFailurePressure.pointsToDefeat(view, facts);
    boolean preferable;
    if (facts.remainingSeats().isEmpty()) {
      var seats = view.context().playOrder().seats().stream().filter(s -> !s.equals(view.self())).toList();
      var pool = facts.cards().outsideCards();
      if (pool.size() > 7) return selected;
      // Last actor: exactly one card per other seat; at most 7P4 public possibilities
      // including the concealed burial. Keep the superset allowed by location domains.
      var terminal = new Terminal(view, facts, seats, pointWinner.seat(), jokerWinner.seat(),
          (StandardCard) ordinary.card(), pointNow, jokerNow, needed, fromJoker ? 1 : -1);
      terminal.visit(0, new HashMap<>(), new HashSet<>(), pool);
      preferable = terminal.preferable();
    } else {
      // Unknown back-seat points cannot be credited as a certain set.
      long possibleFeed = facts.remainingSeats().stream().filter(seat -> facts.cards().outsideCards().stream()
          .anyMatch(card -> card.points()>0 && facts.locations().mayPlay(seat,card,facts.conditions()))).count();
      // If both routes might secure the set on 9, leave the wider choice to the existing policy.
      preferable = needed>0 && pointNow>=needed && jokerNow+possibleFeed<needed;
    }
    if (!preferable) return selected;
    return fromJoker
        ? new PlayDecision(ordinary, "D07-C: load the secure opposition trick before Joker expiry.", true)
        : new PlayDecision(joker, "D07-C: secure the last ordinary winner by taking lead now.", true);
  }

  private static PublicPlay winnerAfter(View view, PlayFacts facts, PublicPlay incumbent, Action action) {
    return Rules.strength(action.card(),facts.conditions())>Rules.strength(incumbent.action().card(),facts.conditions())
        ? new PublicPlay(view.self(), action) : incumbent;
  }

  private static boolean secureAgainstOpposition(PlayFacts facts, PublicPlay winner) {
    int strength=Rules.strength(winner.action().card(),facts.conditions());
    return facts.remainingSeats().stream().filter(seat -> !facts.teams().isAlly(seat))
        .noneMatch(seat -> facts.cards().outsideCards().stream().anyMatch(c ->
            Rules.strength(c,facts.conditions())>strength && facts.locations().mayPlay(seat,c,facts.conditions())));
  }

  private static final class Terminal {
    final View view; final PlayFacts facts; final List<Seat> seats; final Seat pointLeader, jokerLeader;
    final StandardCard point; final int pointNow, jokerNow, needed, direction;
    final Map<Card,Set<Seat>> domains=new HashMap<>();
    boolean better, worse, any;
    int minPoint=Integer.MAX_VALUE, minJoker=Integer.MAX_VALUE;
    Terminal(View view,PlayFacts facts,List<Seat> seats,Seat pointLeader,Seat jokerLeader,
        StandardCard point,int pointNow,int jokerNow,int needed,int direction) {
      this.view=view;this.facts=facts;this.seats=seats;this.pointLeader=pointLeader;
      this.jokerLeader=jokerLeader;this.point=point;this.pointNow=pointNow;this.jokerNow=jokerNow;this.needed=needed;this.direction=direction;
      facts.cards().outsideCards().forEach(c->domains.put(c,facts.locations().possibleHolders(c)));
    }
    void visit(int index,Map<Seat,Card> cards,Set<Card> used,Collection<Card> pool) {
      if(index==seats.size()) {
        int a=pointNow+lastPoints(cards,pointLeader,Joker.INSTANCE);
        int b=jokerNow+lastPoints(cards,jokerLeader,point);
        any=true;
        minPoint=Math.min(minPoint,a); minJoker=Math.min(minJoker,b);
        int cmp=direction*compare(a,b,needed);
        if(cmp<0) worse=true;
        if(cmp>0) better=true;
        return;
      }
      Seat seat=seats.get(index);
      for(var c:pool) if(!used.contains(c)&&domains.get(c).contains(seat)) {
        cards.put(seat,c);used.add(c);
        visit(index+1,cards,used,pool);
        used.remove(c);cards.remove(seat);
      }
    }
    boolean preferable() {
      if (!any) return false;
      if (needed > 0) {
        boolean pointSets = minPoint >= needed, jokerSets = minJoker >= needed;
        if (pointSets != jokerSets) return direction == (pointSets ? 1 : -1);
      }
      return better && !worse;
    }
    int lastPoints(Map<Seat,Card> cards,Seat lead,Card own) {
      Card first=lead.equals(view.self())?own:cards.get(lead);
      // The inactive Joker still declares a suit if forced to lead last.
      // Prove the challenger against the incumbent's best plausible outcome.
      if(first instanceof Joker) {
        var values=Arrays.stream(Suit.values()).mapToInt(s->lastPoints(cards,lead,own,new JokerLead(s)));
        return (direction>0?values.min():values.max()).orElse(0);
      }
      return lastPoints(cards,lead,own,new StandardPlay((StandardCard)first,false));
    }
    int lastPoints(Map<Seat,Card> cards,Seat lead,Card own,Action opening) {
      var cond=Rules.conditionsFor(view.contract().trump(),LAST,opening);
      var winner=lead; int best=Rules.strength(opening.card(),cond), points=opening.card().points();
      var cursor=view.context().playOrder().nextAfter(lead);
      while(!cursor.equals(lead)) {
        var c=cursor.equals(view.self())?own:cards.get(cursor);
        int strength=Rules.strength(c,cond);
        if(strength>best){best=strength;winner=cursor;}
        points+=c.points(); cursor=view.context().playOrder().nextAfter(cursor);
      }
      return facts.teams().isAlly(winner)?points:0;
    }
  }

  static int compare(int pointTotal,int jokerTotal,int needed) {
    if(needed>0) {
      int set=Boolean.compare(pointTotal>=needed,jokerTotal>=needed);
      if(set!=0)return set;
    }
    return Integer.compare(pointTotal,jokerTotal);
  }
}
