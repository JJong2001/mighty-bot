package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.ChipEvaluation;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NoTrumpRebidRiskTest {
  private static final Bid DIAMOND = new Bid(15, Trump.DIAMOND);
  private static final Bid CLUB = new Bid(16, Trump.CLUB);
  private static final String DISCONNECTED = "S2 S7 SJ HA D9 DQ C4 C5 CA JK S10 D2 HJ";
  private static final String ESTABLISHED = "S2 S7 SJ HA HK HQ HJ D9 DQ C4 C5 CA JK";
  private static final Bid NO_TRUMP = new Bid(17, Trump.NO_TRUMP);
  private static final String HAND = "S7 SK D3 D5 D7 D9 DA C2 C7 CJ CQ CK JK";

  private static PreparationPlan upgrade() {
    return new PreparationPlan(NO_TRUMP, CardParser.parseList("C2 D3 S7"),
        new CardFriend(CardParser.parse("SA")), "", Optional.of((StandardCard) CardParser.parse("CK")));
  }

  @Test
  void detectsTheLongSuitGapWithoutTreatingItsAceAsAContinuation() {
    var seen = CardParser.parseList(HAND);
    assertTrue(NoTrumpRebidRisk.requiresConfirmation(DIAMOND, seen, upgrade()));
    assertFalse(NoTrumpRebidRisk.requiresConfirmation(NO_TRUMP, seen, upgrade()));
    var established = CardParser.parseList("S7 SK D3 D5 D7 D9 DA C2 C7 CQ CK CA JK");
    assertFalse(NoTrumpRebidRisk.requiresConfirmation(DIAMOND, established, upgrade()));
    var ownsBoth = CardParser.parseList("S7 SA D3 D5 D7 D9 DA C2 C7 CJ CQ CK JK");
    var withClubAceFriend = new PreparationPlan(NO_TRUMP, upgrade().discarded(),
        new CardFriend(CardParser.parse("CA")), "", upgrade().openingLead());
    assertFalse(NoTrumpRebidRisk.requiresConfirmation(DIAMOND, ownsBoth, withClubAceFriend));
  }

  @Test
  void retainsBothImmediateBuriedPointAndLongerPromotedSideForTheCurrentContract() {
    var view = new DiscardView(new Seat(0), DIAMOND, CardParser.parseList(HAND));
    var plans = new DiscardPlanExplorer().explore(view, DIAMOND);
    var olds = Set.copyOf(CardParser.parseList("C2 CJ S7"));
    var keepsJ = Set.copyOf(CardParser.parseList("C2 C7 S7"));
    assertTrue(plans.stream().anyMatch(c -> c.plan().contract().equals(DIAMOND)
        && Set.copyOf(c.plan().discarded()).equals(olds)));
    assertTrue(plans.stream().anyMatch(c -> c.plan().contract().equals(DIAMOND)
        && Set.copyOf(c.plan().discarded()).equals(keepsJ)));
    assertTrue(plans.stream().anyMatch(c -> c.plan().contract().equals(NO_TRUMP)
        && NoTrumpRebidRisk.requiresConfirmation(DIAMOND, view.hand(), c.plan())
        && c.estimatedLosses() > 0));
  }

  @Test
  void twoDevelopmentSuitsWithMissingHonorsNeedConfirmation() {
    var plan = new PreparationPlan(NO_TRUMP, CardParser.parseList("C4 C5 HJ"),
        new CardFriend(CardParser.parse("SA")), "", Optional.of((StandardCard) CardParser.parse("HA")));
    assertTrue(NoTrumpRebidRisk.requiresConfirmation(CLUB, CardParser.parseList(DISCONNECTED), plan));

    var oneGap = CardParser.parseList("S2 S7 SJ HA D9 DQ C4 C5 CA JK S10 DK HJ");
    assertFalse(NoTrumpRebidRisk.requiresConfirmation(CLUB, oneGap, plan));
  }

  @Test
  void liveLedgerStillAllowsASeventeenNoTrumpWithAnEstablishedSide() {
    assertEquals(NO_TRUMP, afterClub(ESTABLISHED, Trump.SPADE).contract());
  }

  @Test
  void liveLedgerDoesNotPayForDisconnectedHonorsByRaisingSixteenClubs() {
    assertEquals(CLUB, afterClub(DISCONNECTED, Trump.SPADE).contract());
    assertEquals(CLUB, afterClub(DISCONNECTED, Trump.HEART).contract());
  }

  private static PreparationPlan afterClub(String hand, Trump priorSuit) {
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var self = seats.get(0);
    var balances = new java.util.LinkedHashMap<Seat, Integer>();
    seats.forEach(seat -> balances.put(seat, 40));
    var auction = new java.util.ArrayList<PublicBid>();
    auction.add(new PublicBid(seats.get(4), new BidOffer(new Bid(15, priorSuit))));
    auction.add(new PublicBid(self, new BidOffer(CLUB)));
    seats.subList(1, 5).forEach(seat -> auction.add(new PublicBid(seat, BidPass.INSTANCE)));
    var view = new DiscardView(self, CLUB, CardParser.parseList(hand), auction);
    try (var chips = ChipEvaluation.bind(new ChipEvaluation.Table(seats, balances, 0), self)) {
      return new PreparationPlanner().choose(view, CLUB, List.of(CLUB));
    }
  }

  @Test
  void weakFullSuitedCannotBypassConfirmationButEstablishedTrumpCan() {
    var full = new PreparationPlan(new Bid(20, Trump.DIAMOND), CardParser.parseList("C2 CJ S7"),
        new CardFriend(CardParser.parse("SA")), "", Optional.of((StandardCard) CardParser.parse("CK")));
    assertTrue(NoTrumpRebidRisk.requiresPreparedConfirmation(DIAMOND, CardParser.parseList(HAND), full));
    assertFalse(NoTrumpRebidRisk.requiresPreparedConfirmation(DIAMOND,
        CardParser.parseList("S7 SK DK DQ DJ D9 DA C2 C7 CJ CQ CK JK"), full));
  }

  @Test
  void theFastSamplerDoesNotPublishAnUnconfirmedRiskyUpgrade() {
    var view = new DiscardView(new Seat(0), DIAMOND, CardParser.parseList(HAND));
    var sampled = new PreparationPlanner().chooseSampled(view, List.of(DIAMOND));
    assertFalse(NoTrumpRebidRisk.requiresPreparedConfirmation(DIAMOND, view.hand(), sampled));
  }

  @Test
  void liveLedgerKeepsFifteenDiamondRatherThanUnconfirmedSeventeenOrTwenty() {
    var self = new Seat(0);
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var balances = new java.util.LinkedHashMap<Seat, Integer>();
    seats.forEach(seat -> balances.put(seat, 40));
    var auction = new java.util.ArrayList<mighty.game.bidding.PublicBid>();
    auction.add(new mighty.game.bidding.PublicBid(self, new mighty.game.bidding.BidOffer(DIAMOND)));
    seats.subList(1, 5).forEach(seat -> auction.add(
        new mighty.game.bidding.PublicBid(seat, mighty.game.bidding.BidPass.INSTANCE)));
    var view = new DiscardView(self, DIAMOND, CardParser.parseList(HAND), auction);
    try (var chips = mighty.game.round.ChipEvaluation.bind(
        new mighty.game.round.ChipEvaluation.Table(seats, balances, 0), self)) {
      var plan = new PreparationPlanner().choose(view, DIAMOND, List.of(DIAMOND));
      assertEquals(DIAMOND, plan.contract());
      assertEquals(new CardFriend(CardParser.parse("SA")), plan.friend());
    }
  }

}
