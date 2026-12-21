package mighty.ai.bidding;
import java.util.*;import mighty.ai.play.*;import mighty.ai.preparation.*;import mighty.ai.evaluation.*;import mighty.application.round.*;import mighty.game.*;import mighty.game.bidding.*;import mighty.game.deal.*;import mighty.game.observation.*;import mighty.game.round.*;import mighty.game.rule.*;import mighty.game.action.*;import mighty.game.friend.*;import mighty.model.*;
public class E01JokerAudit extends D04EnvironmentReplay{
 static final String FLAG="mighty.experimental.trialJokerRecovery";
 static int decisions, declarer, gate1, gate2, changed;static List<Long> off=new ArrayList<>(),on=new ArrayList<>();
 static void run(Map<Seat,List<Card>> h,List<Card> kitty,int i,boolean ca,boolean enabled){
  var a=auction();var p=new RulePlayPolicy();System.setProperty(FLAG,Boolean.toString(enabled));
  var service=new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),v->{
    var start=System.nanoTime();var act=p.chooseForContractTrial(v);long elapsed=System.nanoTime()-start;
    (enabled?on:off).add(elapsed);
    if(!enabled){
      decisions++;if(v.self().equals(ME))declarer++;
      if(act.card()==Joker.INSTANCE&&v.self().equals(ME)&&!v.trick().isEmpty()&&!v.context().history().isEmpty()){
        gate1++;var f=new PlayFacts(v);
        if(f.teams().isAlly(v.trick().get(0).seat())&&v.hand().contains(Rules.mighty(Trump.NO_TRUMP))){
          gate2++;
          System.setProperty(FLAG,"true");
          if(!p.chooseForContractTrial(v).equals(act))changed++;
          System.setProperty(FLAG,"false");
        }
      }
    }
    return act;
  });
  var r=RoundState.start(ORDER,(BiddingResult)a.result().orElseThrow(),h,kitty,a.history());
  try(var ledger=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(h,kitty)){
   r.takeKitty(ME);PreparedRoundEvaluator.applyPreparation(r,fixed(ca));
   var out=service.playToEnd(r);
   System.out.printf("E01\t%d\t%b\t%b\t%d\t%d\t%d\n",i,ca,enabled,out.teamPoints(),ChipEvaluation.projection(out,false,ME).immediate(),r.history().size());
  }
 }
 public static void main(String[] args){
 var d=new ArrayList<>(DeckFactory.create());Collections.shuffle(d,new Random(17501482));var own=List.copyOf(d.subList(0,10));var kitty=List.copyOf(d.subList(50,53));
 var unseen=new ArrayList<>(DeckFactory.create());unseen.removeAll(own);unseen.removeAll(kitty);var rng=new Random(801923758);
 for(int i=0;i<=Integer.parseInt(args[0]);i++){
   if(i>0)do{Collections.shuffle(unseen,rng);}while(!new FirstBidPolicy(BiddingHand.from(unseen.subList(0,10))).genuine(new Bid(16,Trump.DIAMOND)));
   var h=new LinkedHashMap<Seat,List<Card>>();h.put(ME,own);
   for(int j=1;j<5;j++)h.put(SEATS.get(j),List.copyOf(i==0?d.subList(j*10,j*10+10):unseen.subList((j-1)*10,j*10)));
   for(boolean ca:List.of(false,true))for(boolean enabled:List.of(false,true))run(h,kitty,i,ca,enabled);
 }
 System.out.println("GATES "+decisions+" "+declarer+" "+gate1+" "+gate2+" "+changed);
 for(var t:List.of(off,on)){Collections.sort(t);System.out.println("TIME "+t.size()+" "+t.get(t.size()/2)/1e3+" "+t.get((int)Math.ceil(.95*t.size())-1)/1e3);}
 }
}
