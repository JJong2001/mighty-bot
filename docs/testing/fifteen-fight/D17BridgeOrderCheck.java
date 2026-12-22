package mighty.bridge;

import java.util.*;
import mighty.ai.preparation.*;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.*;
import mighty.model.*;

public final class D17BridgeOrderCheck {
  static Card card(String code) { return mighty.game.deal.DeckFactory.create().stream().filter(c->c.toCode().equals(code)).findFirst().orElseThrow(); }
  public static void main(String[] args) {
    var base=new Bid(16,Trump.NO_TRUMP);
    var signal=new Bid(20,Trump.CLUB);
    var full=new Bid(20,Trump.NO_TRUMP);
    var cards=Arrays.stream("SA JK CA C6 C3 C8 C7 C5 CJ H6 HQ H5 S5".split(" "))
        .map(D17BridgeOrderCheck::card).toList();
    var bury=Arrays.stream("HQ H5 S5".split(" ")).map(D17BridgeOrderCheck::card).toList();
    var ace=(StandardCard)card("HA");
    var opening=(StandardCard)card("H6");
    var me=new Seat(0); var view=new DiscardView(me,base,cards);
    var chosen=new PreparationPlan(full,bury,new CardFriend(ace),"LONG_MAIN_FULL_RETURN",
        Optional.of(opening),Optional.empty(),Optional.of(Suit.CLUB)).withExactFriend();
    var kept=cards.stream().filter(c->!bury.contains(c)).toList();
    var order=List.of("0","1","2","3","4");
    for(boolean send:List.of(false,true)) for(boolean receive:List.of(false,true)){
      System.setProperty("mighty.experimental.declarerOrderedFullReturn",Boolean.toString(send));
      System.setProperty("mighty.experimental.friendOrderedFullReturn",Boolean.toString(receive));
      var bridge=new BridgePreparationPlans(new PreparationPlanner());
      var moves=PreparationDeclarations.discardDeclarations(view,base,List.of(base),chosen);
      if(!moves.equals(List.of(signal,full))) throw new AssertionError(moves);
      bridge.remember("d17",order,view,List.of(base),chosen,moves);
      var published=List.of(base,signal,full);
      var f=new FriendView(me,full,kept,bury,published,List.of());
      var resumed=bridge.resume("d17",order,f).orElseThrow();
      var stored=bridge.promotionPlan("d17",order,f).orElseThrow();
      if(!resumed.declarations().isEmpty() || !stored.equals(chosen))
        throw new AssertionError(resumed+" / "+stored);
      System.out.println("OK send="+send+" receive="+receive+" "+published);
    }
  }
}
