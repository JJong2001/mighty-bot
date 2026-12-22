package mighty.ai.preparation;
import java.util.*;
import mighty.game.bidding.*;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.model.*;
public class OpeningFriendCandidateAudit {
 public static void main(String[] args){
  var shapes=new ArrayList<OpeningFriendRecheck.Shape>();
  shapes.addAll(OpeningFriendRecheck.shapes(32,78261222,false).stream().filter(OpeningFriendRecheck.Shape::mighty).toList());
  shapes.addAll(OpeningFriendRecheck.shapes(32,98261222,true));
  int n=0,first=0,exact=0,remapped=0;
  for(var s:shapes){
    var seen=new ArrayList<Card>(s.initial());seen.addAll(s.kitty());var bid=new Bid(15,s.trump());
    var view=new DiscardView(OpeningFriendRecheck.D,bid,seen);
    var plan=new PreparationPlan(bid,s.buried(),new CardFriend(Joker.INSTANCE),"audit",Optional.of(s.lead()));
    var options=PromotionFriendComparison.alternatives(seen,plan);
    boolean any=options.stream().anyMatch(c->c.plan().friend()==SpecialFriend.FIRST_TRICK);
    boolean same=options.stream().anyMatch(c->c.plan().friend()==SpecialFriend.FIRST_TRICK&&c.plan().openingLead().equals(plan.openingLead()));
    var direct=PromotionFriendComparison.preferLowOpening(view,plan);
    n++; if(any)first++;if(same)exact++;if(!direct.openingLead().equals(plan.openingLead()))remapped++;
    if(!same)System.out.printf("MISSING\t%d\t%s\t%s\t%s\t%s%n",s.id(),s.trump(),s.kept(),s.lead(),options);
  }
  System.out.printf("SUMMARY\t%d\t%d\t%d\t%d%n",n,first,exact,remapped);
 }
}
