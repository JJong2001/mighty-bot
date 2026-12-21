package mighty.ai.bidding;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.preparation.*;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.BiddingView;
import mighty.game.round.*;
import mighty.model.*;

public final class D15LnAblation {
  private static final List<Seat> SEATS = IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final Seat SELF=SEATS.get(0);
  private static final ChipEvaluation.Table TABLE = new ChipEvaluation.Table(SEATS,
      Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  private static final PlayOrder ORDER = PlayOrder.from(
      new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final RoundService LIVE = RoundService.strategic();
  private static final RulePlayPolicy TRIAL_POLICY = new RulePlayPolicy();
  private static final RoundService SAMPLE = new RoundService(new RuleDiscardPolicy(),
      new RuleFriendPolicy(),view->{ var action=scopedYield(TRIAL_POLICY,view,true); if (Boolean.getBoolean("mighty.study.d15trace") && view.self().equals(SELF)) System.out.printf("STEP\t%s\t%s\t%s\t%s\t%s\t%s%n",view.contract(),view.trickNumber(),view.role(),view.hand(),view.trick(),action); return action; });
  private static final List<String> FLAGS = List.of(
      NoTrumpRebidRevised.PROPERTY,
      "mighty.experimental.declarerMightyRotation",
      "mighty.experimental.noTrumpDeficitHonorFriend",
      "mighty.experimental.friendOrderedFullReturn",
      OrderedFullReturnDeclarations.PROPERTY,
      System.getProperty("mighty.study.d15Flag","mighty.experimental.declarerFriendWinnerYield"));
  private static final Map<String, Set<Integer>> ARMS = Map.of(
      "A",Set.of(),"B",Set.of(0),"C",Set.of(0,5),"D",Set.of(0,1,5),
      "E",Set.of(0,1,2,3,4,5));
  private record Case(String id,String action,List<Card> kitty,double original,BiddingState start,
      AuctionContinuation.Outcome outcome,Map<Seat,List<Card>> hands) {}

  private static void profile(String arm) {
    var active = Objects.requireNonNull(ARMS.get(arm));
    for(int i=0;i<FLAGS.size();i++) System.setProperty(FLAGS.get(i),Boolean.toString(active.contains(i)));
  }

  private static BiddingState start() {
    return BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),SELF);
  }

  private static Case read(String row) {
    var f=row.split("\t");
    var hands=new LinkedHashMap<Seat,List<Card>>();
    for(int i=0;i<5;i++)hands.put(SEATS.get(i),CardParser.parseList(f[5+i]));
    var state=start();
    var history=f[4].split(",");
    if(history.length<6) throw new IllegalArgumentException(row);
    for(int i=0;i<5;i++)state=state.submit(bid(history[i]));
    var staged=state;
    for(int i=5;i<history.length;i++)state=state.submit(bid(history[i]));
    final var kitty=CardParser.parseList(f[2]);
    var all=new ArrayList<>(kitty);
    hands.values().forEach(all::addAll);
    if(all.size()!=53||Set.copyOf(all).size()!=53)throw new IllegalArgumentException(f[0]);
    return new Case(f[0],f[1],kitty,Double.parseDouble(f[3]),staged,
        new AuctionContinuation.Outcome(state,(BiddingResult)state.result().orElseThrow(),false),Map.copyOf(hands));
  }

  private static PublicBid bid(String field) {
    var a=field.split(":");
    BiddingAction bid = a[1].equals("PASS") ? BidPass.INSTANCE
        : new BidOffer(new Bid(Integer.parseInt(a[1]),Trump.valueOf(a[2])));
    return new PublicBid(SEATS.get(Integer.parseInt(a[0])),bid);
  }

  private static void exact(Case c,String arm,String path) {
    if (Boolean.getBoolean("mighty.study.d15trace")) System.out.printf("BEGIN\t%s\t%s\t%s\t%s%n",c.id,c.action,arm,path);
    long t = System.nanoTime();
    var bid=new BiddingView(SELF,c.hands.get(SELF),40,c.start);
    try(var ledger=ChipEvaluation.bind(TABLE,SELF)) {
      if (path.equals("trial")) {
        profile(arm);
        var out=ContestedSuitAuction.playQuickAward(bid,c.outcome,ORDER,c.hands,c.kitty,SAMPLE);
        var r=out.result();
        System.out.printf(Locale.ROOT,"SAMPLE\t%s\t%s\t%s\t%.1f\t%.1f\t%d\t%d\t%s\t%s\t%d%n",
            c.id,c.action,arm,c.original,out.settlement(),r.teamPoints(),r.friend().map(Seat::index).orElse(-1),
            out.contractHistory(),out.lostMain(),(System.nanoTime()-t)/1000000);
      } else {
        var award=c.outcome.award();
        var round=RoundState.start(ORDER,award,c.hands,c.kitty,c.outcome.bidding().history());
        try(var draw=ChipEvaluation.withDraw(c.hands,c.kitty)) {
          for(int i=0;round.phase()!=GamePhase.FINISHED;i++){
            if(i>=53)throw new IllegalStateException("round did not finish");
            var actor=round.currentSeat().orElseThrow();
            profile(actor.equals(award.declarer()) && actor.equals(SELF) || round.phase()==GamePhase.PLAY && award.declarer().equals(SELF) && round.currentView().role().name().equals("FRIEND") ? arm : "A");
            if(Boolean.getBoolean("mighty.study.d15trace") && round.phase()==GamePhase.PLAY && round.history().isEmpty() && round.currentView().trick().isEmpty()) System.out.printf("PLAN\t%s\t%s\t%s\t%s%n",round.currentView().hand(),round.currentView().privateInfo(),round.friendSelection(),round.contract());
            if (round.phase()==GamePhase.PLAY && Boolean.getBoolean("mighty.study.d15preserveBaseline") && round.currentView().self().equals(SELF) && !mighty.game.setting.SettingProof.canDeclare(round.currentView())) {
              var view=round.currentView();
              round.play(new mighty.game.trick.PublicPlay(view.self(),scopedYield(TRIAL_POLICY,view,false)));
            } else LIVE.advance(round);
          }
          if(Boolean.getBoolean("mighty.study.d15trace")) for(var tck:round.history()) System.out.printf("LIVE_STEP\t%s\t%s%n",tck.number(),tck.cards());
          var result=round.result().orElseThrow();
          var friend=round.friendSelection().orElseThrow();
          var chip=ChipEvaluation.projection(result,friend==SpecialFriend.NONE,SELF);
          System.out.printf(Locale.ROOT,"LIVE\t%s\t%s\t%s\t%d\t%d\t%d\t%d\t%s\t%s\t%s\t%d%n",
              c.id,c.action,arm,chip.immediate(),chip.nominal(),result.teamPoints(),result.friend().map(Seat::index).orElse(-1),
              round.contractHistory(),friend,round.history().stream().map(x->x.cards().stream().map(p->p.action().card().toCode()).toList()).toList(),
              (System.nanoTime()-t)/1000000);
        }
      }
    } finally { profile("A"); }
    System.out.flush();
  }

  private static void senderReceiver(Case c,String arm,boolean trial) {
    long t=System.nanoTime();
    var round=RoundState.start(ORDER,c.outcome.award(),c.hands,c.kitty,c.outcome.bidding().history());
    var king=(StandardCard)CardParser.parse("HK");
    var plan=new PreparationPlan(new Bid(20,Trump.NO_TRUMP),CardParser.parseList("DQ C9 C4"),
        new mighty.game.friend.CardFriend(king),"L2_FIXED_SENDER",Optional.of((StandardCard)CardParser.parse("CA")),
        Optional.of((StandardCard)CardParser.parse("H4")), Optional.of(Suit.HEART)).withExactFriend();
    var service=trial?SAMPLE:LIVE;
    try(var ledger=ChipEvaluation.bind(TABLE,SELF);var draw=ChipEvaluation.withDraw(c.hands,c.kitty)) {
      profile(ARMS.get(arm).contains(4)?"E":"A");
      round.takeKitty(SELF);
      mighty.ai.evaluation.PreparedRoundEvaluator.applyPreparation(round,plan);
      for(int i=0;round.phase()!=GamePhase.FINISHED;i++) {
        if(i>=53)throw new IllegalStateException("round did not finish");
        var actor=round.currentSeat().orElseThrow();
        // This flag is applied only to the role whose public turn is being evaluated.
        boolean revealedFriend = round.currentView().role()==mighty.game.Role.FRIEND;
        profile(revealedFriend && ARMS.get(arm).contains(3)?"D":"A");
        service.advance(round);
      }
      var r=round.result().orElseThrow();
      var chips=ChipEvaluation.projection(r,false,SELF);
      var route=round.history().stream().map(x->x.cards().stream().map(z->z.action().card().toCode()).toList()).toList();
      System.out.printf("SIGNAL\t%s\t%s\t%s\t%d\t%d\t%s\t%s\t%d%n",
          c.id,trial?"trial":"live",arm,r.teamPoints(),chips.immediate(),round.contractHistory(),route,
          (System.nanoTime()-t)/1000000);
    } finally { profile("A"); }
  }

  private static void decision(Case c,String arm,int seconds) throws Exception {
    profile(arm);
    try(var ledger=ChipEvaluation.bind(TABLE,SELF)) {
      var d=new AuctionDiagnostics();
      long start=System.nanoTime();
      var move=new RuleBiddingPolicy(Duration.ofSeconds(seconds)).choose(new BiddingView(SELF,c.hands.get(SELF),40,c.start),d);
      long elapsed=(System.nanoTime()-start)/1000000;
      if(d.worker!=null){d.worker.join(5000); if(d.worker.isAlive())throw new IllegalStateException("auction worker still active");}
      System.out.printf("DECISION\t%s\t%s\t%d\t%s\t%s\t%d\t%s\t%s%n",c.id.substring(0,1),arm,seconds,move,d.stop,elapsed,d.baseline,d.additional);
      System.out.flush();
    } finally { profile("A"); }
  }

  public static void main(String[] args) throws Exception {
    var cases=Files.readAllLines(Path.of(args[0])).stream().filter(x->!x.isBlank()).map(D15LnAblation::read).toList();
    var ids=Set.of(args[1].split(","));
    var arms=List.of(args[2].split(","));
    var output=System.getProperty("mighty.study.d15lnOutput");
    if(output!=null)System.setOut(new java.io.PrintStream(output, java.nio.charset.StandardCharsets.UTF_8));
    if (args[3].equals("signal")) {
      for(var c:cases)if(c.id.equals("L2")&&c.action.equals("NT"))for(var arm:arms)
        for(boolean trial:new boolean[]{false,true})senderReceiver(c,arm,trial);
      return;
    }
    if (args[3].equals("decision")) {
      int time=Integer.parseInt(args[4]);
      for(var c:cases)if(ids.contains(c.id)&&c.action.equals("NT"))for(var arm:arms)decision(c,arm,time);
      return;
    }
    for(var c:cases)if(ids.contains(c.id)) for (var arm:arms) exact(c,arm,args[3]);
  }
  private static mighty.game.action.Action scopedYield(mighty.ai.play.RulePlayPolicy policy, mighty.game.observation.View v, boolean trial) {
    String key="mighty.experimental.declarerFriendWinnerYield";
    var current=trial?policy.chooseForContractTrial(v):policy.choose(v);
    if (!Boolean.getBoolean("mighty.study.d15preserveBaseline") || !Boolean.getBoolean(key)
        || v.role()!=mighty.game.Role.DECLARER || v.trick().isEmpty()) return current;
    var facts=new mighty.ai.play.PlayFacts(v);
    if(!facts.isAllyTrickSecured() || !facts.passingActions(facts.legalActions()).contains(current)) return current;
    System.setProperty(key,"false");
    try {
      var base=trial?policy.chooseForContractTrial(v):policy.choose(v);
      return base instanceof mighty.game.action.StandardPlay ordinary && !ordinary.call()
          && !base.card().equals(mighty.game.rule.Rules.mighty(v.contract().trump()))
          && facts.passingActions(facts.legalActions()).contains(base) ? base : current;
    } finally { System.setProperty(key,"true"); }
  }
}
