package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.NonDeclarerInfo;
import mighty.game.observation.View;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FullNoTrumpDiamondAceClubReturnTest {
  private static final Bid AWARD = new Bid(16, Trump.NO_TRUMP);
  private static final Bid FULL = new Bid(20, Trump.NO_TRUMP);

  @Test
  void diamondAceTakesDiamondEightThenReturnsHighestAnnouncedClub() {
    var view = position(Trump.CLUB, "C7 CJ D3 D6 H3 HJ S2 S4 S6");
    assertInstanceOf(NonDeclarerInfo.class, view.privateInfo());
    assertEquals(List.of(Suit.CLUB), PublicContractHistory.fullNoTrumpReturns(view.context().contractHistory()));
    var policy = new RulePlayPolicy();
    assertEquals(card("CJ"), policy.choose(view).card());
    assertEquals(card("CJ"), policy.chooseForContractTrial(view).card());
  }

  @Test
  void thePublicSignalChangesTheReturnAndAClubVoidDoesNotInventAClub() {
    var policy = new RulePlayPolicy();
    var alternate = position(Trump.HEART, "C7 CJ D3 D6 H3 HJ S2 S4 S6");
    assertEquals(card("HJ"), policy.choose(alternate).card());
    var noClubs = position(Trump.CLUB, "D2 D3 D6 H3 HJ S2 S4 S6 S8");
    var fallback = policy.choose(noClubs);
    assertTrue(new PlayFacts(noClubs).legalActions().contains(fallback));
    assertNotEquals(Suit.CLUB, ((StandardCard) fallback.card()).suit());
  }

  private static View position(Trump signal, String retained) {
    var history = List.of(row(1, Trump.NO_TRUMP,
        p(0, "D8"), p(1, "DA"), p(2, "D4"), p(3, "D5"), p(4, "D7")));
    var base = view(1, 0, Trump.NO_TRUMP, 20, retained, "",
        new CardFriend(card("DA")), new RevealedFriend(new Seat(1)), history, List.of());
    var context = base.context();
    return new View(base.self(), base.privateInfo(), base.role(), FULL, base.friendSelection(),
        new mighty.game.observation.Context(context.playOrder(), context.declarer(),
            context.friendStatus(), context.history(), List.of(AWARD, new Bid(20, signal), FULL),
            context.auction()), base.trick());
  }
}
