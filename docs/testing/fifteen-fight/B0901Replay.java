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

public final class B0901Replay {
  static final Seat SELF=new Seat(0);
  static final List<Seat> SEATS=List.of(SELF,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(SELF,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  static final Bid NT=new Bid(16,Trump.NO_TRUMP), SUIT=new Bid(18,Trump.SPADE);
  static final CardFriend MIGHTY=new CardFriend(CardParser.parse("SA"));
  record Hand(String id,String kept,String kitty,boolean contested) {}
  static final List<Hand> CASES=List.of(
      new Hand("T6-H86","S10 S9 S7 S5 S3 S2 HA H8 H6 JK","D2 C3 C4",false),
      new Hand("T6-H86-bid","S10 S9 S7 S5 S3 S2 HA H8 H6 JK","D2 C3 C4",true),
      new Hand("T6-ace-kitty","S10 S9 S8 S7 S6 S2 HA H8 H6 JK","CA D3 C2",false),
      new Hand("T6-honor-kitty","S10 S9 S8 S7 S5 S3 HA H8 H6 JK","SK D3 D5",false),
      new Hand("T6-blocked","S10 S8 S6 S5 S3 S2 HA H8 H6 JK","D7 C6 C2",false),
      new Hand("T6-friend-ace","S10 S8 S6 S5 S3 S2 HA H8 H6 JK","DA C6 C2",false),
      new Hand("strong-heart","HA HK HQ H9 H3 CQ C8 C5 S4 JK","C2 D3 D5",false),
      new Hand("strong-spade","SA SK SQ SJ S9 S7 HA H8 H6 JK","D2 C3 C4",false));
  static List<Card> kept(Hand h){return CardParser.parseList(h.kept());}
  static List<Card> kitty(Hand h){return CardParser.parseList(h.kitty());}
  static List<Card> seen(Hand h){var cards=new ArrayList<>(kept(h)); cards.addAll(kitty(h));return List.copyOf(cards);}
  static List<PublicBid> auction(Hand h){
    var entries=new ArrayList<PublicBid>();
    if(h.contested())entries.add(new PublicBid(SEATS.get(4),new BidOffer(new Bid(16,Trump.HEART))));
    entries.add(new PublicBid(SELF,new BidOffer(NT)));
    for(int i=1;i<5;i++)entries.add(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
    return List.copyOf(entries);
  }
  static StandardCard c(String name){return (StandardCard)CardParser.parse(name);}
  static PreparationPlan exact(Hand h, String first, String second){
    return new PreparationPlan(NT,kitty(h),MIGHTY,"fixed request",
        Optional.of(c(first)),Optional.ofNullable(second).map(B0901Replay::c),
        Optional.empty(),Optional.empty(),true);
  }
  static PreparationPlan select(Hand h,String mode){
    var d=new DiscardView(SELF,NT,seen(h),auction(h));
    var p=new PreparationPlanner();
    try(var ledger=ChipEvaluation.bind(TABLE,SELF)){
      return switch(mode){
        case "fast" -> p.chooseSampled(d,List.of(NT));
        case "fastconfirmed" -> p.chooseSampledConfirmed(d,List.of(NT));
        case "forced18" -> p.choose(new DiscardView(SELF,SUIT,seen(h),auction(h)),NT,List.of(NT,SUIT));
        case "forced18fast" -> p.chooseSampledKeeping(new DiscardView(SELF,SUIT,seen(h),auction(h)));
        case "hold16" -> p.chooseSampledKeeping(d);
        default -> p.choose(d,NT,List.of(NT));
      };
    }
  }
  static void audit(Hand h){
    var view=new DiscardView(SELF,NT,seen(h),auction(h));
    var e=new DiscardPlanExplorer();
    var pref=DiscardPlanExplorer.preference(view);
    for(boolean sampled:List.of(false,true)){
      var cs=sampled?e.sampledCandidates(view,NT):e.explore(view,NT);
      System.out.println("COUNT\t"+h.id()+"\t"+sampled+"\t"+cs.size()+"\t"+cs.stream().filter(x->x.plan().contract().equals(SUIT)).count());
      cs.stream().filter(x->x.plan().contract().equals(NT)||x.plan().contract().equals(SUIT)).sorted(pref)
          .forEach(x->System.out.println("CANDIDATE\t"+h.id()+"\t"+sampled+"\t"+x.describe()));
    }
    for(var mode:List.of("live","fast","fastconfirmed","hold16","forced18","forced18fast")){
      long t=System.nanoTime();
      var p=select(h,mode);
      System.out.println("SELECT\t"+h.id()+"\t"+mode+"\t"+((System.nanoTime()-t)/1_000_000)+"\t"+p);
    }
  }
  static void replay(Hand h, int draws, boolean live){
    var ps=new LinkedHashMap<String,PreparationPlan>();
    ps.put("auto",select(h,live?"live":"fastconfirmed"));
    ps.put("hold16",select(h,"hold16"));
    ps.put("H6",exact(h,"H6",null));
    ps.put("Direct",exact(h,h.kept().contains("S2")?"S2":"S3",null));
    ps.put("Main",exact(h,"HA",h.kept().contains("S2")?"S2":"S3"));
    var suit=select(h,live?"forced18":"forced18fast");
    if(!suit.contract().equals(SUIT))suit=select(h,"forced18fast");
    ps.put("18S",suit);
    var unseen=DeckFactory.create().stream().filter(card->!seen(h).contains(card)).toList();
    var strategic=RoundService.strategic();
    var quick=new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
    for(int i=0;i<draws;i++){
      long seed=127360001L+4099L*h.id().hashCode()+i;
      var pool=new ArrayList<>(unseen);Collections.shuffle(pool,new Random(seed));
      var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(SELF,kept(h));
      for(int seat=1;seat<5;seat++)hands.put(SEATS.get(seat),List.copyOf(pool.subList((seat-1)*10,seat*10)));
      var cache=new HashMap<PreparationPlan,String>();
      for(var arm:ps.entrySet()){
        if(!cache.containsKey(arm.getValue())){
          var p=arm.getValue();
          try(var ledger=ChipEvaluation.bind(TABLE,SELF);var draw=ChipEvaluation.withDraw(hands,kitty(h))){
            var r=RoundState.start(ORDER,new BiddingResult(SELF,NT),hands,kitty(h),auction(h));
            r.takeKitty(SELF);PreparedRoundEvaluator.applyPreparation(r,p);
            while(r.phase()!=GamePhase.FINISHED)(live?strategic:quick).advance(r);
            var x=r.result().orElseThrow();
            var chips=ChipEvaluation.projection(x,r.friendSelection().orElseThrow()==SpecialFriend.NONE,SELF).immediate();
            var record=x.contract()+"\t"+r.friendSelection().orElseThrow()+"\t"+x.teamPoints()+"\t"+x.succeeded()+"\t"+
                (x.teamPoints()<=x.contract().points()-10)+"\t"+chips+"\t"+r.history();
            cache.put(p,record);
          }
        }
        System.out.println("PLAY\t"+h.id()+"\t"+live+"\t"+seed+"\t"+arm.getKey()+"\t"+cache.get(arm.getValue()));
      }
      System.out.flush();
    }
  }
  public static void main(String[] args){
    var h=CASES.stream().filter(x->x.id().equals(args[0])).findFirst().orElseThrow();
    if(args.length>1){
      replay(h,Integer.parseInt(args[1]),args.length>2&&args[2].equals("live"));
      return;
    }
    var logger=Logger.getLogger("mighty.ai.contract");
    logger.setUseParentHandlers(false);logger.setLevel(Level.FINE);
    var handler=new Handler(){
      public void publish(LogRecord r){
        String m=r.getMessage();
        if(m.startsWith("AFTER_KITTY")||m.startsWith("FINAL_SETTLEMENT")||
            m.contains("PAIRED_EVIDENCE")||m.startsWith("SAMPLED_FINALISTS")||
            m.startsWith("PREPARED_UPGRADE")||m.startsWith("FINAL_PREPARATION")||
            m.startsWith("NO_COMPLETED_SAMPLE"))
          System.out.println("TRACE\t"+m);
      }
      public void flush(){}
      public void close(){}
    };
    handler.setLevel(Level.FINE);logger.addHandler(handler);
    audit(h);
  }
}
