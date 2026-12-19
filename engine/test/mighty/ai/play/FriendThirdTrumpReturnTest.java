package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FriendThirdTrumpReturnTest {
  private static final Trump TRUMP = Trump.DIAMOND;

  private static View friendOnLead(int points, String own, String designated, List<PublicTrick> history) {
    return view(1, 0, TRUMP, points, own, "", new CardFriend(card(designated)),
        new RevealedFriend(new Seat(1)), history, List.of());
  }

  private static View game62() {
    var position = friendOnLead(17, "H4 H8 D8 C5 H9 S4", "JK", List.of(
        row(1, TRUMP, p(0, "SK"), p(1, "S9"), p(2, "S10"), p(3, "S5"), p(4, "S2")),
        row(2, TRUMP, p(0, "DJ"), p(1, "JK"), p(2, "DA"), p(3, "D6"), p(4, "D2")),
        row(3, TRUMP, p(1, "CA"), p(2, "C6"), p(3, "C8"), p(4, "C10"), p(0, "S7")),
        row(4, TRUMP, p(1, "DQ"), p(2, "C9"), p(3, "S6"), p(4, "D3"), p(0, "D10"))));
    var c = position.context();
    var award = new Bid(15, Trump.NO_TRUMP);
    var auction = List.of(
        new PublicBid(new Seat(4), new BidOffer(new Bid(13, TRUMP))),
        new PublicBid(new Seat(0), new BidOffer(award)),
        new PublicBid(new Seat(1), BidPass.INSTANCE),
        new PublicBid(new Seat(2), BidPass.INSTANCE),
        new PublicBid(new Seat(3), BidPass.INSTANCE),
        new PublicBid(new Seat(4), BidPass.INSTANCE));
    return new View(position.self(), position.privateInfo(), position.role(), position.contract(),
        position.friendSelection(), new Context(c.playOrder(), c.declarer(), c.friendStatus(),
            c.history(), List.of(award, position.contract()), auction), position.trick());
  }

  @Test
  void returnsThirdTrumpFromGame62RecordedObservation() {
    assertEquals(card("D8"), new RulePlayPolicy().choose(game62()).card());
  }

  @Test
  void doesNotReturnWhenAllExternalTrumpsHaveBeenPlayed() {
    var view = friendOnLead(17, "H4 H8 D8 C5 S4", "SA", List.of(
        row(1, TRUMP, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H5"), p(4, "H6")),
            row(2, TRUMP, p(0, "DK"), p(1, "DQ"), p(2, "D3"), p(3, "D4"), p(4, "D5")),
        row(3, TRUMP, p(0, "DJ"), p(1, "D10"), p(2, "DA"), p(3, "D6"), p(4, "D7")),
        row(4, TRUMP, p(2, "S2"), p(3, "D2"), p(4, "S5"), p(0, "S6"), p(1, "S9")),
        row(5, TRUMP, p(3, "C8"), p(4, "D9"), p(0, "C10"), p(1, "SA"), p(2, "C6"))));
    assertTrue(new PlayFacts(view).cards().trumps().outside().isEmpty());
    assertDoesNotReturnTrump(view);
  }

  @Test
  void doesNotReturnWhenDeclarerHasShownOutOfTrumps() {
    var original = game62();
    var history = new java.util.ArrayList<>(original.context().history());
    history.set(3, row(4, TRUMP, p(1, "DQ"), p(2, "C9"), p(3, "S6"), p(4, "D3"), p(0, "S3")));
    var view = friendOnLead(17, "H4 H8 D8 C5 H9 S4", "JK", history);
    assertTrue(new PlayFacts(view).cards().isVoid(new Seat(0), mighty.model.Suit.DIAMOND));
    assertDoesNotReturnTrump(view);
  }

  @Test
  void doesNotReturnWhenDeclarerHasRequestedASideSuit() {
    var view = friendOnLead(17, "H4 H8 D8 C5 S4 S3", "JK", List.of(
        row(1, TRUMP, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H5"), p(4, "H6")),
            row(2, TRUMP, p(0, "DK"), p(1, "D4"), p(2, "D5"), p(3, "D6"), p(4, "D2")),
        row(3, TRUMP, p(0, "C3"), p(1, "JK"), p(2, "C6"), p(3, "C8"), p(4, "C10")),
        row(4, TRUMP, p(1, "DQ"), p(2, "D3"), p(3, "D7"), p(4, "S6"), p(0, "D10"))));
    var facts = new PlayFacts(view);
    assertEquals(mighty.model.Suit.CLUB, FriendSupportIntent.sideRequest(view).orElseThrow());
    assertTrue(JokerSuitPlan.enemiesMayHoldTrump(view, facts));
    assertTrue(new TrumpControl(view, facts).shouldPreserveLastTrump());
    assertDoesNotReturnTrump(view);
  }

  @Test
  void cashesASideTopThatFinishesTheContract() {
    var view = friendOnLead(13, "HA H4 H8 D8 C5 S4", "JK", List.of(
        row(1, TRUMP, p(0, "SA"), p(1, "SQ"), p(2, "SJ"), p(3, "S10"), p(4, "S2")),
        row(2, TRUMP, p(0, "DJ"), p(1, "JK"), p(2, "DA"), p(3, "D6"), p(4, "D2")),
        row(3, TRUMP, p(1, "CA"), p(2, "CK"), p(3, "CQ"), p(4, "C10"), p(0, "S7")),
        row(4, TRUMP, p(1, "DQ"), p(2, "C9"), p(3, "S6"), p(4, "D3"), p(0, "D10"))));
    var facts = new PlayFacts(view);
    assertEquals(12, view.context().captured(new Seat(0)) + view.context().captured(new Seat(1)));
    assertTrue(facts.isSuitTop(card("HA")));
    assertTrue(JokerSuitPlan.enemiesMayHoldTrump(view, facts));
    assertEquals(card("HA"), new RulePlayPolicy().choose(view).card());
  }

  private static void assertDoesNotReturnTrump(View view) {
    assertTrue(new PlayFacts(view).legalActions().stream().anyMatch(a -> a.card().equals(card("D8"))));
    var action = new RulePlayPolicy().choose(view);
    assertFalse(action.card() instanceof mighty.model.StandardCard c && TRUMP.matches(c.suit()));
  }
}

