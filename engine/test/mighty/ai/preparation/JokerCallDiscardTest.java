package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingAction;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class JokerCallDiscardTest {

  private static final String GAME_12_AUCTION =
      "1=13:SPADE 2=15:SPADE 3=16:DIAMOND 4=17:CLUB 0=PASS 1=PASS 2=PASS 3=PASS";

  @Test
  void keepsGunWhenMightyFriendLeavesJokerOutside() {
    String owned = "H7 HJ C6 C10 S3 CJ D9 C9 HA CA D5 DK H4";
    var plan = choose(4, 17, Trump.CLUB, owned, GAME_12_AUCTION);
    assertEquals(new CardFriend(Rules.mighty(plan.contract().trump())), plan.friend());
    assertTrue(CardParser.parseList(owned)
        .contains(Rules.gun(plan.contract().trump())), "최종 공약에서 실제 총 보유 확인");
    assertEquals(3, java.util.Set.copyOf(plan.discarded()).size());
    assertFalse(plan.discarded().contains(Rules.gun(plan.contract().trump())),
        "With the Joker outside and Mighty called, keep the available call card");
  }

  @Test
  void callingTheJokerDoesNotRequireRetainingTheCallCard() {
    String owned = "S7 DK H9 D5 D10 HQ C3 H4 H10 HK SA D7 C8";
    var plan = choose(1, 15, Trump.HEART, owned, "1=15:HEART 2=PASS 3=PASS 4=PASS 0=PASS");
    assertEquals(3, java.util.Set.copyOf(plan.discarded()).size());
    assertTrue(CardParser.parseList(owned).containsAll(plan.discarded()));
    assertEquals(new CardFriend(Joker.INSTANCE), plan.friend());

    var heart = new Bid(15, Trump.HEART);
    var discarded = CardParser.parseList("S7 C3 C8");
    var cards = CardParser.parseList(owned);
    var kept = cards.stream().filter(c -> !discarded.contains(c)).toList();
    var view = DiscardCandidateComparison.friendView(
        new DiscardView(new Seat(1), heart, cards), heart, List.of(heart), kept, discarded);
    assertTrue(view.discardedCards().contains(Rules.gun(Trump.HEART)));
    assertFalse(view.hand().contains(Joker.INSTANCE));
    assertFalse(RetainedHandEvaluator.losesJokerControl(view, new CardFriend(Joker.INSTANCE)));
    assertTrue(RetainedHandEvaluator.losesJokerControl(view, new CardFriend(CardParser.parse("CK"))));
  }

  @Test
  void owningJokerDoesNotRequireRetainingTheCallCard() {
    String owned = "H7 HJ C6 C10 S3 CJ D9 C9 HA CA D5 DK JK";
    var plan = choose(4, 17, Trump.CLUB, owned, GAME_12_AUCTION);
    assertEquals(3, java.util.Set.copyOf(plan.discarded()).size());
    assertTrue(CardParser.parseList(owned).containsAll(plan.discarded()));
    assertFalse(plan.discarded().contains(Joker.INSTANCE));

    var club = new Bid(17, Trump.CLUB);
    var cards = CardParser.parseList(owned);
    List<mighty.model.Card> discarded =
        List.of(Rules.gun(Trump.CLUB), CardParser.parse("HJ"), CardParser.parse("H7"));
    var kept = cards.stream().filter(c -> !discarded.contains(c)).toList();
    var view = DiscardCandidateComparison.friendView(
        new DiscardView(new Seat(4), club, cards), club, List.of(club), kept, discarded);
    assertTrue(view.discardedCards().contains(Rules.gun(Trump.CLUB)));
    assertTrue(view.hand().contains(Joker.INSTANCE));
    assertFalse(RetainedHandEvaluator.losesJokerControl(view, new CardFriend(Rules.mighty(Trump.CLUB))));
  }

  @Test
  void reevaluatesGunForChangedContract() {
    var club = new Bid(17, Trump.CLUB);
    var heart = new Bid(19, Trump.HEART);
    var cards = CardParser.parseList("H7 HJ C6 C10 S3 CJ D9 C9 HA CA D5 DK C3");
    var discard = CardParser.parseList("H7 HJ S3");
    var kept = cards.stream().filter(c -> !discard.contains(c)).toList();
    var view = new DiscardView(new Seat(4), club, cards);
    var original = DiscardCandidateComparison.friendView(view, club, List.of(club), kept, discard);
    var changed = DiscardCandidateComparison.friendView(
        view, heart, List.of(club, heart), kept, discard);
    var friends = new RuleFriendPolicy();
    assertTrue(RetainedHandEvaluator.losesJokerControl(original, friends.choose(original)));
    assertFalse(RetainedHandEvaluator.losesJokerControl(changed, friends.choose(changed)));
  }

  private static PreparationPlan choose(int self, int points, Trump trump, String cards,
      String auction) {
    var bid = new Bid(points, trump);
    var bids = Arrays.stream(auction.split(" ")).map(token -> {
      var entry = token.split("=", 2);
      BiddingAction action = BidPass.INSTANCE;
      if (!entry[1].equals("PASS")) {
        var offer = entry[1].split(":", 2);
        action = new BidOffer(new Bid(Integer.parseInt(offer[0]), Trump.valueOf(offer[1])));
      }
      return new PublicBid(new Seat(Integer.parseInt(entry[0])), action);
    }).toList();
    return new PreparationPlanner().choose(
        new DiscardView(new Seat(self), bid, CardParser.parseList(cards), bids), bid, List.of(bid));
  }
}
