package mighty.ai.preparation;
import java.util.*;
import mighty.game.bidding.*;
import mighty.game.observation.*;
import mighty.game.friend.*;
import mighty.model.*;
import mighty.game.round.ChipEvaluation;
public class D19PolicyStudy {
 public static void main(String[] args){
  int n=Integer.parseInt(args[0]); boolean live=args[1].equals("live");
  var shapes=OpeningFriendRecheck.shapes(n,98261222,true);
  for(var s:shapes){
   for(String level:args[2].split(",")){
    var bid=new Bid(Integer.parseInt(level),s.trump());
    var seen=new ArrayList<Card>(s.initial());seen.addAll(s.kitty());
    var view=new DiscardView(OpeningFriendRecheck.D,bid,seen,List.of(new PublicBid(OpeningFriendRecheck.D,new BidOffer(bid))));
    var base=new PreparationPlan(bid,s.buried(),new CardFriend(Joker.INSTANCE),"baseline",Optional.of(s.lead()));
    try(var ledger=ChipEvaluation.bind(OpeningFriendRecheck.TABLE,OpeningFriendRecheck.D)){
      var p=PromotionFriendComparison.preferLowOpening(view,base);
      long start=System.nanoTime();
      var st=PromotionFriendComparison.developmentStudy(view,p,!live,live?8_000_000_000L:250_000_000L);
      long ms=(System.nanoTime()-start)/1_000_000;
      var selected=st.map(PromotionFriendComparison.DevelopmentStudy::selected).orElse(p);
      System.out.printf("RESULT\t%d\t%d\t%d\t%s\t%s\t%s\t%s\t%d\t%b\t%s%n",s.id(),bid.points(),s.trumps(),s.kept(),s.lead(),selected.friend(),selected.openingLead().orElse(null),ms,st.isPresent(),st.orElse(null));
      System.out.flush();
    }
   }
  }
 }
}
