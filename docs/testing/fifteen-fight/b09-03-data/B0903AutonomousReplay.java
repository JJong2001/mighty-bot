package mighty.ai.preparation;
import java.util.*;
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
public class B0903AutonomousReplay {
 static final Seat ME=new Seat(0);
 static final List<Seat> SEATS=List.of(ME,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
 static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
 static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(ME,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
 static final List<Card> HAND=CardParser.parseList("SA D5 CA CK HA HQ HJ H10 H2 JK"), MUD=CardParser.parseList("D2 S2 C2");
 static final Bid H17=new Bid(17,Trump.HEART), N17=new Bid(17,Trump.NO_TRUMP), N20=new Bid(20,Trump.NO_TRUMP);
 static final List<Card> SEEN=new ArrayList<>(HAND);
 static {SEEN.addAll(MUD);}
 static List<PublicBid> auction(Bid bid){var a=new ArrayList<PublicBid>(); a.add(new PublicBid(ME,new BidOffer(bid)));for(int i=1;i<5;i++)a.add(new PublicBid(SEATS.get(i),BidPass.INSTANCE));return a;}
 static PreparationPlan fixed(Bid b,FriendSelection f,String card,Optional<Suit> ret){return new PreparationPlan(b,MUD,f,"study",Optional.of((StandardCard)CardParser.parse(card)),Optional.empty(),ret).withExactFriend();}
 static void trace(Bid award){
  var a=auction(award); var v=new DiscardView(ME,award,SEEN,a); var e=new DiscardPlanExplorer();
  var options=e.explore(v,award);
  System.out.println("AWARD "+award+" legal NT17="+ContractChangeRules.canChange(award,award,N17,GamePhase.DISCARD));
  for(var b:List.of(H17,N17,N20)){
   var list=options.stream().filter(c->c.plan().contract().equals(b)).toList();
   System.out.println("COUNT "+b+" all="+list.size()+" solo="+list.stream().filter(c->c.plan().friend()==SpecialFriend.NONE).count()+" DA="+list.stream().filter(c->c.plan().friend().equals(new CardFriend(CardParser.parse("DA")))).count()+" signal="+list.stream().filter(c->c.plan().publicReturn().isPresent()).count());
   list.stream().sorted(DiscardPlanExplorer.preference(v)).limit(4).forEach(c->System.out.println("OPTION "+c.plan()+" losses="+c.estimatedLosses()));
  }
  try(var l=ChipEvaluation.bind(TABLE,ME)){var p=new PreparationPlanner();System.out.println("LIVE "+award+" "+p.choose(v,award,List.of(award)));System.out.println("QUICK "+award+" "+p.chooseSampledConfirmed(v,List.of(award)));}
 }
 static void replay(int n,boolean live){
  var ps=new LinkedHashMap<String,PreparationPlan>();
  List<Card> discard=CardParser.parseList("C2 D2 D5");
  ps.put("old_auto",new PreparationPlan(H17,discard,SpecialFriend.NONE,"CONCEDE",Optional.of((StandardCard)CardParser.parse("S2"))).withExactFriend());
  ps.put("new_auto",new PreparationPlan(N20,discard,SpecialFriend.FIRST_TRICK,"LONG_MAIN_FULL_RETURN",Optional.of((StandardCard)CardParser.parse("S2")),Optional.empty(),Optional.of(Suit.HEART)).withExactFriend());
  var pool=DeckFactory.create().stream().filter(c->!SEEN.contains(c)).toList();
  var svc=live?RoundService.strategic():new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
  for(int i=0;i<n;i++){
   var cards=new ArrayList<>(pool);Collections.shuffle(cards,new Random(22132000L+i));var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,HAND);for(int s=1;s<5;s++)hands.put(SEATS.get(s),List.copyOf(cards.subList((s-1)*10,s*10)));
   for(var arm:ps.entrySet()){
    var p=arm.getValue();var awarded=H17;
    try(var l=ChipEvaluation.bind(TABLE,ME);var d=ChipEvaluation.withDraw(hands,MUD)){
     var r=RoundState.start(ORDER,new BiddingResult(ME,awarded),hands,MUD,auction(awarded));r.takeKitty(ME);PreparedRoundEvaluator.applyPreparation(r,p);
     while(r.phase()!=GamePhase.FINISHED)svc.advance(r);
     var res=r.result().orElseThrow();var chips=ChipEvaluation.projection(res,p.friend()==SpecialFriend.NONE,ME).immediate();
     System.out.println("PLAY\t"+i+"\t"+arm.getKey()+"\t"+chips+"\t"+res.teamPoints()+"\t"+res.succeeded()+"\t"+r.history());
    }
   }
  }
 }
 public static void main(String[] args){if(args.length>0){replay(Integer.parseInt(args[0]),args.length>1);return;} for(var award:List.of(H17,new Bid(16,Trump.HEART),new Bid(16,Trump.NO_TRUMP),N17))trace(award);}
}
