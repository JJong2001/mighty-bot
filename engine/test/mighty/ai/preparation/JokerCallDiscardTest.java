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
    var plan = choose(4, 17, Trump.CLUB,
        "H7 HJ C6 C10 S3 CJ D9 C9 HA CA D5 DK H4", GAME_12_AUCTION);
    assertEquals(CardParser.parseList("H7 HJ H4"), plan.discarded());
    assertEquals(new CardFriend(Rules.mighty(Trump.CLUB)), plan.friend());
  }

  @Test
  void keepsExistingDiscardsWhenJokerIsTheFriend() {
    var plan = choose(1, 15, Trump.HEART,
        "S7 DK H9 D5 D10 HQ C3 H4 H10 HK SA D7 C8",
        "1=15:HEART 2=PASS 3=PASS 4=PASS 0=PASS");
    assertEquals(CardParser.parseList("S7 C3 C8"), plan.discarded());
    assertEquals(new CardFriend(Joker.INSTANCE), plan.friend());
  }

  @Test
  void keepsExistingDiscardsWhenDeclarerHoldsJoker() {
    var plan = choose(4, 17, Trump.CLUB,
        "H7 HJ C6 C10 S3 CJ D9 C9 HA CA D5 DK JK", GAME_12_AUCTION);
    assertEquals(CardParser.parseList("H7 HJ S3"), plan.discarded());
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
