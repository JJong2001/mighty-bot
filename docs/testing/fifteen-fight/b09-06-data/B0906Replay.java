package mighty.ai.preparation;
import java.util.*;
import java.util.logging.*;
import mighty.ai.evaluation.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.round.*;
import mighty.model.*;

public final class B0906Replay {
 static final Seat SELF=new Seat(0);
 static final List<Seat> SEATS=List.of(SELF,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
 static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(SELF,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
 static final Bid NT=new Bid(16,Trump.NO_TRUMP);
 static final String P="mighty.experimental.";
 record Case(String id,Bid award,String ten,String kitty,Trump suit){}
 static final List<Case> CASES=List.of(
  new Case("A",NT,"SQ SJ S10 S8 S6 S4 HA H8 H6 JK","D2 D3 D4",Trump.SPADE),
  new Case("B",NT,"CQ CJ C10 C8 C6 C4 HA H8 H6 JK","D2 D3 D4",Trump.CLUB),
  new Case("I1",NT,"DQ DJ D10 D8 D7 D4 CA C9 C2 JK","S3 H2 H3",Trump.DIAMOND),
  new Case("I2",NT,"SK SQ S9 S8 S5 S2 DA D7 D6 JK","C2 C3 H2",Trump.SPADE),
  new Case("I3",NT,"HA HK HJ H9 H5 H2 DQ D8 CA JK","S2 S3 C3",Trump.HEART),
  new Case("I4",NT,"CK CQ C9 C7 C5 C2 DA D8 H4 JK","H2 H3 S2",Trump.CLUB),
  new Case("I5",new Bid(17,Trump.NO_TRUMP),"DA DK DQ DJ D10 D7 D4 C10 C3 JK","H2 H3 S2",Trump.DIAMOND),
  new Case("I6",new Bid(17,Trump.NO_TRUMP),"SA HA HK HQ H8 H5 H2 C8 C6 JK","D2 D3 D4",Trump.HEART),
  new Case("I7",NT,"SA CA CK CQ CJ C10 C8 DA DK JK","S2 H2 H3",Trump.CLUB),
  new Case("I8",NT,"SA HQ HJ H10 H8 CQ CJ C10 C8 JK","D2 D3 D4",Trump.CLUB),
  new Case("U-A",NT,"S10 S9 S7 S5 S3 S2 HA H8 H6 JK","D2 D3 D4",Trump.SPADE),
  new Case("U-B",NT,"SJ S10 S9 S7 S5 S3 HA H8 H6 JK","D2 D3 D4",Trump.SPADE),
  new Case("U-E",NT,"SA CQ CJ C10 C8 C6 HA H8 H6 JK","D2 D3 D4",Trump.CLUB)
 );
 static void set(String key,boolean on){System.setProperty(P+key,Boolean.toString(on));}
 static void policy(String arm) {
  boolean phase=!arm.equals("A");
  set("declarerEarlyLossTimingExtended",phase);
  set("noTrumpMainControlMightyCall",phase);
  set("mightyFriendLateWinnerManagement",phase);
  set("noTrumpMainFirstMightyCall",false);
  set("noTrumpOrdinaryRaiseProof",arm.equals("C")||arm.equals("E"));
  var extra=System.getProperty("b0906.extra","");
  if(!extra.isEmpty())System.setProperty(extra,Boolean.toString(arm.equals("D")||arm.equals("E")));
 }
 static List<PublicBid> auction(Case h){
  var out=new ArrayList<PublicBid>();out.add(new PublicBid(SELF,new BidOffer(h.award())));
  for(int i=1;i<5;i++)out.add(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
  return out;
 }
 static PreparationPlan select(Case h,List<Card> seen,String arm,boolean sampled, boolean fullClock) {
  policy(arm);
  var planner=fullClock?new PreparationPlanner(PreparedRoundEvaluator.withResearchClock(()->0)):new PreparationPlanner();
  var award=h.award(); var view=new DiscardView(SELF,award,seen,auction(h));
  long t=System.nanoTime();
  PreparationPlan p;
  if(arm.equals("hold")||arm.equals("rise")||arm.equals("suit")){
   var exact=arm.equals("hold")?award:new Bid(award.points()+(arm.equals("rise")?1:2),arm.equals("suit")?h.suit():Trump.NO_TRUMP);
   p=planner.chooseSampledKeeping(new DiscardView(SELF,exact,seen,auction(h)));
  } else p=sampled?planner.chooseSampledConfirmed(view,List.of(award)):planner.choose(view,award,List.of(award));
  System.out.println("PLAN\t"+h.id()+"\t"+sampled+"\t"+fullClock+"\t"+arm+"\t"+((System.nanoTime()-t)/1e6)+"\t"+p.contract()+"\t"+p.friend()+"\t"+p.discarded()+"\t"+p.openingLead()+"\t"+p.secondLead()+"\t"+p.reason());
  return p;
 }
 public static void main(String[] args) {
  var h=CASES.stream().filter(x->x.id().equals(args[0])).findFirst().orElseThrow();
  int draws=Integer.parseInt(args[1]);
  boolean sampled=args[2].equals("quick"),fullClock=args.length>3&&args[3].equals("fixed");
  var log=Logger.getLogger("mighty.ai.contract");
  log.setUseParentHandlers(false);log.setLevel(Level.FINE);
  var handler=new Handler(){public void publish(LogRecord r){String m=r.getMessage();if(m.startsWith("PREPARED_UPGRADE_CONFIRM")||m.startsWith("INSUFFICIENT_PAIRED_EVIDENCE")||m.startsWith("NO_COMPLETED_SAMPLE")||m.startsWith("AFTER_KITTY")||m.startsWith("FINAL_SIDE_RESOLUTION")) System.out.println("TRACE\t"+h.id()+"\t"+sampled+"\t"+m);}
    public void flush(){}public void close(){}};
  handler.setLevel(Level.FINE);log.addHandler(handler);
  var ten=CardParser.parseList(h.ten());var kitty=CardParser.parseList(h.kitty());var seen=new ArrayList<Card>(ten);seen.addAll(kitty);
  var pool=DeckFactory.create().stream().filter(c->!seen.contains(c)).toList();
  var plans=new LinkedHashMap<String,PreparationPlan>();
  var arms=new ArrayList<>(List.of("A","B","C","hold","rise","suit"));
  if(!System.getProperty("b0906.extra","").isEmpty()) arms.addAll(List.of("D","E"));
  for(var arm:arms){
   try(var ledger=ChipEvaluation.bind(TABLE,SELF)){plans.put(arm,select(h,seen,arm,sampled,fullClock));}
  }
  var player=sampled?new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial):RoundService.strategic();
  for(int i=0;i<draws;i++){
   long seed=232311000L+4099L*h.id().hashCode()+i;
   var unknown=new ArrayList<Card>(pool);Collections.shuffle(unknown,new Random(seed));
   Map<String,String> cache=new HashMap<>();
   for(var e:plans.entrySet()){
    var arm=e.getKey();var p=e.getValue();policy(arm.equals("A")?"A":"B"); // B09-06 affects preparation only
    var k=List.of(p,arm.equals("A")).toString();
    if(!cache.containsKey(k)){
     var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(SELF,ten);for(int j=1;j<5;j++)hands.put(SEATS.get(j),List.copyOf(unknown.subList((j-1)*10,j*10)));
     try(var ledger=ChipEvaluation.bind(TABLE,SELF);var draw=ChipEvaluation.withDraw(hands,kitty)){
      var r=PreparedRoundEvaluator.createRound(ten,h.award(),kitty,unknown,auction(h));r.takeKitty(SELF);
      PreparedRoundEvaluator.applyPreparation(r,p);var x=player.playToEnd(r);
      var proj=ChipEvaluation.projection(x,r.friendSelection().orElseThrow()==SpecialFriend.NONE,SELF);
      cache.put(k,String.join("\t",x.contract().toString(),r.friendSelection().orElseThrow().toString(),Integer.toString(x.teamPoints()),Boolean.toString(x.succeeded()),Boolean.toString(x.teamPoints()<=x.contract().points()-10),Integer.toString(proj.immediate()),Integer.toString(proj.nominal()),hands.toString(),kitty.toString(),p.discarded().toString(),r.history().toString()));
     }
    }
    System.out.println("PLAY\t"+h.id()+"\t"+sampled+"\t"+fullClock+"\t"+seed+"\t"+arm+"\t"+cache.get(k));
   }
   System.out.flush();
  }
 }
}
