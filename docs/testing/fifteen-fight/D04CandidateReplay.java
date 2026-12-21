package mighty.ai.bidding;
import java.util.*;
import java.nio.file.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.*;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.model.*;

public final class D04CandidateReplay {
  static final Bid NT = new Bid(16,Trump.NO_TRUMP);
  static final Bid OPEN = new Bid(15,Trump.NO_TRUMP);
  static final PreparationPlanner PLANNER=new PreparationPlanner();
  record Route(Suit main,StandardCard ace,StandardCard call,StandardCard target,List<Card> bury){}
  static Optional<Route> route(List<Card> seen, Suit suit){
    var mighty=Rules.mighty(Trump.NO_TRUMP);
    if(!seen.contains(mighty)||!seen.contains(Joker.INSTANCE))return Optional.empty();
    var ordinary=seen.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(c->!c.equals(mighty)).toList();
    var held=ordinary.stream().filter(c->c.suit()==suit)
        .sorted(Comparator.comparingInt((StandardCard c)->c.rank().value()).reversed()).toList();
    if(held.size()<5)return Optional.empty();
    var outside=DeckFactory.create().stream().filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast).filter(c->!c.equals(mighty)&&c.suit()==suit&&c.rank().value()>held.get(0).rank().value())
        .sorted(Comparator.comparingInt((StandardCard c)->c.rank().value()).reversed()).toList();
    if(outside.size()!=2||held.get(0).rank().value()-held.get(1).rank().value()!=1)return Optional.empty();
    var ace=ordinary.stream().filter(c->c.suit()!=suit&&c.rank()==Rank.ACE).findFirst();
    if(ace.isEmpty())return Optional.empty();
    var weak=ordinary.stream().filter(c->c.suit()!=suit&&!c.equals(ace.orElseThrow()))
        .sorted(Comparator.<StandardCard>comparingInt(c->c.rank()==Rank.ACE?1:0)
            .thenComparingInt(c->c.rank()==Rank.KING?1:0)
            .thenComparingInt(c->c.suit()==Suit.SPADE?0:1)
            .thenComparingInt(c->c.rank().value())).limit(3).map(c->(Card)c).toList();
    return weak.size()==3?Optional.of(new Route(suit,ace.get(),held.get(held.size()-1),outside.get(0),weak)):Optional.empty();
  }
  static BiddingState state(Trump suit,boolean pass){
    var seats=D04EnvironmentReplay.SEATS;
    var s=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),seats.get(0))
        .submit(new PublicBid(seats.get(0),new BidOffer(OPEN)))
        .submit(new PublicBid(seats.get(1),new BidOffer(new Bid(16,suit))));
    for(int i=2;i<5;i++)s=s.submit(new PublicBid(seats.get(i),BidPass.INSTANCE));
    s=s.submit(new PublicBid(seats.get(0),pass?BidPass.INSTANCE:new BidOffer(NT)));
    if(!pass)s=s.submit(new PublicBid(seats.get(1),BidPass.INSTANCE));
    return s;
  }
  static void one(long seed,int index,String key,Trump suit,List<Card> own,List<Card> kitty,List<Card> rest,Route route){
    var me=D04EnvironmentReplay.ME;
    var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(me,own);
    for(int i=1;i<5;i++)hands.put(D04EnvironmentReplay.SEATS.get(i),List.copyOf(rest.subList((i-1)*10,i*10)));
    var s=state(suit,key.equals("P"));
    var award=(BiddingResult)s.result().orElseThrow();
    var r=RoundState.start(D04EnvironmentReplay.ORDER,award,hands,kitty,s.history());
    try(var ledger=ChipEvaluation.bind(D04EnvironmentReplay.LEDGER,award.declarer());
        var draw=ChipEvaluation.withDraw(hands,kitty)){
      if(!key.equals("P")){
        r.takeKitty(me);
        var plan=key.equals("N")?PLANNER.chooseSampledKeeping(r.discardView(me))
            :new PreparationPlan(NT,route.bury(),new CardFriend(route.target()),"D04 research conditional prefix",
                Optional.of(route.ace()),Optional.of(route.call()));
        PreparedRoundEvaluator.applyPreparation(r,plan);
      }
      var result=D04EnvironmentReplay.LIVE.playToEnd(r);
      var chips=ChipEvaluation.projection(result,r.friendSelection().orElseThrow()==SpecialFriend.NONE,me);
      System.out.printf("COMPARE\t%d\t%d\t%s\t%d\t%d\t%d\t%s\t%s%n",seed,index,key,
          result.teamPoints(),chips.immediate(),chips.nominal(),result.contract(),r.friendSelection().orElseThrow());
      System.out.flush();
    }
  }
  public static void main(String[] args)throws Exception{
    var history=new HashMap<Long,Trump>();
    for(String row:Files.readAllLines(Path.of(args[0]))){
      var a=row.split("\t");history.put(Long.parseLong(a[0]), Arrays.stream(Trump.values()).filter(t->t.name().startsWith(a[1].substring(2))).findFirst().orElseThrow());
    }
    for(String row:Files.readAllLines(Path.of(args[1]))){
      if(!row.contains(" outside="))continue;
      var a=row.split("\t");long seed=Long.parseLong(a[2]);int k=Integer.parseInt(a[3]);
      Trump suit=history.get(seed);Suit main=Suit.valueOf(a[4].substring(0,a[4].indexOf(':')));
      var original=new ArrayList<>(DeckFactory.create());Collections.shuffle(original,new Random(seed));
      var own=List.copyOf(original.subList(0,10));
      var kitty=List.copyOf(original.subList(50,53));
      var rest=new ArrayList<>(DeckFactory.create());rest.removeAll(own);
      if(k>=0){
        var rng=new Random(62000000L+(seed-17000000L)*256+k);
        for(int j=0;;j++){
          if(j>=50000)throw new IllegalStateException("Sample failed");
          Collections.shuffle(rest,rng);
          var h=BiddingHand.from(rest.subList(0,10));var high=new Bid(16,suit);
          if(new FirstBidPolicy(h).genuine(high)||ContestedSuitAuction.plausiblePressure(h,OPEN,high))break;
        }
        kitty=List.copyOf(rest.subList(40,43));
      }
      var exposed=new ArrayList<Card>(own);exposed.addAll(kitty);
      var r=route(exposed,main);
      if(r.isEmpty()){System.out.println("SKIP "+seed+" "+k);continue;}
      System.out.println("ROUTE "+seed+" "+k+" "+r.get()+" kitty="+kitty);
      var pool=k>=0?List.copyOf(rest.subList(0,40)):List.copyOf(original.subList(10,50));
      for(var key:List.of("P","N","D"))one(seed,k,key,suit,own,kitty,pool,r.get());
    }
  }
}