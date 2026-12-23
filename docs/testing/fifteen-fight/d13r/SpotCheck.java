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
public final class SpotCheck {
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
    for (long seed=2027011000L;result.size()<n && seed<2027111000L;seed++) {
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
    var key="mighty.experimental.pairedDeficitHonor";
    var cases=new ArrayList<Case>();
    var l5=read(Path.of(args[0])).stream().filter(x->x.id.equals("L5")).findFirst().orElseThrow();
    if(args[1].equals("anchor"))cases.add(l5);else cases.addAll(independent(Integer.parseInt(args[1])));
    for(var c:cases)try(var table=ChipEvaluation.bind(TABLE,ME)){
      if(!c.id.equals("L5")&&!c.id.endsWith("1821")&&!c.id.endsWith("2115"))continue;var v=round(c).discardView(ME);
      var h=List.of(NT);
      boolean anchor=c.id.equals("L5");
      for(boolean quick:anchor?List.of(false,true):List.of(false)){
        System.setProperty(key,"false");
        var planner=new PreparationPlanner();
        var base=quick?planner.chooseSampled(v,h):planner.choose(v,NT,h);
        System.setProperty(key,"true");
        long start=System.nanoTime();
        var revised=planner.withOptionalNoTrumpPlans(v,h,base,quick);
        long ms=(System.nanoTime()-start)/1000000;
        var complete=new PreparationPlanner(PreparedRoundEvaluator.withResearchClock(()->0))
            .withOptionalNoTrumpPlans(v,h,base,quick);
        System.out.println("P	"+c.id+"	"+quick+"	"+ms+"	"+!base.equals(revised)+"	"+!base.equals(complete)+"	"+base+"	"+revised);
        if(anchor){
          for(int level:List.of(16,17)){
            var proposal=new PreparationPlan(new Bid(level,Trump.NO_TRUMP),parse("C4 CQ D6"),SpecialFriend.FIRST_TRICK,"FIRST_TRICK",Optional.of(card("H4")),Optional.empty());
            for(int run=0;run<3;run++){
              long t=System.nanoTime();
              var chosen=planner.withOptionalNoTrumpPlans(v,h,proposal,quick);
              System.out.println("REPEAT\t"+level+"\t"+quick+"\t"+((System.nanoTime()-t)/1000000)+"\t"+chosen.friend());
            }
          }
          var auto=quick?planner.withOptionalNoTrumpPlans(v,h,planner.chooseSampled(v,h),true):planner.choose(v,NT,h);
          settle(c,auto,quick,"autonomous",0,0);
        }
        if(!base.equals(revised)||anchor)for(int n=0;n<(anchor?1:16);n++){
          var d=anchor?c:new Case(c.id,c.own,c.kitty,newPool(c,n+100));
          settle(d,base,false,"base",n,0);
          settle(d,revised,false,"paired",n,0);
        }
      }
    }
  }
}
