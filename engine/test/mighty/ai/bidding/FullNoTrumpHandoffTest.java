package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import mighty.ai.planning.NoTrumpOpeningPlan.Purpose;
import mighty.ai.planning.NoTrumpOpeningPlanner;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.TrickNumber;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.NonDeclarerInfo;
import mighty.game.observation.ObservationFactory;
import mighty.game.round.RoundSettlement;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FullNoTrumpHandoffTest {

  private static final List<Seat> SEATS = AuctionDisguiseReplay.SEATS;
  private static final PlayOrder ORDER =
      PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final Bid FULL = new Bid(20, Trump.NO_TRUMP);
  private static final List<Bid> REQUEST =
      List.of(new Bid(16, Trump.CLUB), new Bid(18, Trump.DIAMOND),
          new Bid(20, Trump.DIAMOND), new Bid(20, Trump.HEART), FULL);

  @Test
  void seedEightPublishesOnlyLegalPreparationChangesAndSettlesWithoutForcing() {
    var deal = AuctionDisguiseReplay.deal(8);
    var focus = AuctionDisguiseReplay.view();
    var auction = AuctionContinuation.finish(focus, new BidOffer(AuctionDisguiseReplay.DISGUISE),
        deal.hands(), AuctionContinuation.lightPolicy());
    var round = RoundState.start(ORDER, auction.award(), deal.hands(), deal.kitty(),
        auction.bidding().history());
    var service = RoundService.strategic();
    var awarded = auction.award().contract();
    for (var phase : List.of(mighty.game.GamePhase.BEFORE_KITTY, mighty.game.GamePhase.DISCARD,
        mighty.game.GamePhase.FRIEND)) {
      assertEquals(phase, round.phase());
      var old = round.contractHistory();
      service.advance(round);
      var next = round.contractHistory();
      assertEquals(old, next.subList(0, old.size()));
      Bid current = old.get(old.size() - 1);
      for (var offered : next.subList(old.size(), next.size())) {
        assertNotEquals(current, offered);
        assertTrue(mighty.game.bidding.ContractChangeRules.canChange(awarded, current, offered, phase));
        current = offered;
      }
      assertEquals(current, round.contract());
    }
    var result = service.playToEnd(round);
    assertEquals(mighty.game.GamePhase.FINISHED, round.phase());
    assertEquals(auction.award().declarer(), result.declarer());
    assertEquals(round.contract(), result.contract());
    assertTrue(round.friendSelection().isPresent());
    boolean solo = round.friendSelection().orElseThrow() == mighty.game.friend.SpecialFriend.NONE;
    assertEquals(0, RoundSettlement.nominal(result, solo).values().stream().mapToInt(Integer::intValue).sum());
  }
  @Test
  void repeatedSuitIsPrimaryAndLastFullSuitIsFallback() {
    assertEquals(List.of(Suit.DIAMOND, Suit.HEART), PublicContractHistory.fullNoTrumpReturns(REQUEST));
    assertEquals(List.of(Suit.HEART), PublicContractHistory.fullNoTrumpReturns(
        List.of(new Bid(16, Trump.CLUB), new Bid(20, Trump.DIAMOND),
            new Bid(20, Trump.HEART), FULL)));
    assertEquals(card("D5"), friendLead("D4 D5 H4 H5 CK CJ C9 S7 S8"));
    assertEquals(card("H5"), friendLead("H4 H5 CK CJ C9 S7 S8 S9 SJ"));
  }

  @Test
  void friendCashesIndependentTopBeforeReturningTheRequestedSuit() {
    assertEquals(card("HA"), friendLead("D4 D5 HA H5 CK CJ C9 S7 S8"));
    assertEquals(card("D5"), friendLead("D4 D5 H5 CK CJ C9 S7 S8",
        trick(2, 0, "HA", "H6", "H7", "H8", "H9")));
  }

  @Test
  void singletonSideHandoffAndTopPromotionAreDifferentPlans() {
    var buried = CardParser.parseList("H2 S2 S3");
    var friend = new CardFriend(card("SA"));
    var promotion = NoTrumpOpeningPlanner.plan(
        BiddingHand.from(CardParser.parseList("H3 H8 HT HK HA CA CK D4 SQ JK")),
        buried, friend, 20, List.of(FULL));
    // ♠K가 밖에 있어 위 손패는 별도 사이드 패배가 한 장 더 남습니다.
    assertEquals(Purpose.RUN_TO_PROMOTE_PARTNER, promotion.purpose());
    assertEquals(card("HA"), promotion.opening().orElseThrow());

    var sureReturn = NoTrumpOpeningPlanner.plan(
        BiddingHand.from(CardParser.parseList("H3 H8 HT HK HA CA CK D4 SK JK")),
        buried, friend, 20, List.of(FULL));
    assertEquals(Purpose.MIGHTY_HANDOFF, sureReturn.purpose());
    assertEquals(card("D4"), sureReturn.opening().orElseThrow());
    assertEquals(Suit.HEART, sureReturn.returnSuit().orElseThrow());
  }

  private static StandardCard friendLead(String hand, PublicTrick... later) {
    var history = new java.util.ArrayList<PublicTrick>();
    history.add(trick(1, 2, "C4", "CQ", "C2", "SA", "C3"));
    history.addAll(List.of(later));
    var view = ObservationFactory.create(SEATS.get(0),
        new NonDeclarerInfo(CardParser.parseList(hand)), FULL, new CardFriend(card("SA")),
        new Context(ORDER, SEATS.get(2), new RevealedFriend(SEATS.get(0)), history, REQUEST),
        List.of());
    return (StandardCard) new RulePlayPolicy().choose(view).card();
  }

  private static PublicTrick trick(int number, int leader, String... codes) {
    var plays = java.util.stream.IntStream.range(0, codes.length)
        .mapToObj(i -> new PublicPlay(SEATS.get((leader + i) % SEATS.size()),
            new StandardPlay(card(codes[i]), false)))
        .toList();
    return new PublicTrick(new TrickNumber(number), plays, SEATS.get(0));
  }

  private static StandardCard card(String code) {
    return (StandardCard) CardParser.parse(code);
  }
}
