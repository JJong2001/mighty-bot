package mighty.ai.bidding;
import java.util.*;
import java.util.logging.*;
import mighty.ai.preparation.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.model.*;
public class BeforeFifteen {
  public static void main(String... args) {
    var log=Logger.getLogger("mighty.ai.contract");
    log.setUseParentHandlers(false);
    log.setLevel(Level.FINE);
    var h=new ConsoleHandler(); h.setLevel(Level.FINE); log.addHandler(h);
    var cards=CardParser.parseList("S7 S8 HA HK HQ H10 H9 H7 C4 JK");
    var me=new Seat(0); var them=new Seat(1);
    var nt=new Bid(16,Trump.NO_TRUMP); var hearts=new Bid(17,Trump.HEART);
    var history=new ArrayList<PublicBid>(List.of(new PublicBid(me,new BidOffer(new Bid(15,Trump.NO_TRUMP))),
      new PublicBid(them,new BidOffer(new Bid(16,Trump.DIAMOND)))));
    for(int i=2;i<5;i++) history.add(new PublicBid(new Seat(i),BidPass.INSTANCE));
    history.add(new PublicBid(me,new BidOffer(nt))); history.add(new PublicBid(them,BidPass.INSTANCE));
    var hand=BiddingHand.from(cards);
    System.out.println("legal "+ContractChangeRules.canChange(nt,nt,hearts,GamePhase.BEFORE_KITTY));
    System.out.println("fast "+PreparationPlanner.beforePublicBid(hand,nt,nt,me,history).orElse(nt));
    long start=System.nanoTime();
    System.out.printf("live %s ms %.1f%n",new PreparationPlanner().beforeKittyContract(cards,nt,nt,me,history),
      (System.nanoTime()-start)/1e6);
  }
}
