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
public final class Panel {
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

 public static void main(String[] args)throws Exception{
 var c=read(Path.of(args[0])).stream().filter(x->x.id.equals("L5")).findFirst().get();
 var seen=round(c).discardView(ME).hand();
 var rng=new Random(0x31a36L ^ seen.stream().map(Card::toCode).sorted().toList().hashCode());
 var unseen=DeckFactory.create().stream().filter(x->!seen.contains(x)).toList();
 try(var b=ChipEvaluation.bind(TABLE,ME);var ro=ChipEvaluation.roundOnly();var sy=ChipEvaluation.synthetic()){
 for(int i=0;i<Integer.parseInt(args[1]);i++){
 var pool=new ArrayList<>(unseen);Collections.shuffle(pool,rng);
 var d=new Case("L5",c.own,c.kitty,pool);
 if(i>=4 && i<76 && i!=69)continue;
 try(var dr=ChipEvaluation.withDraw(pool,i)){
 for(int n:List.of(16,17))for(var q:List.of(false,true)){
 var p=prescribed("L5",n);
 if(n==16){
 System.setProperty("mighty.experimental.controlledMainEarlyLoss","false");
 settle(d,p,q,"old",i+1,0);
 System.setProperty("mighty.experimental.controlledMainEarlyLoss","true");
 settle(d,p,q,"HK",i+1,0);
 }
 settle(d,new PreparationPlan(p.contract(),p.discarded(),SpecialFriend.FIRST_TRICK,"FIRST_TRICK",Optional.of(card("H4")),Optional.empty()),q,"FT",i+1,0);
 }
 }
 }
 }
 }
}
