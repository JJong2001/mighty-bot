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

/** Paired post-kitty preparation study. Each plan sees only its own thirteen. */
public class B0901RReplay {
  static final Seat SELF = new Seat(0);
  static final List<Seat> SEATS=List.of(SELF,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,
      Map.of(SELF,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  static final Bid NT=new Bid(16,Trump.NO_TRUMP), UP=new Bid(17,Trump.NO_TRUMP);
  static final String OPT=WeakNoTrumpRecoveryAlternatives.OPTION;
  static final String PREFIX="mighty.experimental.";
  static final String[] PHASE1={"declarerEarlyLossTimingExtended","noTrumpMainControlMightyCall","mightyFriendLateWinnerManagement"};
  static final RoundService LIVE=RoundService.strategic();
  static final RoundService QUICK=new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
  record Hand(String id, String initial, String kitty, Trump trump, String judgment) {
    List<Card> first(){return CardParser.parseList(initial);}
    List<Card> mud(){return CardParser.parseList(kitty);}
    List<Card> seen(){var l=new ArrayList<>(first());l.addAll(mud());return List.copyOf(l);}
    Bid suited(){return new Bid(18,trump);}
  }
  static final List<Hand> CASES=List.of(
      new Hand("A","S10 S9 S7 S5 S3 S2 HA H8 H6 JK","D2 C3 C4",Trump.SPADE,"18S"),
      new Hand("B","SJ S10 S9 S7 S5 S3 HA H8 H6 JK","D2 C3 C4",Trump.SPADE,"unknown"),
      new Hand("C","SQ SJ S10 S8 S6 S4 HA H8 H6 JK","D2 C3 C4",Trump.SPADE,"16NT"),
      new Hand("D","CQ CJ C10 C8 C6 C4 HA H8 H6 JK","D2 D3 S4",Trump.CLUB,"16NT"),
      new Hand("E","SA CQ CJ C10 C8 C6 HA H8 H6 JK","D2 D3 S4",Trump.CLUB,"16NT-CA"),
      new Hand("F","SA HQ HJ H10 H8 CQ CJ C10 C8 JK","D2 D3 D4",Trump.CLUB,"suit"),
      new Hand("N1","D10 D9 D7 D5 D3 D2 CA C9 C6 JK","H2 S3 S4",Trump.DIAMOND,"unknown"),
      new Hand("N2","H10 H9 H7 H5 H3 H2 DA D8 D6 JK","C2 S3 S4",Trump.HEART,"unknown"),
      new Hand("N3","SQ S10 S9 S7 S5 S3 HK H8 H6 JK","C2 D3 D5",Trump.SPADE,"unknown"),
      new Hand("N4","SA DK D10 D8 D6 HK HJ H9 H7 JK","C2 C3 C4",Trump.HEART,"unknown"),
      new Hand("N5","SA DQ DJ D8 D5 CK C10 C8 C3 JK","H2 H3 H4",Trump.CLUB,"unknown"),
      new Hand("N6","HA HK HQ H9 H3 CQ C8 C5 S4 JK","C2 D3 D5",Trump.HEART,"normal"),
      new Hand("N7","SA CA CK CQ CJ C8 C7 D9 D3 JK","H2 S3 D4",Trump.CLUB,"normal"),
      new Hand("N8","SA SQ SJ S9 S7 S5 C9 C7 C3 JK","H2 D4 D6",Trump.SPADE,"unknown"));
  static List<PublicBid> auction(){
    var a=new ArrayList<PublicBid>(); a.add(new PublicBid(SELF,new BidOffer(NT)));
    for(int s=1;s<5;s++)a.add(new PublicBid(SEATS.get(s),BidPass.INSTANCE)); return List.copyOf(a);
  }
  static void phase(boolean active){for(String s:PHASE1)System.setProperty(PREFIX+s,Boolean.toString(active));}
  static void option(boolean active){System.setProperty(OPT,Boolean.toString(active));}
  static boolean auditAll;
  static PreparationPlan plan(Hand h,String arm,boolean live){
    var view=new DiscardView(SELF,NT,h.seen(),auction());
    var planner=new PreparationPlanner();
    try(var ledger=ChipEvaluation.bind(TABLE,SELF)) {
      if(arm.equals("A")||arm.equals("B")||arm.equals("D")||arm.equals("E")){
        phase(!arm.equals("A")); option(arm.equals("D")||arm.equals("E"));
        long start=System.nanoTime();
        var p=live?planner.choose(view,NT,List.of(NT)):planner.chooseSampledConfirmed(view,List.of(NT));
        System.out.println("PREP\t"+h.id()+"\t"+live+"\t"+arm+"\t"+(System.nanoTime()-start)/1e6+"\t"+p);
        return p;
      }
      phase(true);option(false);
      if(arm.equals("namedCA")||arm.equals("namedCA-first")){
        if(!h.id().equals("E")) throw new IllegalArgumentException("E only");
        var p=new PreparationPlan(NT,h.mud(),new CardFriend(CardParser.parse("CA")),
            "diagnostic named ordinary friend",
            Optional.of((StandardCard)CardParser.parse(arm.equals("namedCA")?"HA":"C6")),
            arm.equals("namedCA")?Optional.of((StandardCard)CardParser.parse("C6")):Optional.empty(),
            Optional.empty(),Optional.empty(),true);
        System.out.println("PREP\t"+h.id()+"\t"+live+"\t"+arm+"\t0\t"+p);
        return p;
      }
      Bid target=switch(arm){case "hold16"->NT;case "up17"->UP;case "18"->h.suited();
        case "18H"->new Bid(18,Trump.HEART);default->throw new IllegalArgumentException(arm);};
      long start=System.nanoTime();
      var forcedView=new DiscardView(SELF,target,h.seen(),auction());
      PreparationPlan p;
      if(live){
        var exp=new DiscardPlanExplorer();
        var cs=exp.candidatesForContract(forcedView,target,target).stream()
            .sorted(DiscardPlanExplorer.preference(forcedView))
            .map(DiscardPlanExplorer.Candidate::plan).filter(c->c.publicReturn().isEmpty()).toList();
        if(cs.isEmpty())p=planner.chooseSampledKeeping(forcedView);
        else p=new PreparedRoundEvaluator().chooseDiscard(List.of(NT),h.seen(),cs,auction());
      }else p=planner.chooseSampledKeeping(forcedView);
      if(!p.contract().equals(target))throw new IllegalStateException("forced plan changed target "+p);
      System.out.println("PREP\t"+h.id()+"\t"+live+"\t"+arm+"\t"+(System.nanoTime()-start)/1e6+"\t"+p);
      return p;
    }
  }
  static void counts(Hand h){
    var view=new DiscardView(SELF,NT,h.seen(),auction());
    System.out.println("HAND\t"+h.id()+"\t"+h.initial+"\t"+h.kitty+"\t"+h.judgment);
    var e=WeakNoTrumpRecoveryAlternatives.exposure(h.first(),h.mud());
    System.out.println("EXPOSURE\t"+h.id()+"\t"+e);
    for(boolean on:List.of(false,true))for(boolean sampled:List.of(false,true)){
      phase(true);option(on);var exp=new DiscardPlanExplorer();
      var cs=sampled?exp.sampledCandidates(view,NT):exp.explore(view,NT);
      System.out.println("COUNT\t"+h.id()+"\t"+on+"\t"+sampled+"\t"+cs.size()+"\t"+
          cs.stream().filter(c->c.plan().contract().equals(h.suited())).count()+"\t"+
          cs.stream().filter(DiscardPlanExplorer.Candidate::requiresPairedRecovery).count());
      cs.stream().filter(DiscardPlanExplorer.Candidate::requiresPairedRecovery)
          .forEach(c->System.out.println("RECOVERY\t"+h.id()+"\t"+sampled+"\t"+c.describe()));
    }
  }
  static String run(Hand h,PreparationPlan p,boolean live,Map<Seat,List<Card>> hands, String arm){
    phase(!arm.equals("A")); option(arm.equals("D")||arm.equals("E"));
    try(var ledger=ChipEvaluation.bind(TABLE,SELF);var draw=ChipEvaluation.withDraw(hands,h.mud())){
      var r=RoundState.start(ORDER,new BiddingResult(SELF,NT),hands,h.mud(),auction());
      r.takeKitty(SELF); PreparedRoundEvaluator.applyPreparation(r,p);
      while(r.phase()!=GamePhase.FINISHED)(live?LIVE:QUICK).advance(r);
      var x=r.result().orElseThrow();
      var chips=ChipEvaluation.projection(x,r.friendSelection().orElseThrow()==SpecialFriend.NONE,SELF).immediate();
      return x.contract()+"\t"+r.friendSelection().orElseThrow()+"\t"+x.teamPoints()+"\t"+x.succeeded()+"\t"
          +(x.teamPoints()<=x.contract().points()-10)+"\t"+chips+"\t"+r.history();
    }
  }
  static void study(Hand h,int draws,boolean live,String[] arms,long seedBase,boolean reuseOld){
    counts(h);
    var plans=new LinkedHashMap<String,PreparationPlan>();for(String arm:arms)plans.put(arm,plan(h,arm,live));
    var unseen=DeckFactory.create().stream().filter(c->!h.seen().contains(c)).toList();
    for(int i=0;i<draws;i++){
      long seed=reuseOld?127360001L+4099L*"T6-H86".hashCode()+i:seedBase+4099L*h.id().hashCode()+i;
      var pool=new ArrayList<>(unseen); Collections.shuffle(pool,new Random(seed));
      var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(SELF,h.first());
      for(int s=1;s<5;s++)hands.put(SEATS.get(s),List.copyOf(pool.subList((s-1)*10,s*10)));
      // Cache only identical plan AND policy setting. Preparation option itself
      // has no play effect; phase-one policy remains part of the cache key.
      var records=new HashMap<String,String>();
      for(var item:plans.entrySet()){
        String arm=item.getKey(), key=(arm.equals("A")?"legacy":"phase1")+item.getValue();
        String row=records.computeIfAbsent(key,k->run(h,item.getValue(),live,hands,arm));
        System.out.println("PLAY\t"+h.id()+"\t"+live+"\t"+seed+"\t"+arm+"\t"+row);
      }
      System.out.flush();
    }
  }
  public static void main(String[] args){
    int draws=Integer.parseInt(args[0]); boolean live=args[1].equals("live");
    String selected=args.length>2?args[2]:"all";
    String[] arms=(args.length>3?args[3]:"A,B,D,hold16,up17,18").split(",");
    long seedBase=args.length>4?Long.parseLong(args[4]):397330001L;
    boolean old=args.length>5&&args[5].equals("old");
    var logger=Logger.getLogger("mighty.ai.contract"); logger.setUseParentHandlers(false);logger.setLevel(Level.FINE);
    var handler=new Handler(){
      public void publish(LogRecord r){
        String m=r.getMessage();
        if(m.startsWith("FINAL_SETTLEMENT")||m.startsWith("SAMPLED_FINALISTS")||m.startsWith("PREPARED_UPGRADE")||
            m.startsWith("INSUFFICIENT_PAIRED")||m.startsWith("FINAL_PREPARATION")||m.startsWith("NO_COMPLETED_SAMPLE"))
          System.out.println("TRACE\t"+m);
      }
      public void flush(){}public void close(){}
    }; handler.setLevel(Level.FINE); logger.addHandler(handler);
    for(var h:CASES) if(selected.equals("all")||Arrays.asList(selected.split(",")).contains(h.id()))
      study(h,draws,live,arms,seedBase,old);
  }
}
