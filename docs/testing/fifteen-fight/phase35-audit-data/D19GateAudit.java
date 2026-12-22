package mighty.ai.preparation;
import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.ChipEvaluation;
import mighty.model.*;
public final class D19GateAudit {
  public static void main(String[] args) {
    var c=new Bid(16,Trump.DIAMOND);
    var v=new DiscardView(Phase35CandidateAudit.ME,c,CardParser.parseList("D9 D5 SA HK DA D4 D7 DQ H4 D2 C9 CJ CQ"),List.of(new PublicBid(Phase35CandidateAudit.ME,new BidOffer(c))));
    var baseline=new PreparationPlan(c,CardParser.parseList("C9 CJ CQ"),new CardFriend(Joker.INSTANCE),"diagnostic incumbent",Optional.of((StandardCard)CardParser.parse("H4")));
    try(var ledger=ChipEvaluation.bind(Phase35CandidateAudit.TABLE,Phase35CandidateAudit.ME)){
      System.out.println("ELIGIBLE "+PromotionFriendComparison.developmentEligible(v,baseline));
      System.out.println("GROUP "+PromotionFriendComparison.developmentGroup(v.hand(),baseline,(StandardCard)CardParser.parse("H4")));
      for(boolean quick:List.of(true,false)){
        long t=System.nanoTime();
        System.out.println("D19_GATE "+quick+" "+PromotionFriendComparison.developmentStudy(v,baseline,quick,30_000_000_000L)+" elapsedMs="+((System.nanoTime()-t)/1_000_000L));
      }
    }
  }
}
