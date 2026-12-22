package mighty.ai.bidding;

import java.util.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.model.*;
import static mighty.ai.bidding.B08R2Pilot.*;

public class B08R2Checks {
  static void check(Trump first, int points, Trump suit, boolean allow, boolean expected){
    var deck=new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck,new Random(19120920L));
    var state=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),me)
        .submit(new PublicBid(me,bid(15,first))).submit(new PublicBid(rival,bid(points,suit)));
    for(int i=2;i<5;i++) state=state.submit(new PublicBid(seats.get(i),BidPass.INSTANCE));
    var view=new BiddingView(me,deck.subList(0,10),40,state);
    var nt=bid(16,Trump.NO_TRUMP);
    var decision=NoTrumpRebidRevised.priorityResponse(view,state.highestBid().orElseThrow(),
        allow?List.of(nt):List.of());
    if(!decision.equals(expected?Optional.of(nt):Optional.empty()))throw new AssertionError(decision);
  }
  public static void main(String[] args){
    String key=NoTrumpRebidRevised.PRIORITY;
    if(Boolean.getBoolean(key))throw new AssertionError("expected default OFF");
    check(Trump.NO_TRUMP,16,Trump.SPADE,true,false);
    System.setProperty(key,"true");
    check(Trump.NO_TRUMP,16,Trump.SPADE,true,true);
    check(Trump.NO_TRUMP,16,Trump.SPADE,false,false);
    check(Trump.CLUB,16,Trump.SPADE,true,false);
    check(Trump.NO_TRUMP,16,Trump.NO_TRUMP,true,false);
    check(Trump.NO_TRUMP,17,Trump.SPADE,true,false);
    System.clearProperty(key);
    check(Trump.NO_TRUMP,16,Trump.SPADE,true,false);
    System.out.println("7/7");
  }
}
