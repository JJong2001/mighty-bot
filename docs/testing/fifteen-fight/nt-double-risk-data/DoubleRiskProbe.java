package mighty.ai.preparation;
import java.util.*;
import java.util.logging.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.round.*;
import mighty.model.*;
public class DoubleRiskProbe {
 static final Seat ME=new Seat(0);
 static final List<Seat> SEATS=List.of(ME,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
 static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
 static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(ME,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
 static final Bid AWARD=new Bid(16,Trump.NO_TRUMP), N17=new Bid(17,Trump.NO_TRUMP), D19=new Bid(19,Trump.DIAMOND);
 static final List<Card> MUD=CardParser.parseList("D2 D3 D4");
 static final List<String> CASES=List.of("SQ SJ S10 S8 S6 S4 HA H8 H6 JK","CQ CJ C10 C8 C6 C4 HA H8 H6 JK","CQ CJ C10 C8 C6 HA H8 H6 SA JK","CQ CJ C10 C8 HQ HJ H10 H8 SA JK","CA CK CQ C8 C6 C4 HA H8 H6 JK");
 static List<PublicBid> auction(){var a=new ArrayList<PublicBid>();a.add(new PublicBid(ME,new BidOffer(AWARD)));for(int i=1;i<5;i++)a.add(new PublicBid(SEATS.get(i),BidPass.INSTANCE));return a;}
 static List<Card> seen(List<Card> h){var all=new ArrayList<>(h);all.addAll(MUD);return all;}
 static PreparationPlan fixed(Bid b,String card){return new PreparationPlan(b,MUD,new CardFriend(CardParser.parse("SA")),"study",Optional.of((StandardCard)CardParser.parse(card))).withExactFriend();}
 static void audit(int k){
  var hand=CardParser.parseList(CASES.get(k));var v=new DiscardView(ME,AWARD,seen(hand),auction());var e=new DiscardPlanExplorer();var order=DiscardPlanExplorer.preference(v);
  for(boolean sampled:List.of(false,true)){
   var cs=sampled?e.sampledCandidates(v,AWARD):e.explore(v,AWARD);
   System.out.println("CASE "+k+" sampled="+sampled+" total="+cs.size());
   for(var b:List.of(AWARD,N17,new Bid(18,Trump.SPADE),new Bid(18,Trump.CLUB),new Bid(20,Trump.NO_TRUMP))){
    var list=cs.stream().filter(c->c.plan().contract().equals(b)).sorted(order).toList();
    System.out.println("COUNT "+b+" n="+list.size()+" sideMighty="+list.stream().filter(c->c.plan().friend().equals(new CardFriend(CardParser.parse("SA")))&&c.plan().openingLead().filter(x->x.suit()==Suit.CLUB).isPresent()).count());
    list.stream().limit(3).forEach(c->System.out.println("CAND "+c.plan()+" losses="+c.estimatedLosses()));
   }
  }
  try(var l=ChipEvaluation.bind(TABLE,ME)){var p=new PreparationPlanner();System.out.println("LIVE "+k+" "+p.choose(v,AWARD,List.of(AWARD)));System.out.println("QUICK "+k+" "+p.chooseSampledConfirmed(v,List.of(AWARD)));}
 }
 static void replay(int k,int n,boolean live){
  var hand=CardParser.parseList(CASES.get(k));var all=seen(hand);var v=new DiscardView(ME,AWARD,all,auction());var e=new DiscardPlanExplorer();var plans=new LinkedHashMap<String,PreparationPlan>();
  try(var l=ChipEvaluation.bind(TABLE,ME)){
    var p=new PreparationPlanner();plans.put("auto",p.choose(v,AWARD,List.of(AWARD)));
    var cs=e.candidatesForContract(v,AWARD,D19);
    cs.stream().min(DiscardPlanExplorer.preference(v)).map(DiscardPlanExplorer.Candidate::plan).ifPresent(x->plans.put("19D",x));
    plans.put("17N_side",fixed(N17,hand.stream().filter(c->c instanceof StandardCard s&&s.suit()==Suit.CLUB).min(Comparator.comparingInt(c->((StandardCard)c).rank().value())).orElseThrow().toCode()));
    plans.put("17N_main",fixed(N17,hand.stream().filter(c->c instanceof StandardCard s&&s.suit()==Suit.DIAMOND).min(Comparator.comparingInt(c->((StandardCard)c).rank().value())).orElseThrow().toCode())); plans.put("19D_fixed",fixed(D19,hand.stream().filter(c->c instanceof StandardCard s&&s.suit()==Suit.CLUB).min(Comparator.comparingInt(c->((StandardCard)c).rank().value())).orElseThrow().toCode()));
  }
  plans.forEach((id,p)->System.out.println("PLAN "+k+" "+id+" "+p));
  var pool=DeckFactory.create().stream().filter(c->!all.contains(c)).toList();var svc=live?RoundService.strategic():new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
  for(int i=0;i<n;i++){
   var cards=new ArrayList<>(pool);Collections.shuffle(cards,new Random(22132500L+i+1000*k));var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,hand);for(int s=1;s<5;s++)hands.put(SEATS.get(s),List.copyOf(cards.subList((s-1)*10,s*10)));
   for(var arm:plans.entrySet())try(var l=ChipEvaluation.bind(TABLE,ME);var d=ChipEvaluation.withDraw(hands,MUD)){
    var p=arm.getValue();var r=RoundState.start(ORDER,new BiddingResult(ME,AWARD),hands,MUD,auction());r.takeKitty(ME);PreparedRoundEvaluator.applyPreparation(r,p);while(r.phase()!=GamePhase.FINISHED)svc.advance(r);
    var x=r.result().orElseThrow();var chips=ChipEvaluation.projection(x,p.friend()==SpecialFriend.NONE,ME).immediate();System.out.println("PLAY\t"+k+"\t"+i+"\t"+arm.getKey()+"\t"+chips+"\t"+x.teamPoints()+"\t"+x.succeeded()+"\t"+r.history());
   }
  }
 }
 public static void main(String[] args){
  var log=Logger.getLogger("mighty.ai.contract");log.setLevel(Level.FINE);log.setUseParentHandlers(false);var h=new Handler(){public void publish(LogRecord r){String m=r.getMessage();if(m.startsWith("FINAL_SETTLEMENT")||m.startsWith("PROVISIONAL_BEST")||m.startsWith("FINAL_PREPARATION")||m.startsWith("PREPARED_UPGRADE_CONFIRM"))System.out.println("TRACE "+m);}public void flush(){}public void close(){}};h.setLevel(Level.FINE);log.addHandler(h);
  if(args.length==0){for(int k=0;k<CASES.size();k++)audit(k);} else replay(Integer.parseInt(args[0]),Integer.parseInt(args[1]),args.length>2);
 }
}
