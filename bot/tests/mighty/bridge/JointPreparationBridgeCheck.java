package mighty.bridge;

import java.util.*;
import mighty.ai.preparation.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.observation.FriendView;
import mighty.model.Card;
import mighty.model.Trump;

public final class JointPreparationBridgeCheck {
  public static void main(String[] args) {
    var seat = new Seat(0);
    var bid = new Bid(16,Trump.NO_TRUMP);
    var order = List.of("a","b","c","d","e");
    var cards = CardParser.parseList("SA SJ DA D8 HK H4 CQ CJ C10 C9 C8 C4 JK");
    var mud = CardParser.parseList("SJ D8 H4");
    var friend = new CardFriend(CardParser.parse("CA"));
    var pending = new BridgePreparationPlans(new PreparationPlanner());
    for (var target : List.of(new Bid(18,Trump.CLUB),new Bid(20,Trump.NO_TRUMP))) {
      var view = new DiscardView(seat,bid,cards);
      var plan = new PreparationPlan(target,mud,friend,"evaluated").withExactFriend();
      var before = PreparationDeclarations.discardDeclarations(view,bid,List.of(bid),plan);
      pending.remember("e02",order,view,List.of(bid),plan,before);
      var history = new ArrayList<Bid>(List.of(bid)); history.addAll(before);
      var kept = new ArrayList<Card>(cards); kept.removeAll(mud);
      var beforeFriend = new FriendView(seat,target,kept,mud,history,List.of());
      var declarations = pending.resume("e02",order,beforeFriend).orElseThrow().declarations();
      history.addAll(declarations);
      var actual = new FriendView(seat,target,kept,mud,history,List.of());
      if (!pending.promotionPlan("e02",order,actual).orElseThrow().friend().equals(friend)) {
        throw new AssertionError("scored friend lost despite exact matching history");
      }
    }
    System.out.println("E02 bridge: exact friend preserved for suited and no-trump without a planned lead");
  }
}