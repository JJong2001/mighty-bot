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

/** S06 legal fixed-play settlement sensitivity and separate public-ledger dynamic study. */
public final class S06Replay {
  static final Seat ME=new Seat(0);
  static final List<Seat> SEATS=List.of(ME,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final Bid N16=new Bid(16,Trump.NO_TRUMP),N17=new Bid(17,Trump.NO_TRUMP),N18=new Bid(18,Trump.NO_TRUMP),N20=new Bid(20,Trump.NO_TRUMP),C20=new Bid(20,Trump.CLUB);
  static final List<Card> REP=CardParser.parseList("SA D2 HA CA CK CQ CJ CT C9 JK"), KIT=CardParser.parseList("D3 D4 S2");
  static final long ARCHIVE=98412978L;
  static final RoundService LIVE=RoundService.strategic(),QUICK=new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
  static final LinkedHashMap<String,int[]> CASH=new LinkedHashMap<>();
  static { CASH.put("equal",new int[]{40,40,40,40,40}); CASH.put("near",new int[]{38,42,43,37,40}); CASH.put("oneLow",new int[]{40,4,52,52,52}); CASH.put("twoLow",new int[]{40,3,7,75,75}); CASH.put("richOpponent",new int[]{40,100,20,20,20}); CASH.put("lowDeclarer",new int[]{4,49,49,49,49}); }
  record Deal(Map<Seat,List<Card>> hands,List<Card> kitty){}
  record Route(String id,Bid target,List<Card> buried,FriendSelection friend,StandardCard lead,boolean signal){}
  static StandardCard card(String c){return (StandardCard)CardParser.parseList(c).get(0);}
  static ChipEvaluation.Table table(int[] balances,int pot){var m=new LinkedHashMap<Seat,Integer>(); for(int i=0;i<5;i++)m.put(SEATS.get(i),balances[i]);return new ChipEvaluation.Table(SEATS,m,pot);}
  static Deal fresh(List<Card> own,List<Card> kitty,long seed){var pool=new ArrayList<>(DeckFactory.create());pool.removeAll(own);pool.removeAll(kitty);Collections.shuffle(pool,new Random(seed));var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,own);for(int i=1;i<5;i++)hands.put(SEATS.get(i),List.copyOf(pool.subList((i-1)*10,i*10)));return new Deal(hands,kitty);}
  static Deal exact(){var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(ARCHIVE));var own=List.copyOf(deck.subList(0,10));var rest=new ArrayList<>(deck.subList(10,53));Collections.shuffle(rest,new Random(ARCHIVE*21803));var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,own);for(int i=1;i<5;i++)hands.put(SEATS.get(i),List.copyOf(rest.subList((i-1)*10,i*10)));return new Deal(hands,List.copyOf(rest.subList(40,43)));}
  static List<PublicBid> bids(boolean archive){var a=new ArrayList<PublicBid>();a.add(new PublicBid(ME,new BidOffer(archive?new Bid(15,Trump.NO_TRUMP):N16)));if(archive){a.add(new PublicBid(SEATS.get(1),new BidOffer(new Bid(16,Trump.CLUB))));for(int i=2;i<5;i++)a.add(new PublicBid(SEATS.get(i),BidPass.INSTANCE));a.add(new PublicBid(ME,new BidOffer(N16)));a.add(new PublicBid(SEATS.get(1),BidPass.INSTANCE));}else for(int i=1;i<5;i++)a.add(new PublicBid(SEATS.get(i),BidPass.INSTANCE));return a;}
  static List<Route> routes(Deal d,boolean archive){
    if(!archive)return List.of(new Route("N16solo",N16,d.kitty(),SpecialFriend.NONE,card("D2"),false),new Route("N17solo",N17,d.kitty(),SpecialFriend.NONE,card("D2"),false),new Route("N18solo",N18,d.kitty(),SpecialFriend.NONE,card("D2"),false),new Route("N20DA",N20,d.kitty(),new CardFriend(card("DA")),card("D2"),true),new Route("N20FIRST",N20,d.kitty(),SpecialFriend.FIRST_TRICK,card("D2"),true),new Route("N20solo",N20,d.kitty(),SpecialFriend.NONE,card("D2"),true),new Route("AUTO",null,null,null,null,false));
    return List.of(new Route("OLDsolo",N16,CardParser.parseList("CQ H6 D6"),SpecialFriend.NONE,card("H5"),false),new Route("USERfirst",N16,CardParser.parseList("CQ H7 H6"),SpecialFriend.FIRST_TRICK,card("D3"),false),new Route("USERkeep6",N16,CardParser.parseList("CQ H7 H5"),SpecialFriend.FIRST_TRICK,card("D3"),false),new Route("USERkeep7",N16,CardParser.parseList("CQ H6 H5"),SpecialFriend.FIRST_TRICK,card("D3"),false),new Route("AUTO",null,null,null,null,false),new Route("OLDburyFIRST",N16,CardParser.parseList("CQ H6 D6"),SpecialFriend.FIRST_TRICK,card("H5"),false));
  }
  static final Map<List<Object>,PreparationPlan> PLANS=new HashMap<>(); static final Map<RoundState,List<Card>> DISCARDS=new WeakHashMap<>();
  static RoundState prepare(Deal d,boolean archive,Route route,boolean live,ChipEvaluation.Table ledger){
    var r=RoundState.start(ORDER,new BiddingResult(ME,N16),d.hands(),d.kitty(),bids(archive));r.takeKitty(ME);
    if(route.target()==null){
      var seen=new ArrayList<>(d.hands().get(ME));seen.addAll(d.kitty());
      var key=List.<Object>of(seen,bids(archive),ledger,live);
      var p=PLANS.computeIfAbsent(key,k->{long start=System.nanoTime();var v=new DiscardView(ME,N16,seen,bids(archive));var q=live?new PreparationPlanner().choose(v,N16,List.of(N16)):new PreparationPlanner().chooseSampledConfirmed(v,List.of(N16));
        System.out.printf("PLAN\t%s\t%b\t%s\t%d\t%s%n",archive?"archive":"rep",live,ledger.balances(),System.nanoTime()-start,q);System.out.flush();return q;});
      PreparedRoundEvaluator.applyPreparation(r,p);
    }else{
      if(route.signal())r.reviseContract(ME,C20);
      r.reviseContract(ME,route.target());r.discard(ME,route.buried());r.chooseFriend(ME,route.friend());r.planOpeningLead(ME,route.lead());
    }DISCARDS.put(r,((mighty.game.observation.DeclarerInfo)r.currentView().privateInfo()).discardedCards());return r;
  }
  static void measure(String cohort, long seed, boolean live, String scenario,String kind,Route route,RoundState r,Deal d,ChipEvaluation.Table t){
    var result=r.result().orElseThrow();boolean solo=r.friendSelection().orElseThrow()==SpecialFriend.NONE;
    var nominal=RoundSettlement.nominal(result,solo);var coll=RoundSettlement.collect(result,solo,t.balances());
    try(var l=ChipEvaluation.bind(t,ME);var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())){
      var pay=RoundSettlement.settle(result,solo,t.balances(),t.pot(),new Random(ChipEvaluation.current().draw()));
      var proj=ChipEvaluation.projection(result,solo,ME);
      if(proj.immediate()!=pay.net(ME)||proj.nominal()!=nominal.get(ME)||ChipEvaluation.score(result,solo,ME)!=pay.net(ME)||ChipEvaluation.bidScore(result,solo,ME)!=pay.net(ME))throw new IllegalStateException("settlement mismatch");
      int n=nominal.get(ME),a=pay.ordinary().getOrDefault(ME,0),net=pay.net(ME);
      boolean bankrupt=t.balances().entrySet().stream().anyMatch(e->e.getValue()+pay.net(e.getKey())<=0);
      if(proj.gameEnds().orElseThrow()!=bankrupt||pay.potRemaining()+SEATS.stream().mapToInt(pay::net).sum()!=t.pot())throw new IllegalStateException("conservation/end mismatch");
      System.out.printf("R\t%s\t%d\t%s\t%s\t%s\t%s\t%s\t%s\t%d\t%d\t%b\t%b\t%d\t%d\t%d\t%d\t%d\t%d\t%b\t%s\t%s\t%s\t%s\t%s\t%s%n",cohort,seed,live?"live":"quick",kind,scenario,route.id(),result.contract(),r.friendSelection().orElseThrow(),result.friend().map(Seat::index).orElse(-1),result.teamPoints(),result.succeeded(),result.teamPoints()<=result.contract().points()-10,n,a,net,Math.max(0,Math.max(n,0)-Math.max(a,0)),coll.shortage(),pay.potRemaining(),bankrupt,t.balances(),nominal,pay.ordinary(),pay.bonus(),r.contractHistory(),DISCARDS.get(r));
    }
  }
  static void run(String cohort,Deal d,long seed,boolean live,boolean dynamic){
    boolean archive=!cohort.equals("rep");
    var routes=routes(d,archive);var base=table(CASH.get("equal"),0);
    if(!dynamic){
      for(var route:routes){
        RoundState r;
        try(var l=ChipEvaluation.bind(base,ME);var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())){
          r=prepare(d,archive,route,live,base);(live?LIVE:QUICK).playToEnd(r);
        }
        var result=r.result().orElseThrow();
        var declared=r.friendSelection().orElseThrow();
        System.out.printf("H\t%s\t%d\t%s\t%s\t%s\t%s\t%s\t%s%n",cohort,seed,live?"live":"quick",route.id(),d.hands(),d.kitty(),r.history(),DISCARDS.get(r));
        for(var scenario:CASH.entrySet())measure(cohort,seed,live,scenario.getKey(),"fixed",route,r,d,table(scenario.getValue(),0));
        if(result.friend().isPresent()){var vals=new int[]{40,52,52,52,52};vals[result.friend().get().index()]=4;measure(cohort,seed,live,"lowActualFriend","fixed",route,r,d,table(vals,0));}
        else measure(cohort,seed,live,"lowActualFriend","fixed",route,r,d,table(CASH.get("oneLow"),0));
        measure(cohort,seed,live,"pot5","fixed",route,r,d,table(new int[]{35,40,40,40,40},5));
      }
    }else{
      for(var scenario:CASH.entrySet()) {
        var t=table(scenario.getValue(),0);
        for(var route:routes){if(!route.id().equals("AUTO")&&!route.id().equals(archive?"USERfirst":"N16solo")&&!route.id().equals(archive?"OLDsolo":"N20FIRST"))continue;
          try(var l=ChipEvaluation.bind(t,ME);var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())){
            var r=prepare(d,archive,route,live,t);(live?LIVE:QUICK).playToEnd(r);measure(cohort,seed,live,scenario.getKey(),"dynamic",route,r,d,t);
            System.out.printf("H\t%s\t%d\t%s\t%s:%s\t%s\t%s\t%s\t%s%n",cohort,seed,live?"live":"quick",route.id(),scenario.getKey(),d.hands(),d.kitty(),r.history(),DISCARDS.get(r));
          }
        }
      }
    }
    System.out.flush();
  }
  static void trace(Deal d){
    var h=new ArrayList<>(d.hands().get(ME));h.addAll(d.kitty());var v=new DiscardView(ME,N16,h,bids(true));var e=new DiscardPlanExplorer();
    try(var l=ChipEvaluation.bind(table(CASH.get("equal"),0),ME)){
      for(boolean quick:List.of(true,false)){
        var candidates=quick?e.sampledCandidates(v,N16):e.explore(v,N16);
        System.out.println("CANDIDATE_COUNT "+quick+" "+candidates.size());
        candidates.stream().sorted(DiscardPlanExplorer.preference(v)).forEach(c->System.out.println("C "+quick+" "+c.describe()+" "+c.plan()));
      }
      var logger=java.util.logging.Logger.getLogger("mighty.ai.contract");logger.setLevel(java.util.logging.Level.FINE);logger.setUseParentHandlers(false);
      var handler=new java.util.logging.Handler(){public void publish(java.util.logging.LogRecord r){String m=r.getMessage(); if(m.contains("PAIR")||m.contains("FINAL")||m.contains("DISCARD")||m.contains("AFTER_KITTY"))System.out.println("TRACE "+m);}public void flush(){}public void close(){}};handler.setLevel(java.util.logging.Level.FINE);logger.addHandler(handler);
      System.out.println("AUTOQUICK "+new PreparationPlanner().chooseSampledConfirmed(v,List.of(N16)));
      System.out.println("AUTOLIVE "+new PreparationPlanner().choose(v,N16,List.of(N16)));
    }
  }
  public static void main(String[] args){
    int n=Integer.parseInt(args[0]);boolean live=args[1].equals("live"),dyn=args[2].equals("dynamic");String which=args.length>=4?args[3]:"all";
    Deal orig=exact();
    System.out.println("ARCHIVE\t"+orig.hands()+"\t"+orig.kitty());
    if(which.equals("trace")) { trace(orig);return; }
    if(which.equals("all")||which.equals("exact"))run("exact",orig,ARCHIVE,live,dyn);
    if(which.equals("all")||which.equals("rep"))for(int i=0;i<n;i++){long seed=306060000L+i;run("rep",fresh(REP,KIT,seed),seed,live,dyn);}
    if(which.equals("all")||which.equals("archive"))for(int i=0;i<n;i++){long seed=306070000L+i;run("archive",fresh(orig.hands().get(ME),orig.kitty(),seed),seed,live,dyn);}
  }
}
