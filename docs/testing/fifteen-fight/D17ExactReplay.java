package mighty.ai.preparation;

import java.util.*;
import java.util.stream.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

public final class D17ExactReplay {
  static final Seat ME=new Seat(0);
  static final Bid BASE=new Bid(16,Trump.NO_TRUMP);
  static final ChipEvaluation.Table CASH=new ChipEvaluation.Table(
      IntStream.range(0,5).mapToObj(Seat::new).toList(),
      IntStream.range(0,5).boxed().collect(Collectors.toMap(Seat::new,i->40)),0);
  static RoundState start(List<Card> d) {
    var r=PreparedRoundEvaluator.createRound(d.subList(0,10),BASE,d.subList(10,13),d.subList(13,53),
        List.of(new PublicBid(ME,new BidOffer(BASE))));
    r.takeKitty(ME); return r;
  }
  public static void main(String[] args) {
    var planner=new PreparationPlanner();
    for (long seed : List.of(2076122314L,2076122494L)) {
      var deck=new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck,new Random(seed));
      try (var scope=ChipEvaluation.bind(CASH,ME)) {
        var view=start(deck).discardView(ME);
        var choices=new LinkedHashMap<String,PreparationPlan>();
        for(boolean enabled:List.of(false,true)) {
          System.setProperty(LongMainFullReturn.OPTION,Boolean.toString(enabled));
          choices.put("auto-"+enabled,planner.choose(view,BASE,List.of(BASE)));
        }
        var arms=new DiscardPlanExplorer().explore(view,BASE);
        for(var c:arms) {
          var p=c.plan(); var b=p.contract();
          if(p.reason().equals(LongMainFullReturn.REASON)) choices.putIfAbsent("D17",p);
          else if (b.points()==16 || b.points()==17 || b.points()==20 || b.points()==18 && b.trump()!=Trump.NO_TRUMP)
            choices.putIfAbsent(b.toString(),p);
        }
        var longMain=choices.get("D17");
        if(longMain!=null) {
          var club=new Bid(18,Trump.CLUB);
          choices.put("paired-18C",new PreparationPlan(club,longMain.discarded(),longMain.friend(),
              "diagnostic same burial and entry",longMain.openingLead()).withExactFriend());
        }
        for(var e:choices.entrySet()) {
          try {
            var r=start(deck); var p=e.getValue();
            PreparedRoundEvaluator.applyPreparation(r,p);
            var policy=new RulePlayPolicy();
            var prefix=new ArrayList<String>();
            while(r.phase()!=GamePhase.FINISHED) {
              var v=r.currentView(); var a=policy.choose(v);
              if(prefix.size()<10) prefix.add(v.self().index()+":"+a);
              r.play(new PublicPlay(v.self(),a));
            }
            var end=r.result().orElseThrow();
            var chips=ChipEvaluation.projection(end,p.friend()==SpecialFriend.NONE,ME);
            System.out.printf("%d\t%s\t%d\t%d\t%b\t%s\t%s\t%s%n",seed,e.getKey(),chips.immediate(),
                end.teamPoints(),end.succeeded(),r.contractHistory(),p,prefix);
          } catch(RuntimeException ex) { System.out.println("ERROR\t"+seed+"\t"+e.getKey()+"\t"+ex); }
        }
      }
    }
  }
}
