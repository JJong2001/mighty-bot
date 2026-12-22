package mighty.ai.preparation;

import java.util.*;
import java.util.logging.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.PersonalStrategyDefaults;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Research trace only. No production switches or policy defaults are written. */
public final class Phase35CandidateAudit {
  static final Seat ME=new Seat(0);
  static final List<Seat> SEATS=java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
  static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(ME,40,new Seat(1),40,new Seat(2),40,new Seat(3),40,new Seat(4),40),0);
  static final Bid N16=new Bid(16,Trump.NO_TRUMP), N20=new Bid(20,Trump.NO_TRUMP), C20=new Bid(20,Trump.CLUB);
  static final String D04="mighty.experimental.noTrumpNamedAcePromotion";
  static final String E04_CACHE="mighty.experimental.cacheCompletedRiskProofs", E04_SHARED="mighty.experimental.sharedPreparationDeadline";
  static final String[] EXPS={D04,FriendEntryPlanning.OPTION,DeficitHonorFriend.OPTION,JointContractPlanning.OPTION,OperationalBurialAlternatives.OPTION,E04_CACHE,E04_SHARED,NoTrumpFriendRecovery.OPTION,NoTrumpNamedAceAlternatives.OPTION};
  record Case(String id,List<Card> own,List<Card> kitty,Bid award,Bid current,List<PublicBid> auction,List<String> flags,long seed,List<Card> pool) {}
  static List<Card> cards(String s){return CardParser.parseList(s);}
  static Case c(String id,String own,String kitty,Bid award,Bid current,List<String> flags,long seed){
    var h=cards(own);var k=cards(kitty);
    var pool=new ArrayList<>(DeckFactory.create());pool.removeAll(h);pool.removeAll(k);Collections.shuffle(pool,new Random(seed));
    var a=new ArrayList<PublicBid>();a.add(new PublicBid(ME,new BidOffer(award)));
    for(int i=1;i<5;i++)a.add(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
    return new Case(id,h,k,award,current,a,flags,seed,pool);
  }
  static Case s06(boolean enabled){
    var d=S06Replay.exact();
    var p=new ArrayList<Card>();for(int i=1;i<5;i++)p.addAll(d.hands().get(SEATS.get(i)));
    return new Case(enabled?"S06-on":"S06-off",d.hands().get(ME),d.kitty(),N16,N16,S06Replay.bids(true),enabled?List.of(NoTrumpFriendRecovery.OPTION):List.of(),S06Replay.ARCHIVE,p);
  }
  static List<Case> cases(){
    return List.of(
      c("D04-off","SA CQ CJ CT C8 C6 HA H8 H6 JK","D2 D3 S4",N16,N16,List.of(),301980001L),
      c("D04-legacy","SA CQ CJ CT C8 C6 HA H8 H6 JK","D2 D3 S4",N16,N16,List.of(D04),301980001L),
      c("D04-R2","SA CQ CJ CT C8 C6 HA H8 H6 JK","D2 D3 S4",N16,N16,List.of(NoTrumpNamedAceAlternatives.OPTION),301980001L),
      c("D06","SA SJ DA D8 HK H4 CQ CJ CT C9","C8 C4 JK",C20,N20,List.of(FriendEntryPlanning.OPTION),306061L),
      c("D13-L5","SA SK S9 HA HQ H4 CA C9 C4 JK","CQ D6 H5",N16,N16,List.of(DeficitHonorFriend.OPTION),306013L),
      c("D17","SA D5 CA CK HA HQ HJ HT H2 JK","D2 S2 C2",new Bid(17,Trump.HEART),new Bid(17,Trump.HEART),List.of(),306017L),
      c("D19","D9 D5 SA HK DA D4 D7 DQ H4 D2","C9 CJ CQ",new Bid(16,Trump.DIAMOND),new Bid(16,Trump.DIAMOND),List.of(),306019L),
      c("B09-04","DA DK DQ DJ DT D8 D4 JK C3 C5","S2 H3 H4",new Bid(15,Trump.DIAMOND),new Bid(15,Trump.DIAMOND),List.of(),306094L),
      s06(false),s06(true),
      c("S06-control","SA D2 HA CA CK CQ CJ CT C9 JK","D3 D4 S2",N16,N16,List.of(NoTrumpFriendRecovery.OPTION),306060000L),
      c("E02","SA SJ DA D8 HK H4 CQ CJ CT C9","C8 C4 JK",N16,N16,List.of(D04,JointContractPlanning.OPTION),306020L),
      c("E04","SA SJ DA D8 HK H4 CQ CJ CT C9","C8 C4 JK",N16,N16,List.of(D04,JointContractPlanning.OPTION,OperationalBurialAlternatives.OPTION,E04_CACHE,E04_SHARED),306020L)
    );
  }
  static void log(boolean on){var l=Logger.getLogger("mighty.ai.contract"); l.setUseParentHandlers(false); l.setLevel(on?Level.FINE:Level.OFF);}
  static void setupLog(){
    var l=Logger.getLogger("mighty.ai.contract");l.setUseParentHandlers(false);
    var h=new Handler(){public void publish(LogRecord r){System.out.println("TRACE\t"+r.getMessage());} public void close(){} public void flush(){}};
    h.setLevel(Level.FINE);l.addHandler(h);
  }
  static void show(String stage,List<DiscardPlanExplorer.Candidate> options){
    System.out.println("COUNT\t"+stage+"\t"+options.size()+"\t"+options.stream().map(x->x.plan().contract()).distinct().toList());
    for(var x:options)System.out.println("CAND\t"+stage+"\t"+x.purpose()+"\t"+x.plan()+"\tloss="+x.estimatedLosses()+"\tburiedPoints="+x.buriedPoints()+"\trecovery="+x.recoveryTops()+"\tpaired="+x.requiresPairedRecovery());
  }
  static void run(Case c,boolean quick, boolean fixed){
    for(String f:EXPS) System.setProperty(f,Boolean.toString(c.flags().contains(f)));
    System.out.println("CASE\t"+c.id()+"\t"+(quick?"QUICK":"LIVE")+"\t"+(fixed?"FIXED":"TIMED")+"\t"+c.seed()+"\t"+c.award()+"\t"+c.current()+"\t"+c.own()+"\t"+c.kitty()+"\t"+c.auction()+"\t"+c.flags());
    var seen=new ArrayList<>(c.own());seen.addAll(c.kitty());
    var view=new DiscardView(ME,c.current(),seen,c.auction());
    var history=c.award().equals(c.current())?List.of(c.award()):List.of(c.award(),c.current());
    try(var scope=ChipEvaluation.bind(TABLE,ME)){
      var ex=new DiscardPlanExplorer();var extra=new ArrayList<DiscardPlanExplorer.Candidate>();
      // Post-structural inventory: raw Purpose merge before Actions is only
      // observable through built-in live logger. It is not an exhaustive discard search.
      log(!quick);
      var opts=quick?ex.sampledCandidates(view,c.award()):
          c.flags().contains(OperationalBurialAlternatives.OPTION)?ex.exploreWithBurials(view,c.award(),extra):ex.explore(view,c.award());
      log(false);
      show("ORDINARY",opts);if(!extra.isEmpty())show("E04_BURIAL_PAIR",extra);
      if(quick)System.out.println("FAST_BASE\t"+ex.sampled(view,opts));
      var planner=fixed?new PreparationPlanner(PreparedRoundEvaluator.withResearchClock(()->0L)):new PreparationPlanner();
      log(true);
      long start=System.nanoTime();
      var selected=quick?planner.chooseSampledConfirmed(view,history):planner.choose(view,c.award(),history);
      System.out.println("SELECT_STAGE\t"+selected);
      // Real quick award caller applies optional NT preparation, not chooseSampledConfirmed alone.
      if(quick)selected=planner.withOptionalNoTrumpPlans(view,history,selected,true);
      System.out.println("SELECT\t"+((System.nanoTime()-start)/1_000_000L)+"\t"+selected);
      log(false);
      // Only here are the true opponent hands supplied. One legal allocation per
      // preparation is an execution check, not evidence of expected settlement.
      var r=PreparedRoundEvaluator.createRound(c.own(),c.award(),c.kitty(),c.pool(),c.auction());
      r.takeKitty(ME);if(!c.current().equals(c.award()))r.reviseContract(ME,c.current());
      var resolved=PreparedRoundEvaluator.resolvePreparation(r,selected);
      System.out.println("RESOLVE\t"+resolved+"\tactualHistory="+r.contractHistory());
      var play=new RulePlayPolicy();
      var prefix=new ArrayList<String>();
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();
        var a=quick?play.chooseForContractTrial(v):play.choose(v);
        if(prefix.size()<10)prefix.add(v.self()+":"+a.card().toCode());
        r.play(new PublicPlay(v.self(),a));
      }
      var result=r.result().orElseThrow();
      var points=result.teamPoints();var chips=ChipEvaluation.projection(result,r.friendSelection().orElseThrow()==SpecialFriend.NONE,ME).immediate();
      System.out.println("EXEC\t"+r.contract()+"\t"+r.friendSelection()+"\t"+prefix+"\tpoints="+points+"\tchips="+chips+"\tmakes="+result.succeeded()+"\tbackrun="+(points<=r.contract().points()-10));
      System.out.println("END\t"+c.id()+"\t"+(quick?"QUICK":"LIVE"));
    }catch(Exception e){System.out.println("ERROR\t"+c.id()+"\t"+e); e.printStackTrace(System.out);}
  }
  public static void main(String[] args){
    setupLog();
    boolean fixed=args.length>0&&args[0].equals("fixed");
    String filter=args.length>1?args[1]:".*";
    for(var c:cases())if(c.id().matches(filter))for(boolean quick:List.of(true,false))run(c,quick,fixed);
  }
}
