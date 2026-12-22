package mighty.ai.play;

import java.util.*;
import mighty.game.Role;
import mighty.game.deal.DeckFactory;
import mighty.game.action.*;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** D20-R: separate having control from having spent the entire main suit. */
public final class NoTrumpMainControlMightyCall {
  public static final String OPTION = mighty.ai.PersonalStrategyDefaults.D20_R;
  private NoTrumpMainControlMightyCall() {}

  static Optional<PlayDecision> beforeCall(View v, PlayFacts f, Suit main,
      List<Action> heldMain, List<Action> side) {
    if (v.trickNumber().isFirst() || !v.hand().contains(Joker.INSTANCE)
        || v.hand().size() < 4 || heldMain.isEmpty() || side.size() != 2
        || !outsideMainExhausted(v,f,main)) return Optional.empty();
    var point = side.stream().filter(a->a.card().points()>0).findFirst();
    if (point.isEmpty() || side.stream().noneMatch(a->a.card().points()==0)
        || f.isSuitTop(point.get().card())) return Optional.empty();
    // A live gun is a residual risk, not an observed fact about a particular
    // opponent. If only one main card remains, or there is not room for a
    // normal three-opponent loss, retain the established late route.
    boolean liveGun = f.cards().outsideCards().contains(Rules.gun(Trump.NO_TRUMP));
    if (liveGun && (heldMain.size()<2 || 20-v.contract().points()<3))
      return Optional.empty();
    return point.map(a -> new PlayDecision(a,
        "D20-R: all external ordinary main cards are gone; pass the side point and preserve Joker recovery"
            +(liveGun?" (live gun risk remains).":"."),true));
  }

  private static boolean outsideMainExhausted(View v, PlayFacts f, Suit main) {
    return f.cards().outsideCards(main).stream()
        .noneMatch(c->!c.equals(Rules.mighty(v.contract().trump())));
  }

  /** Recover a plan exclusively from our own original cards and the public prefix. */
  private record Handoff(Suit main,Suit side) {}
  private static Optional<Handoff> completedHandoff(View v) {
    if (!(v.privateInfo() instanceof DeclarerInfo info)
        || !(v.context().friendStatus() instanceof RevealedFriend revealed))
      return Optional.empty();
    var history=v.context().history();
    var hand=new HashSet<Card>(v.hand());
    for(var t:history) for(var p:t.cards()) if(p.seat().equals(v.self())) hand.add(p.action().card());
    if(hand.size()!=10 || !hand.contains(Joker.INSTANCE)) return Optional.empty();
    var main=Arrays.stream(Suit.values()).max(Comparator.comparingLong(s ->
        hand.stream().filter(c->c instanceof StandardCard a && a.suit()==s).count())).orElseThrow();
    var mainLength=hand.stream().filter(c->c instanceof StandardCard a && a.suit()==main).count();
    var side=hand.stream().filter(c->c instanceof StandardCard a&&a.suit()!=main).map(StandardCard.class::cast).toList();
    if(mainLength!=7 || side.size()!=2 || side.get(0).suit()!=side.get(1).suit()
        || side.stream().noneMatch(c->c.points()==0) || side.stream().noneMatch(c->c.points()>0))
      return Optional.empty();
    var seen=new HashSet<Card>(hand);seen.addAll(info.discardedCards());
    var mighty=Rules.mighty(Trump.NO_TRUMP);
    int mainCashes=0;
    for(var t:history){
      if(!t.leader().equals(v.self())) return Optional.empty();
      var a=t.cards().get(0).action();
      if(a instanceof StandardPlay s && !s.call() && s.card().suit()==main
          && t.winner().equals(v.self())){
        mainCashes++;for(var p:t.cards())seen.add(p.action().card());continue;
      }
      if(mainCashes==0||mainLength-mainCashes<1||!(a instanceof StandardPlay s)
          ||s.call()||s.card().points()==0||s.card().suit()!=side.get(0).suit()
          ||!t.winner().equals(revealed.seat())
          ||t.cards().stream().noneMatch(p->p.seat().equals(revealed.seat())&&p.action().card().equals(mighty)))
        return Optional.empty();
      boolean external=DeckFactory.create().stream().anyMatch(c->
          c instanceof StandardCard x&&x.suit()==main&&!x.equals(mighty)&&!seen.contains(x));
      return external?Optional.empty():Optional.of(new Handoff(main,s.card().suit()));
    }
    return Optional.empty();
  }

  static Optional<PlayDecision> afterCall(View v, PlayFacts f) {
    if (v.role()!=Role.DECLARER || v.contract().trump()!=Trump.NO_TRUMP || v.contract().points()>17
        || !(v.friendSelection() instanceof CardFriend cf)
        || !cf.card().equals(Rules.mighty(Trump.NO_TRUMP))) return Optional.empty();
    var plan=completedHandoff(v);
    if(plan.isEmpty() || !outsideMainExhausted(v,f,plan.get().main()))return Optional.empty();
    var main=plan.get().main();var side=plan.get().side();
    var ordinary=PlaySupport.ordinary(f.legalActions(),v);
    var mains=ordinary.stream().filter(a->a.card() instanceof StandardCard p&&p.suit()==main
        && a instanceof StandardPlay s&&!s.call()).toList();
    if(!v.trick().isEmpty()){
      // Secure friend winners take precedence; use them to shed the last water.
      if(f.isAllyTrickSecured()){
        return f.passingActions(ordinary).stream().filter(a->a.card() instanceof StandardCard p
            && p.suit()==side&&p.points()==0)
            .findFirst().map(a->new PlayDecision(a,"D20-R: discard the side loser on the secured partner trick.",true));
      }
      if(!v.hand().contains(Joker.INSTANCE)||f.conditions().jokerCalled()||v.trickNumber().isLast()
          ||v.hand().stream().noneMatch(c->c instanceof StandardCard x&&x.suit()==main))return Optional.empty();
      var cheap=f.winningActions().stream().filter(a->a.card() instanceof StandardCard
          && f.isSecured(new PublicPlay(v.self(),a))).min(Comparator.comparingInt(a->PlaySupport.cost(a,v)));
      if(cheap.isPresent())return cheap.map(a->new PlayDecision(a,"D20-R: recover with a secured ordinary card.",true));
      return f.winningActions().stream().filter(a->a.card()==Joker.INSTANCE)
          .filter(a->f.isSecured(new PublicPlay(v.self(),a))).findFirst()
          .map(a->new PlayDecision(a,"D20-R: recover with the preserved Joker before the main run.",true));
    }
    if(v.hand().contains(Joker.INSTANCE)&&!v.trickNumber().isLast()
        &&(mains.isEmpty()||v.hand().size()<=3)){
      return f.legalActions().stream().filter(a->a instanceof JokerLead j && j.declaredSuit()==main)
          .filter(f::isMasterLead).findFirst()
          .map(a->new PlayDecision(a,"D20-R: cash the unused Joker before it becomes inactive.",true));
    }
    return mains.stream().filter(f::isMasterLead).max(Comparator.comparingInt(a->((StandardCard)a.card()).rank().value()))
        .map(a->new PlayDecision(a,"D20-R: finish the publicly controlled main.",true));
  }
}