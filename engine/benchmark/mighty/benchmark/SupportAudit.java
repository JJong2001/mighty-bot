package mighty.ai.play;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.declarer.NoTrumpTrial;
import mighty.ai.preparation.RuleDiscardPolicy;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

public class SupportAudit {
  static final RulePlayPolicy base = new RulePlayPolicy();
  static final Seat me = new Seat(0);
  static final Map<Seat,Integer> chips = Map.of(me,40,new Seat(1),40,new Seat(2),40,new Seat(3),40,new Seat(4),40);
  record Deal(List<Card> deck, Bid bid, List<Card> buried, FriendSelection friend) {
    RoundState start() {
      var r = PreparedRoundEvaluator.createRound(deck.subList(0,10),bid,deck.subList(10,13),deck.subList(13,53));
      r.takeKitty(me);
      r.discard(me,buried);
      r.chooseFriend(me,friend);
      return r;
    }
  }
  static Deal deal(int seed) {
    var deck = new ArrayList<>(DeckFactory.create());
    var random = new Random(520000L+seed);
    var t = seed%2==0 ? Trump.NO_TRUMP : Trump.values()[seed/2%4];
    var bid = new Bid(15+seed/8%3,t);
    do {
      Collections.shuffle(deck,random);
    } while (t!=Trump.NO_TRUMP && deck.subList(0,10).stream().filter(c -> c instanceof StandardCard s && t.matches(s.suit())).count()<5);
    var buried = new RuleDiscardPolicy().choose(new mighty.game.observation.DiscardView(me,bid,deck.subList(0,13)));
    Card target = seed/24%2==0 ? Rules.mighty(t) : Joker.INSTANCE;
    FriendSelection friend = seed/2%3==0 ? SpecialFriend.FIRST_TRICK
        : new CardFriend(deck.indexOf(target)>=13 ? target : deck.get(13));
    return new Deal(deck,bid,buried,friend);
  }
  static int net(RoundResult result,Seat seat,int seed) {
    return RoundSettlement.settle(result,false,chips,0,new Random(seed)).net(seat);
  }
  record Change(int turn,Seat seat,String role,Action off,Action on) {}
  @SuppressWarnings("unchecked")
  public static void main(String[] args) throws Exception {
    var candidates = RulePlayPolicy.class.getDeclaredMethod("policyCandidates",View.class,PlayFacts.class);
    candidates.setAccessible(true);
    var all = EnumSet.allOf(SupportTrial.class);
    for(int seed=Integer.parseInt(args[0]); seed<Integer.parseInt(args[1]);seed++) {
      var d=deal(seed);
      var r=d.start();
      var path=new ArrayList<PublicPlay>();
      var first=new EnumMap<SupportTrial,Change>(SupportTrial.class);
      for(int i=0;i<50;i++) {
        var v=r.currentView();
        var b=base.recommend(v);
        var f=new PlayFacts(v);
        var legal=(List<Action>)candidates.invoke(base,v,f);
        var hits=new ArrayList<String>();
        if(legal.size()>1 || i==44) for(var id:all) {
          var a=SupportTrial.refine(Set.of(id),v,f,legal,b).action();
          if(a.equals(b.action())) continue;
          var actual=new RulePlayPolicy(true,NoTrumpTrial.OFF,Set.of(id)).choose(v);
          if(!actual.equals(a)) throw new AssertionError(seed+" "+id);
          hits.add(id+"="+a.card().toCode());
          first.putIfAbsent(id,new Change(i,v.self(),v.role().toString(),b.action(),a));
        }
        if(!hits.isEmpty()) {
          var together=new RulePlayPolicy(true,NoTrumpTrial.OFF,all).choose(v);
          System.out.println("H,"+seed+","+i+","+String.join(";",hits)+","+together.card().toCode());
        }
        var p=new PublicPlay(v.self(),b.action());
        r.play(p);
        path.add(p);
      }
      var off=r.result().orElseThrow();
      for(var entry:first.entrySet()) {
        var c=entry.getValue();
        var copy=d.start();
        path.subList(0,c.turn).forEach(copy::play);
        copy.play(new PublicPlay(c.seat,c.on));
        while(copy.result().isEmpty()) {
          var v=copy.currentView();
          copy.play(new PublicPlay(v.self(),base.choose(v)));
        }
        var on=copy.result().orElseThrow();
        System.out.println("P,"+seed+","+entry.getKey()+","+c.turn+","+c.role+","+c.off.card().toCode()+","+c.on.card().toCode()+","+net(off,c.seat,seed)+","+net(on,c.seat,seed)+","+off.teamPoints()+","+on.teamPoints()+","+d.bid.points()+","+d.bid.trump()+","+c.seat.index());
      }
      System.out.println("D,"+seed+","+d.bid.points()+","+d.bid.trump()+","+off.friend().isPresent());
    }
  }
}
