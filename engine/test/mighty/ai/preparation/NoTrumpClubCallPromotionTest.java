package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.ai.planning.distribution.NoTrumpDistributionEvaluator;
import mighty.application.round.RoundPreparation;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingResult;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.RoundState;
import mighty.model.Card;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NoTrumpClubCallPromotionTest {

  private static final Bid SEVENTEEN_NO_TRUMP = new Bid(17, Trump.NO_TRUMP);

  @Test
  void clubAcePromotesKing() {
    assertPromotion("CK C3", "CA", "CK", 1, 1);
  }

  @Test
  void clubKingPromotesQueenWithoutCountingAce() {
    assertPromotion("CA CQ C3", "CK", "CQ", 1, 2);
  }

  @Test
  void clubAcePromotesTwoCards() {
    assertPromotion("CK CQ C3", "CA", "CK CQ", 2, 2);
  }

  @Test
  void clubQueenPromotesJack() {
    assertPromotion("CA CK CJ C3", "CQ", "CJ", 1, 3);
  }

  @Test
  void clubKingPromotesQueenAndJack() {
    assertPromotion("CA CQ CJ C3", "CK", "CQ CJ", 2, 3);
  }

  @Test
  void neitherContiguousTopRunGainsAnotherTop() {
    assertTrue(promotions("CA CK C3", "").isEmpty());
    assertTrue(promotions("CA CK CQ C3", "").isEmpty());
  }

  @Test
  void countsNewTopWithoutPointValue() {
    assertPromotion("CA CK CQ CJ C9 C3", "C10", "C9", 0, 5);
  }

  @Test
  void excludesCardsBelowTheGunAndKnownBuriedCards() {
    assertTrue(promotions("CA CK CQ CJ C10 C9 C8 C7 C6 C5 C4 C3", "").isEmpty());
    assertTrue(promotions("CK C3", "CA").isEmpty());
  }

  @Test
  void excludesJokerAndMissingGun() {
    assertTrue(promotions("CK C3 JK", "").isEmpty());
    assertTrue(promotions("CK C3", "JK").isEmpty());
    assertTrue(promotions("CK", "C3").isEmpty());
    assertTrue(promotions("CK", "").isEmpty());
  }

  @Test
  void preparedComparisonRespectsSuitedContract() {
    var hand = BiddingHand.from(CardParser.parseList("C3 CK HA HQ HJ H7 H8 H4 DA SA"));
    var friend = new CardFriend(CardParser.parse("JK"));
    var suited = new Bid(17, Trump.HEART);
    assertEquals(
        friend,
        NoTrumpDistributionEvaluator.bestSupport(
            hand, CardParser.parseList("D6 D9 C9"), suited, List.of(suited), friend));
  }

  @Test
  void keepsThePromotionResourcesForEitherExecutableNamedFriend() {
    var declarer = new Seat(3);
    var awarded = new Bid(15, Trump.HEART);
    var history = List.of(awarded, SEVENTEEN_NO_TRUMP);
    var auction = List.of(
        new PublicBid(new Seat(1), new BidOffer(new Bid(13, Trump.HEART))),
        new PublicBid(new Seat(2), BidPass.INSTANCE),
        new PublicBid(declarer, new BidOffer(awarded)),
        new PublicBid(new Seat(4), BidPass.INSTANCE),
        new PublicBid(new Seat(0), BidPass.INSTANCE),
        new PublicBid(new Seat(1), BidPass.INSTANCE));
    var view = new DiscardView(
        declarer,
        SEVENTEEN_NO_TRUMP,
        CardParser.parseList("D7 DK C3 HJ S7 HA CA H9 SA HK SK DA CQ"),
        auction);
    var round = roundAtDiscard(view, awarded);
    var preparation = new RoundPreparation(new PreparationPlanner(), new RuleFriendPolicy());
    preparation.discard(
        round, bid -> round.reviseContract(declarer, bid), cards -> round.discard(declarer, cards));
    var ready = round.friendView(declarer);
    assertEquals(Set.copyOf(view.hand()).size() - 3, ready.hand().size());
    preparation.chooseFriend(
        round,
        bid -> round.reviseContract(declarer, bid),
        friend -> round.chooseFriend(declarer, friend));
    var friend = round.friendSelection().orElseThrow();
    // 곱노와 풀노 모두 비교하되 지정에 필요한 승격 카드와 총은 실제 버림 이후 검사한다.
    assertTrue(List.of(SEVENTEEN_NO_TRUMP, new Bid(20, Trump.NO_TRUMP)).contains(round.contract()),
        () -> "Unexpected contract " + round.contract());
    assertTrue(ready.hand().contains(CardParser.parse("C3")), ready.hand()::toString);
    if (friend.equals(new CardFriend(CardParser.parse("CK")))) {
      assertTrue(ready.hand().contains(CardParser.parse("CQ")),
          "A CK call should not bury its own promotable CQ");
    } else {
      assertEquals(new CardFriend(CardParser.parse("HQ")), friend);
      assertTrue(ready.hand().containsAll(CardParser.parseList("HA HK H9 C3")),
          "The alternate HQ call needs the retained heart sequence and the Joker call");
    }
    var opening = round.currentView();
    assertTrue(new mighty.ai.play.PlayFacts(opening).legalActions()
        .contains(new mighty.ai.play.RulePlayPolicy().choose(opening)));

  }

  private static RoundState roundAtDiscard(DiscardView view, Bid awarded) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var outside = DeckFactory.create().stream().filter(card -> !view.hand().contains(card)).toList();
    var hands = new HashMap<Seat, List<Card>>();
    int offset = 0;
    for (Seat seat : seats) {
      if (seat.equals(view.self())) {
        hands.put(seat, view.hand().subList(0, 10));
      } else {
        hands.put(seat, outside.subList(offset, offset + 10));
        offset += 10;
      }
    }
    var round = RoundState.start(
        order, new BiddingResult(view.self(), awarded), hands, view.hand().subList(10, 13), view.auction());
    round.takeKitty(view.self());
    round.reviseContract(view.self(), view.contract());
    return round;
  }

  private static void assertPromotion(String hand, String friend, String promoted, int points, int tops) {
    var options = promotions(hand, "");
    assertEquals(1, options.size());
    var option = options.get(0);
    assertEquals(CardParser.parse(friend), option.friend());
    assertEquals(CardParser.parseList(promoted), option.promoted());
    assertEquals(points, option.promotedPoints());
    assertEquals(tops, option.topCards());
  }

  private static List<NoTrumpPlanner.ClubCallPromotion> promotions(String hand, String buried) {
    return NoTrumpPlanner.clubCallPromotions(
        BiddingHand.from(CardParser.parseList(hand)),
        buried.isEmpty() ? List.of() : CardParser.parseList(buried));
  }
}
