package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class RealizedPromotionDiscardTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void cashesBlockedQueenOnTheFriendTrickAndKeepsZeroForTheLoss() {
    var view = withFriend();
    var facts = new PlayFacts(view);
    assertTrue(facts.isAllyTrickSecured());
    assertFalse(facts.isSuitTop(card("SQ")));
    var low = new PlayDecision(p(0, "S9").action(), "low discard");
    var actual = facts.resources().preservePointCover(low, facts.legalActions());
    assertEquals(card("SQ"), actual.action().card(), actual.reason());
  }

  @Test
  void keepsAQueenThatIsAlreadyTopAfterKingHasFallen() {
    var v = withFriend(true);
    var f = new PlayFacts(v);
    assertTrue(f.isSuitTop(card("SQ")));
    var low = new PlayDecision(p(0, "S9").action(), "low discard");
    assertEquals(card("S9"), f.resources().preservePointCover(low, f.legalActions()).action().card());
  }

  @Test
  void keepsQueenWhenTheOnlyOutstandingKingCanBeClearedWithJoker() {
    var v = withPriorContract(
        view(0, 0, NT, 16, "SQ S9 JK DA DK DQ DJ", "C8 H9 D9",
            SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
            List.of(row(1, NT, p(0, "S2"), p(1, "SA"), p(2, "S3"), p(3, "S4"), p(4, "S5")),
                    row(2, NT, p(1, "S6"), p(2, "S7"), p(3, "S8"), p(4, "SJ"), p(0, "S10")),
                    row(3, NT, p(4, "H4"), p(0, "H2"), p(1, "HA"), p(2, "H3"), p(3, "H5"))),
            List.of(p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4"))),
        new mighty.game.bidding.Bid(15, Trump.SPADE));
    var f = new PlayFacts(v);
    assertEquals(List.of(card("SK")), f.cards().outsideCards(mighty.model.Suit.SPADE));
    var low = new PlayDecision(p(0, "S9").action(), "low discard");
    assertEquals(card("S9"), f.resources().preservePointCover(low, f.legalActions()).action().card());
  }

  @Test
  void liveAndTrialBothFeedTheQueenWhenOnlyTheBlockedPairRemains() {
    String own = "SQ S9";
    String buried = "C8 H9 D9";
    var current = List.of(p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4"));
    var prior = List.of(
            row(1, Trump.NO_TRUMP, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5")),
            row(2, Trump.NO_TRUMP, p(0, "SJ"), p(1, "S6"), p(2, "S7"), p(3, "S8"), p(4, "S10")),
            row(3, Trump.NO_TRUMP, p(0, "DA"), p(1, "D2"), p(2, "D3"), p(3, "D4"), p(4, "D5")),
            row(4, Trump.NO_TRUMP, p(0, "DK"), p(1, "D6"), p(2, "D7"), p(3, "D8"), p(4, "D10")),
            row(5, Trump.NO_TRUMP, p(0, "CK"), p(1, "C5"), p(2, "C6"), p(3, "C7"), p(4, "C9")),
            row(6, Trump.NO_TRUMP, p(0, "DQ"), p(1, "DJ"), p(2, "CQ"), p(3, "C10"), p(4, "CJ")),
            row(7, Trump.NO_TRUMP, p(0, "HK"), p(1, "H6"), p(2, "H7"), p(3, "H8"), p(4, "H10")),
            row(8, NT, p(0, "H2"), p(1, "HA"), p(2, "H3"), p(3, "H4"), p(4, "H5")));
    var v = view(0, 0, NT, 16, own, buried,
        new mighty.game.friend.CardFriend(card("HA")), new RevealedFriend(new Seat(1)), prior, current);
    assertEquals(card("SQ"), policy.chooseForContractTrial(v).card());
    assertEquals(card("SQ"), policy.choose(v).card());
  }

  private static View withFriend() { return withFriend(false); }

  private static View withFriend(boolean kingSeen) {
    return view(0, 0, NT, 16, "SQ S9 DA DK DQ DJ HA HK JK", "C8 H9 D9",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
        List.of(row(1, NT, p(0, "S2"), p(1, "SA"), p(2, "S3"),
            p(3, kingSeen ? "SK" : "S4"), p(4, "S5"))),
        List.of(p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4")));
  }
}