package mighty.ai.preparation;

import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.model.*;

/** Offline same-deal D13 preparation vs actual play; never exposes hidden cards to policies. */
public final class D13Replay {
  private static final List<Seat> SEATS = IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final Seat ME = SEATS.get(0);
  private static final Bid NT = new Bid(16,Trump.NO_TRUMP);
  private static final ChipEvaluation.Table TABLE = new ChipEvaluation.Table(SEATS,
      Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  private static final RoundService LIVE = RoundService.strategic();
  private static final RoundService QUICK = new RoundService(new RuleDiscardPolicy(),
      new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
  record Case(String id,List<Card> own,List<Card> kitty,List<Card> pool) {}

  private static List<Card> parse(String payload) {
    return CardParser.parseList(payload.replace(",","").replace("[","").replace("]",""));
  }

  static List<Case> read(Path trace) throws Exception {
    var cases=new ArrayList<Case>();
    String family="";
    int ordinal=0;
    for (var line:Files.readAllLines(trace)) {
      var r=line.split("\t");
      if (r[0].equals("SOURCE")) {family=r[1]; ordinal=0; continue;}
      if (!r[0].equals("SIM") || !r[4].startsWith("[Bid[points=16, trump=NO")) continue;
      var seats=new TreeMap<Integer,List<Card>>();
      var m=Pattern.compile("index=(\\d)\\]=\\[([^\\]]+)").matcher(r[10]);
      while(m.find()) seats.put(Integer.parseInt(m.group(1)),parse(m.group(2)));
      var pool=IntStream.range(1,5).boxed().flatMap(i->seats.get(i).stream()).toList();
      cases.add(new Case(family+(++ordinal),seats.get(0),parse(r[2]),pool));
    }
    return List.copyOf(cases);
  }

  private static RoundState round(Case c) {
    var publicBids = List.of(new PublicBid(ME,new BidOffer(new Bid(15,Trump.NO_TRUMP))),
        new PublicBid(SEATS.get(1),new BidOffer(new Bid(16,Trump.HEART))),
        new PublicBid(SEATS.get(2),BidPass.INSTANCE),new PublicBid(SEATS.get(3),BidPass.INSTANCE),
        new PublicBid(SEATS.get(4),BidPass.INSTANCE),new PublicBid(ME,new BidOffer(NT)),
        new PublicBid(SEATS.get(1),BidPass.INSTANCE));
    var round=PreparedRoundEvaluator.createRound(c.own(),NT,c.kitty(),c.pool(),publicBids);
    round.takeKitty(ME);
    return round;
  }

  private static StandardCard card(String code) {return (StandardCard)CardParser.parse(code);}
  private static PreparationPlan prescribed(String id,int points) {
    if (!id.equals("L2") && !id.equals("L5")) throw new IllegalArgumentException(id);
    return new PreparationPlan(new Bid(points,Trump.NO_TRUMP),parse(id.equals("L2")?"DQ C9 C4":"D6 CQ C4"),
        new CardFriend(card("HK")),"D13_USER_CONTROL",Optional.of(card("CA")),Optional.of(card("H4"))).withExactFriend();
  }

  private static List<Card> newPool(Case c,int allocation) {
    var pool=new ArrayList<>(DeckFactory.create());pool.removeAll(c.own());pool.removeAll(c.kitty());
    Collections.shuffle(pool,new Random(1989700L+allocation+10000L*c.id().hashCode()));
    return List.copyOf(pool);
  }

  private static void settle(Case c,PreparationPlan p,boolean quick,String arm,int allocation,long prep) {
    var r=round(c);
    PreparedRoundEvaluator.applyPreparation(r,p);
    var outcome=(quick?QUICK:LIVE).playToEnd(r);
    var real=ChipEvaluation.projection(outcome,p.friend()==SpecialFriend.NONE,ME);
    System.out.printf("SETTLEMENT\t%s\t%s\t%s\t%d\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%s\t%s\t%s%n",
        c.id(),quick?"trial":"live",arm,allocation,prep,p.contract().points(),outcome.teamPoints(),
        real.immediate(),real.nominal(),p.friend(),p.discarded(),p.openingLead(),p.secondLead(),
        r.history().stream().map(t->t.cards().stream().map(x->x.seat().index()+":"+x.action().card())
            .toList()+">"+t.winner().index()).toList());
  }

  private static List<Case> independent(int n) {
    var result = new ArrayList<Case>();
    for (long seed=2026122200L;result.size()<n && seed<2026127200L;seed++) {
      var deck=new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck,new Random(seed));
      var own=List.copyOf(deck.subList(0,10));
      var kitty=List.copyOf(deck.subList(10,13));
      var pool=List.copyOf(deck.subList(13,53));
      var c=new Case("INDEPENDENT-"+seed,own,kitty,pool);
      var view=round(c).discardView(ME);
      var burial=view.hand().stream().filter(x->x!=Joker.INSTANCE &&
          !x.equals(mighty.game.rule.Rules.mighty(Trump.NO_TRUMP))).limit(3).toList();
      var arbitraryBaseline=new PreparationPlan(NT,burial,SpecialFriend.FIRST_TRICK,"screen only");
      if (!DeficitHonorFriend.candidates(view,arbitraryBaseline).isEmpty()) result.add(c);
    }
    if (result.size()!=n) throw new IllegalStateException("independent bank insufficient");
    return result;
  }

  public static void main(String[] args) throws Exception {
    int fresh = args.length>2?Integer.parseInt(args[2]):16;
    var cases=args[0].equals("--independent") ? independent(8) : read(Path.of(args[0]));
    boolean includeAuto=args.length<=3 || !args[3].equals("fixedOnly");
    if (args.length>1) System.setOut(new java.io.PrintStream(args[1],java.nio.charset.StandardCharsets.UTF_8));
    if (Boolean.getBoolean("mighty.study.d13Trace")) {
      var logger=java.util.logging.Logger.getLogger("mighty.ai.contract");
      logger.setLevel(java.util.logging.Level.FINE);
      logger.addHandler(new java.util.logging.Handler() {
        @Override public void publish(java.util.logging.LogRecord r) {
          if (r.getMessage().startsWith("D06") || r.getMessage().startsWith("D13"))
            System.out.println("TRACE\t"+r.getMessage());
        }
        @Override public void flush() {}
        @Override public void close() {}
      });
    }
    for (var c:cases) {
      if (args.length>4 && !List.of(args[4].split(",")).contains(c.id())) continue;
      try (var table=ChipEvaluation.bind(TABLE,ME)) {
        for (var quick:List.of(false,true)) {
          var view=round(c).discardView(ME);
          var history=List.of(NT);
          var planner=new PreparationPlanner();
          long t=System.nanoTime();
          var base=quick ? planner.chooseSampled(view,history) : planner.choose(view,NT,history);
          long baseMs=(System.nanoTime()-t)/1_000_000;
          var choices=DeficitHonorFriend.candidates(view,base);
          System.out.printf("CANDIDATES\t%s\t%s\t%s\t%s%n",c.id(),quick?"trial":"live",c.kitty(),choices);
          settle(c,base,quick,"baseline",0,baseMs);
          if (includeAuto && !choices.isEmpty()) {
            for (boolean research:List.of(false,true)) {
              System.setProperty(DeficitHonorFriend.OPTION,"true");
              t=System.nanoTime();
              try {
                var evaluator = research
                    ? new PreparationPlanner(PreparedRoundEvaluator.withResearchClock(()->0))
                    : planner;
                var result=evaluator.withOptionalNoTrumpPlans(view,history,base,quick);
                settle(c,result,quick,research?"autonomous-fixed-clock":"autonomous-budget",0,
                    (System.nanoTime()-t)/1_000_000);
              } finally { System.clearProperty(DeficitHonorFriend.OPTION); }
            }
          }
          if (!c.id().equals("L2") && !c.id().equals("L5")) continue;
          for (int i=0;i<=fresh;i++) {
            var current=i==0?c:new Case(c.id(),c.own(),c.kitty(),newPool(c,i));
            if (i!=0) settle(current,base,quick,"baseline",i,0);
            if (!choices.isEmpty()) settle(current,choices.get(0),quick,"generated",i,0);
            if(c.id().equals("L5")) settle(current,prescribed(c.id(),16),quick,"user16",i,0);
            else for(int level:List.of(17,20)) settle(current,prescribed(c.id(),level),quick,"user"+level,i,0);
          }
        }
      }
    }
  }
}
