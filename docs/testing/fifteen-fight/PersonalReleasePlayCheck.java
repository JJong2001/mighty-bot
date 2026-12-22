package mighty.ai.bidding;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.PersonalStrategyDefaults;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Package smoke check. Invoke in a fresh JVM with no strategy properties or forced plays. */
public final class PersonalReleasePlayCheck {
  private static final List<Seat> SEATS=IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final Seat US=SEATS.get(0);
  private static final Bid NT=new Bid(16,Trump.NO_TRUMP);
  private static final RulePlayPolicy POLICY=new RulePlayPolicy();
  private static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS), Set.copyOf(SEATS));
  private static final ChipEvaluation.Table CASH=new ChipEvaluation.Table(SEATS,
      Map.of(SEATS.get(0),40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  private static final List<String> FLAGS=List.of(
      PersonalStrategyDefaults.D15_R, PersonalStrategyDefaults.D08_R2,
      PersonalStrategyDefaults.D16, PersonalStrategyDefaults.D17);
  private record Result(List<Action> ours,int points,int chips) {}

  public static void main(String[] args) throws Exception {
    for(var key:FLAGS){
      require(System.getProperty(key)==null,"Explicit option would invalidate smoke check: "+key);
      require(PersonalStrategyDefaults.enabled(key),"Personal release default OFF: "+key);
    }
    var row=Files.readAllLines(Path.of(args[0])).stream()
        .filter(s->s.startsWith("N5\tNT\t")).findFirst().orElseThrow().split("\t");
    var kitty=CardParser.parseList(row[2]);
    var history=Arrays.stream(row[4].split(",")).map(PersonalReleasePlayCheck::bid).toList();
    var exact=new LinkedHashMap<Seat,List<Card>>();
    for(int i=0;i<5;i++)exact.put(SEATS.get(i),CardParser.parseList(row[5+i]));
    var fresh16=allocation16(exact.get(US),kitty);
    var plan=new PreparationPlan(NT,CardParser.parseList("DK DJ SJ"),new CardFriend(card("CA")),
        "fixed release fixture",Optional.of(card("HA")),Optional.of(card("C2")));
    for(boolean cheap:new boolean[]{false,true}){
      var n5=replay("N5",exact,kitty,history,plan,cheap);
      checkActions("N5",n5,1,"HA","C2","C3","C6","CK","H4","SA","S4","JK");
      require(n5.points()==16&&n5.chips()==24,"N5 expected 16 points/+24, got "+n5);
      var counter=replay("N5-fresh-16",fresh16,kitty,history,plan,cheap);
      checkActions("N5-fresh-16",counter,5,"CK","H4");
      // This case is an accepted chip tradeoff, not a claim of profit or a strategy target.
      require(counter.points()==15&&counter.chips()==-4,"Unexpected comparison outcome "+counter);
      var p2494=new PreparationPlan(NT,CardParser.parseList("H5 HQ S5"),SpecialFriend.FIRST_TRICK,
          "fixed archived opening",Optional.of(card("C3")));
      var a=seeded("2494",2076122494L,p2494,cheap);
      checkActions("2494",a,2,"H6");
      require(a.chips()==40,"2494 should preserve existing result "+a);
      var p2314=new PreparationPlan(NT,CardParser.parseList("H10 H4 H5"),SpecialFriend.FIRST_TRICK,
          "fixed archived opening",Optional.of(card("C4")));
      var b=seeded("2314",2076122314L,p2314,cheap);
      checkActions("2314",b,2,"SA","JK");
      require(b.ours().get(2) instanceof JokerLead lead && lead.declaredSuit()==Suit.CLUB,
          "2314 should declare clubs with Joker: "+b);
    }
    System.out.println("PASS PersonalReleasePlayCheck: eight policy replays without explicit options");
  }

  private static StandardCard card(String x){return (StandardCard)CardParser.parse(x);}
  private static PublicBid bid(String x){
    var f=x.split(":");
    return new PublicBid(SEATS.get(Integer.parseInt(f[0])),f[1].equals("PASS")
        ?BidPass.INSTANCE:new BidOffer(new Bid(Integer.parseInt(f[1]),Trump.valueOf(f[2]))));
  }
  private static void require(boolean okay,String reason){if(!okay)throw new AssertionError(reason);}
  private static void checkActions(String name, Result r,int start,String... cards){
    var actual=r.ours().stream().skip(start-1L).limit(cards.length).map(a->a.card().toCode()).toList();
    require(actual.equals(List.of(cards)),name+" declarer T"+start+" expected "+List.of(cards)+" got "+actual);
  }
  private static Result replay(String label,Map<Seat,List<Card>> hands,List<Card> kitty,
      List<PublicBid> history,PreparationPlan plan,boolean cheap){
    var round=RoundState.start(ORDER,new BiddingResult(US,NT),hands,kitty,history);
    var moves=new ArrayList<Action>();
    try(var ledger=ChipEvaluation.bind(CASH,US);var draw=ChipEvaluation.withDraw(hands,kitty)){
      round.takeKitty(US);
      PreparedRoundEvaluator.applyPreparation(round,plan);
      while(round.phase()==GamePhase.PLAY){
        var v=round.currentView();
        if(SettingProof.canDeclare(v)){round.declareSetting(v.self());break;}
        var move=cheap?POLICY.chooseForContractTrial(v):POLICY.choose(v);
        if(v.self().equals(US))moves.add(move);
        round.play(new PublicPlay(v.self(),move));
      }
      var result=round.result().orElseThrow();
      int chips=ChipEvaluation.projection(result,false,US).immediate();
      System.out.printf("%s\t%s\t%d\t%+d\t%s%n",label,cheap?"cheap":"live",result.teamPoints(),chips,moves);
      return new Result(List.copyOf(moves),result.teamPoints(),chips);
    }
  }
  private static Result seeded(String label,long seed,PreparationPlan plan,boolean cheap){
    var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(seed));
    var hands=new LinkedHashMap<Seat,List<Card>>();
    hands.put(US,List.copyOf(deck.subList(0,10)));
    for(int i=1;i<5;i++){int start=13+(i-1)*10;hands.put(SEATS.get(i),List.copyOf(deck.subList(start,start+10)));}
    return replay(label,hands,List.copyOf(deck.subList(10,13)),
        List.of(new PublicBid(US,new BidOffer(NT))),plan,cheap);
  }
  private static Map<Seat,List<Card>> allocation16(List<Card> own,List<Card> kitty){
    var pool=new ArrayList<>(DeckFactory.create());pool.removeAll(own);pool.removeAll(kitty);
    var rng=new Random(174295810L);
    var distinct=new HashSet<String>();
    for(int index=1;index<=16;index++){
      int attempts=0;
      while(true){
        Collections.shuffle(pool,rng);
        if(++attempts>50_000)throw new IllegalStateException("conditioning limit");
        if(!new FirstBidPolicy(BiddingHand.from(pool.subList(0,10))).genuine(new Bid(16,Trump.HEART)))continue;
        String key=IntStream.range(0,4).mapToObj(i->pool.subList(i*10,i*10+10)
            .stream().map(Card::toCode).sorted().toList()).toList().toString();
        if(distinct.add(key))break;
      }
    }
    var hands=new LinkedHashMap<Seat,List<Card>>(); hands.put(US,own);
    for(int i=1;i<5;i++)hands.put(SEATS.get(i),List.copyOf(pool.subList((i-1)*10,i*10)));
    return hands;
  }
}
