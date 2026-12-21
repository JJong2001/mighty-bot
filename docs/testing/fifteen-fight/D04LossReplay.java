package mighty.ai.bidding;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlan;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.trick.*;
import mighty.model.*;

public class D04LossReplay extends D04EnvironmentReplay {
  static final Bid CLUB=new Bid(18,Trump.CLUB), RIVAL_BID=new Bid(16,Trump.DIAMOND);
  static void go(Map<Seat,List<Card>> hands,List<Card> kitty,int ix,int arm) {
    try(var ledger=ChipEvaluation.bind(LEDGER,ME); var draw=ChipEvaluation.withDraw(hands,kitty)){
      var a=auction();
      var r=RoundState.start(ORDER,(BiddingResult)a.result().orElseThrow(),hands,kitty,a.history());
      r.takeKitty(ME);
      if(arm>=2) r.reviseContract(ME,CLUB);
      var base=fixed(arm==1);
      var plan=arm==3 ? PLANNER.chooseSampledKeeping(r.discardView(ME)) :
          arm==2 ? new PreparationPlan(CLUB,base.discarded(),base.friend(),"same prep",base.openingLead(),base.secondLead()) : base;
      PreparedRoundEvaluator.applyPreparation(r,plan);
      var result=LIVE.playToEnd(r);
      var f=result.friend().orElse(null);
      var pay=ChipEvaluation.projection(result,roundSolo(r),ME);
      var lost=new TreeSet<String>(); var losTr=new ArrayList<String>();
      for(var t:r.history()){
        boolean opp=!t.winner().equals(ME) && !t.winner().equals(f);
        if(opp) {
          losTr.add(t.number().value()+":"+t.cards().get(0).action().card().toCode()+":"+t.winner().index());
          t.cards().stream().map(p->p.action().card()).filter(c->c.points()>0).map(Card::toCode).forEach(lost::add);
        }
        if(ix==0)System.out.printf("TRICK\t%d\t%d\t%s\t%s\t%s%n",arm,t.number().value(),opp,t.winner(),t.cards());
      }
      System.out.printf("MASK\t%d\t%d\t%d\t%d\t%s\t%s\t%s\t%s%n",ix,arm,result.teamPoints(),
          pay.immediate(),f,lost,losTr,plan);
    }
  }
  static boolean roundSolo(RoundState r){ return r.friendSelection().orElseThrow()==SpecialFriend.NONE; }
  public static void main(String[] args){
    int n=Integer.parseInt(args[0]);
    var deck=new ArrayList<>(DeckFactory.create()); Collections.shuffle(deck,new Random(17501482));
    var own=List.copyOf(deck.subList(0,10)); var kitty=List.copyOf(deck.subList(50,53));
    var seen=new ArrayList<>(DeckFactory.create());seen.removeAll(own);seen.removeAll(kitty);
    var rng=new Random(58230079);
    for(int i=0;i<=n;i++){
      List<Card> pool;
      if(i==0)pool=deck.subList(10,50);
      else {
        int draws=0;
        do { Collections.shuffle(seen,rng);if(++draws>50000)throw new IllegalStateException("conditioning limit"); }
        while(!new FirstBidPolicy(BiddingHand.from(seen.subList(0,10))).genuine(RIVAL_BID));
        pool=seen;
      }
      var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,own);
      for(int j=1;j<5;j++)hands.put(SEATS.get(j),List.copyOf(pool.subList(10*(j-1),10*j)));
      System.out.printf("DEAL\t%d\t%s\t%s%n",i,hands,kitty);
      for(int arm=0;arm<4;arm++)go(hands,kitty,i,arm);
    }
  }
}