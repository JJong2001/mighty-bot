package mighty.ai.bidding;
import java.time.Duration;
import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.model.Trump;
public class D19BiddingBudgetProbe {
 public static void main(String[] args){
  boolean on=Boolean.parseBoolean(args[0]);
  System.setProperty(PersonalStrategyDefaults.D19,Boolean.toString(on));
  var seats=List.of(new Seat(0),new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  var opp=seats.get(4);var self=seats.get(0);
  for(String text:List.of("D9 D5 SA HK C9 DA D4 D7 DQ H4","CQ C5 C10 SJ C4 H8 SA CK H3 D4","SA HK H4 C5 D6 C10 DJ CJ H5 C3")){
   var bidding=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),opp)
       .submit(new PublicBid(opp,new BidOffer(new Bid(15,Trump.HEART))));
   var v=new BiddingView(self,CardParser.parseList(text),40,bidding);
   var policy=new RuleBiddingPolicy(Duration.ofSeconds(10));
   long t=System.nanoTime();var a=policy.choose(v);long ms=(System.nanoTime()-t)/1_000_000;
   System.out.printf("RESULT\t%b\t%s\t%s\t%d\t%b%n",on,text,a,ms,LegalBiddingActions.bidAndPassActions(bidding).contains(a));
  }
 }
}
