package mighty.bridge;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mighty.ai.preparation.OrderedFullReturnDeclarations;
import mighty.ai.preparation.PreparationDeclarations;
import mighty.ai.preparation.PreparationPlan;
import mighty.ai.preparation.PreparationPlanner;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.observation.FriendView;
import mighty.model.StandardCard;
import mighty.model.Trump;

public final class D14OrderedReturnBridgeCheck {
  public static void main(String[] args) {
    System.setProperty(OrderedFullReturnDeclarations.PROPERTY, "true");
    var seat = new Seat(0);
    var award = new Bid(16, Trump.NO_TRUMP);
    var full = new Bid(20, Trump.NO_TRUMP);
    var order = List.of("a","b","c","d","e");
    var cards = CardParser.parseList("SA SK S9 HA HQ H4 CA C9 C4 JK DQ HJ H8");
    var mud = CardParser.parseList("DQ C9 C4");
    var plan = new PreparationPlan(full, mud, new CardFriend(CardParser.parse("HK")), "D14",
        Optional.of((StandardCard) CardParser.parse("CA")), Optional.of((StandardCard) CardParser.parse("H4"))).withExactFriend();
    var view = new DiscardView(seat, award, cards);
    var initial = List.of(award);
    var pending = new BridgePreparationPlans(new PreparationPlanner());
    var declarations = PreparationDeclarations.discardDeclarations(view, award, initial, plan);
    var expected = List.of(new Bid(20, Trump.HEART), new Bid(20, Trump.SPADE), full);
    if (!declarations.equals(expected)) throw new AssertionError(declarations);
    pending.remember("L2-D14", order, view, initial, plan, declarations);
    var kept=new ArrayList<>(cards);
    kept.removeAll(mud);
    var received=new FriendView(seat, award, kept, mud, initial);
    var remaining=pending.resume("L2-D14", order, received).orElseThrow().declarations();
    if (!remaining.equals(expected)) throw new AssertionError(remaining);
    var history = new ArrayList<>(initial);
    history.addAll(remaining);
    var ready=new FriendView(seat,full,kept,mud,history);
    if (!pending.promotionPlan("L2-D14",order,ready).orElseThrow().friend().equals(plan.friend())) {
      throw new AssertionError("friend plan lost after ordered revisions");
    }
    System.out.println("D14 bridge: HEART, SPADE, NO_TRUMP retained in order and friend plan preserved");
  }
}
