package mighty.ai.preparation;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.logging.*;
import java.util.stream.Collectors;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.DiscardView;
import mighty.game.round.*;
import mighty.model.*;

/** E01 read-only trace of the shipped D06 planner; no alternative engine logic. */
public final class E01Trace {
  private static final List<Seat> SEATS=java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final Seat ME=SEATS.get(0);
  private static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  private static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,
      SEATS.stream().collect(Collectors.toMap(s->s,s->40)),0);
  private static final Bid AWARD=new Bid(16,Trump.NO_TRUMP), SIGNAL=new Bid(20,Trump.CLUB),
      FULL=new Bid(20,Trump.NO_TRUMP);
  private static final PreparationPlanner PLAN=new PreparationPlanner();
  private static final List<Card> MUD=CardParser.parseList("D8 HK SJ");
  private static final Card HA=CardParser.parse("HA");
  private static String scope="-";

  static RoundState round(boolean signalled) {
    var deck=new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck,new Random(17501482));
    Collections.swap(deck,deck.indexOf(CardParser.parse("C9")),deck.indexOf(CardParser.parse("H5")));
    var hands=new LinkedHashMap<Seat,List<Card>>();
    for(int i=0;i<5;i++)hands.put(SEATS.get(i),List.copyOf(deck.subList(i*10,i*10+10)));
    var auction=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),ME);
    var bids=List.of(new PublicBid(ME,new BidOffer(new Bid(15,Trump.NO_TRUMP))),
        new PublicBid(SEATS.get(1),new BidOffer(new Bid(16,Trump.DIAMOND))),
        new PublicBid(SEATS.get(2),BidPass.INSTANCE),new PublicBid(SEATS.get(3),BidPass.INSTANCE),
        new PublicBid(SEATS.get(4),BidPass.INSTANCE),new PublicBid(ME,new BidOffer(AWARD)),
        new PublicBid(SEATS.get(1),BidPass.INSTANCE));
    for(var b:bids)auction=auction.submit(b);
    var r=RoundState.start(ORDER,(BiddingResult)auction.result().orElseThrow(),hands,
        List.copyOf(deck.subList(50,53)),auction.history());
    r.takeKitty(ME);
    if(signalled){r.reviseContract(ME,SIGNAL);r.reviseContract(ME,FULL);}
    return r;
  }

  static String codes(List<Card> cards) { return cards.stream().map(Card::toCode).collect(Collectors.joining(",")); }
  static boolean exactMud(PreparationPlan p) { return Set.copyOf(p.discarded()).equals(Set.copyOf(MUD)); }
  static boolean named(PreparationPlan p, Card target) { return p.friend().equals(new CardFriend(target)); }
  static boolean callsH4(PreparationPlan p) {
    return p.openingLead().filter(CardParser.parse("H4")::equals).isPresent()
        || p.secondLead().filter(CardParser.parse("H4")::equals).isPresent();
  }
  static void inventory(DiscardView v, String lane, boolean prune, boolean cheap) {
    scope=lane;
    var explorer=new DiscardPlanExplorer(prune);
    var candidates=cheap?explorer.sampledCandidates(v,AWARD):explorer.explore(v,AWARD);
    var order=Comparator.comparing((DiscardPlanExplorer.Candidate p)->p.plan().publicReturn().isPresent())
        .thenComparing(c->!c.plan().contract().equals(v.contract())).thenComparing(DiscardPlanExplorer.preference(v));
    var ordered=candidates.stream().sorted(order).toList();
    var full=ordered.stream().filter(c->c.plan().contract().equals(FULL)).toList();
    System.out.printf("INV\t%s\t%d\t%d\t%d\t%d\t%d%n",scope,ordered.size(),full.size(),
        full.stream().filter(p->named(p.plan(),HA)).count(),
        full.stream().filter(x->named(x.plan(),HA)&&callsH4(x.plan())).count(),
        full.stream().filter(x->named(x.plan(),HA)&&callsH4(x.plan())&&exactMud(x.plan())).count());
    for(int n=0;n<ordered.size();n++){
      var p=ordered.get(n);
      System.out.printf("RANK\t%s\t%d\t%s\t%s\t%d\t%d\t%d%n",scope,n,p.purpose(),
          p.plan(),p.estimatedLosses(),p.recoveryTops(),p.buriedPoints());
    }
  }

  static void runBroad(boolean signalled,boolean on) {
    scope=(signalled?"S20":"S16")+"-broad-"+(on?"on":"off");
    System.setProperty(FriendEntryPlanning.OPTION,Boolean.toString(on));
    try(var ledger=ChipEvaluation.bind(TABLE,ME)) {
      var r=round(signalled);
      var v=r.discardView(ME);
      var h=r.contractHistory();
      long start=System.nanoTime();
      var p=PLAN.choose(v,AWARD,h);
      long ms=(System.nanoTime()-start)/1_000_000;
      System.out.printf("BROAD\t%s\t%d\t%s\t%s\t%s%n",scope,ms,v.contract(),codes(v.hand()),p);
      PreparedRoundEvaluator.resolvePreparation(r,p);
      var actual=(DeclarerInfo)r.currentView().privateInfo();
      System.out.printf("ACTUAL\t%s\t%s\t%s\t%s\t%s\t%s\t%s%n", scope,r.contract(),
          r.contractHistory(),r.friendSelection(),codes(actual.discardedCards()),actual.openingLead(),actual.secondLead());
    }
  }

  static void locked(boolean quick) {
    scope=quick?"S20-locked-quick":"S20-locked-full";
    System.setProperty(FriendEntryPlanning.OPTION,"true");
    try(var ledger=ChipEvaluation.bind(TABLE,ME)) {
      var r=round(true);
      var history=r.contractHistory();
      var v=r.discardView(ME);
      var base=PLAN.chooseSampledKeeping(v);
      var cand=FriendEntryPlanning.candidates(v,history,base);
      System.out.printf("BASE\t%s\t%s%n",scope,base);
      for(int i=0;i<cand.size();i++) {
        var p=cand.get(i);
        System.out.printf("D06CAND\t%s\t%d\t%s\texact-side=%b%n",scope,i,p,
            exactMud(p)&&named(p,HA)&&callsH4(p));
      }
      // Explain whether the exact side burial is within one swap of this baseline.
      var before=new HashSet<>(base.discarded());
      var after=new HashSet<>(MUD); after.removeAll(before);
      var kept=new ArrayList<Card>(v.hand());kept.removeAll(MUD);
      var club=DiscardLine.analyze(Suit.CLUB,Trump.NO_TRUMP,kept,MUD);
      var heart=DiscardLine.analyze(Suit.HEART,Trump.NO_TRUMP,kept,MUD);
      System.out.printf("SIDE_STRUCTURE\t%s\trequired-swaps=%d\tentry=%s\tmain-size=%d\tblockers=%d\tpublic=%s%n",
          scope,after.size(),heart.low(),club.size(),club.blockers(),PublicContractHistory.fullNoTrumpReturns(history));
      long mark=System.nanoTime();
      var p=PLAN.withOptionalNoTrumpPlans(v,history,base,quick);
      System.out.printf("LOCKED\t%s\t%d\t%s%n",scope,(System.nanoTime()-mark)/1_000_000,p);
    }
  }

  public static void main(String[] args) throws Exception {
    String name=System.getProperty("mighty.study.e01.output");
    if(name!=null)System.setOut(new java.io.PrintStream(new java.io.FileOutputStream(name),true,StandardCharsets.UTF_8));
    var logger=Logger.getLogger("mighty.ai.contract");
    logger.setUseParentHandlers(false); logger.setLevel(Level.FINE);
    var h=new Handler(){
      @Override public void publish(LogRecord r) {
        if(isLoggable(r))System.out.printf("LOG\t%s\t%s%n",scope,r.getMessage().replace('\r',' ').replace('\n',' '));
      }
      @Override public void flush(){System.out.flush();}
      @Override public void close(){}
    };
    h.setLevel(Level.FINE); logger.addHandler(h);
    System.setProperty("mighty.experimental.oppositionSuitSharing","false");
    for(boolean signalled:List.of(false,true)) {
      var v=round(signalled).discardView(ME);
      String label=signalled?"S20":"S16";
      inventory(v,label+"-pruned",true,false);
      inventory(v,label+"-no-burial-prune",false,false);
      inventory(v,label+"-sampled",true,true);
      runBroad(signalled,false);
      runBroad(signalled,true);
    }
    locked(false);locked(true);
  }
}
