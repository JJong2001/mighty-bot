package mighty.ai.bidding;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.preparation.*;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.model.*;

public class D04EnvironmentReplay {
  static final List<Seat> SEATS=List.of(new Seat(0),new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  static final Seat ME=SEATS.get(0), RIVAL=SEATS.get(1);
  static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final ChipEvaluation.Table LEDGER=new ChipEvaluation.Table(SEATS,Map.of(ME,40,RIVAL,40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  static final Bid AWARD=new Bid(16,Trump.NO_TRUMP);
  static final RoundService LIVE=RoundService.strategic();
  static final RoundService TRIAL=new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),new RulePlayPolicy()::chooseForContractTrial);
  static final PreparationPlanner PLANNER=new PreparationPlanner();
  static final List<String> ARMS=List.of("LIVE_AUTO","SAMPLED_FULL","SAMPLED_TRIAL","SAMPLED_KEEP_FULL",
      "HA_FULL","HA_TRIAL","CA_PREFIX_FULL","CA_PREFIX_TRIAL");
  static BiddingState auction(){
    var s=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),ME)
       .submit(new PublicBid(ME,new BidOffer(new Bid(15,Trump.NO_TRUMP))))
       .submit(new PublicBid(RIVAL,new BidOffer(new Bid(16,Trump.DIAMOND))));
    for(int j=2;j<5;j++)s=s.submit(new PublicBid(SEATS.get(j),BidPass.INSTANCE));
    return s.submit(new PublicBid(ME,new BidOffer(AWARD))).submit(new PublicBid(RIVAL,BidPass.INSTANCE));
  }
  static StandardCard card(String code){return (StandardCard)CardParser.parseList(code).get(0);}
  static PreparationPlan fixed(boolean clubs){
    return new PreparationPlan(AWARD, CardParser.parseList("D8 H4 SJ"),
       new CardFriend(card(clubs?"CA":"HA")), "research", Optional.of(card(clubs?"DA":"H5")),
       clubs?Optional.of(card("C4")):Optional.empty());
  }
  static void replay(Map<Seat,List<Card>> hands,List<Card> kitty,int allocation){
    var auction=auction();
    PreparationPlan sampled=null, kept=null;
    for(String arm:ARMS){
      try(var ledger=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(hands,kitty)){
        var round=RoundState.start(ORDER,(BiddingResult)auction.result().orElseThrow(),hands,kitty,auction.history());
        round.takeKitty(ME);
        if(arm.equals("LIVE_AUTO")){
          LIVE.advance(round); LIVE.advance(round);
        }else{
          if(sampled==null) {
            var v=round.discardView(ME);
            sampled=PLANNER.withMidToss(v,round.contractHistory(),PLANNER.chooseSampled(v,round.contractHistory()),true);
            kept=PLANNER.chooseSampledKeeping(v);
            System.out.printf("PLAN\t%d\tinexact=%s\thold16=%s%n",allocation,sampled,kept);
          }
          PreparedRoundEvaluator.applyPreparation(round,
            arm.startsWith("HA_")?fixed(false):arm.startsWith("CA_")?fixed(true):arm.equals("SAMPLED_KEEP_FULL")?kept:sampled);
        }
        var result=(arm.endsWith("_TRIAL")?TRIAL:LIVE).playToEnd(round);
        var pay=ChipEvaluation.projection(result,round.friendSelection().orElseThrow()==SpecialFriend.NONE,ME);
        System.out.printf("ENV\t%d\t%s\t%s\t%d\t%d\t%d\t%s%n",allocation,arm,result.contract(),
            result.teamPoints(),pay.immediate(),pay.nominal(),round.friendSelection().orElseThrow());
        if(allocation==0)for(var t:round.history())System.out.printf("TRICK\t%s\t%s\t%s\t%s%n",arm,t.number(),t.winner(),t.cards());
        System.out.flush();
      }
    }
  }
  public static void main(String[] args){
    int n=Integer.parseInt(args[0]);
    var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(17501482));
    var own=List.copyOf(deck.subList(0,10));var kitty=List.copyOf(deck.subList(50,53));
    var exact=new LinkedHashMap<Seat,List<Card>>();
    for(int j=0;j<5;j++)exact.put(SEATS.get(j),List.copyOf(deck.subList(10*j,10*j+10)));
    replay(exact,kitty,0);
    var unseen=new ArrayList<>(DeckFactory.create());unseen.removeAll(own);unseen.removeAll(kitty);
    var rng=new Random(50249811);
    for(int i=1;i<=n;i++){
      int draws=0; do {Collections.shuffle(unseen,rng);if(++draws>50000)throw new IllegalStateException("Cannot condition draw");}
      while(!new FirstBidPolicy(BiddingHand.from(unseen.subList(0,10))).genuine(new Bid(16,Trump.DIAMOND)));
      var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,own);
      for(int j=1;j<5;j++)hands.put(SEATS.get(j),List.copyOf(unseen.subList(10*(j-1),10*j)));
      replay(hands,kitty,i);
    }
  }
}