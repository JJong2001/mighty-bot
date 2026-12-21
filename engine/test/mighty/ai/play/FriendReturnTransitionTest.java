package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.bidding.*;
import mighty.ai.planning.*;
import mighty.ai.preparation.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.trick.PublicTrick;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class FriendReturnTransitionTest {

  private static final Trump NT = Trump.NO_TRUMP;
  private static final CardFriend ACE = new CardFriend(card("DA"));

  @Test
  void keepsTheOnlyAnnouncedReturnWhileTheDeclarerCashesSideAces() {
    var first = row(1, NT, p(0, "HA"), p(1, "H9"), p(2, "HJ"), p(3, "HQ"), p(4, "H2"));
    var v = withPriorContract(
        view(4, 0, NT, 17, "SA S2 S4 H3 H4 H6 H7 H8 C10", "",
            new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, List.of(first),
            List.of(p(0, "DA"), p(1, "D2"), p(2, "D6"), p(3, "D9"))),
        new Bid(16, Trump.CLUB));
    var policy = new RulePlayPolicy();
    for (var action : List.of(policy.choose(v), policy.chooseForContractTrial(v))) {
      assertEquals(Suit.HEART, ((StandardCard) action.card()).suit(), action.toString());
      assertEquals(0, action.card().points());
    }
  }

  @Test
  void keepTheSideTopWhenAnotherLowFollowIsStillAvailable() {
    var history = List.of(
        row(1, NT, p(0, "C3"), p(1, "CA"), p(2, "C4"), p(3, "C5"), p(4, "C7")),
        row(2, NT, p(1, "S2"), p(2, "S5"), p(3, "SQ"), p(4, "S7"), p(0, "JK")),
        row(3, NT, p(0, "SJ"), p(1, "S9"), p(2, "S6"), p(3, "H2"), p(4, "H9")),
        row(4, NT, p(0, "HA"), p(1, "H6"), p(2, "H10"), p(3, "H3"), p(4, "D7")));
    var v = view(1, 0, NT, 15, "H5 S3 HQ S4 H4 S10", "", SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(1)), history, List.of(p(0, "HK")));
    assertTrue(List.of(card("H4"), card("H5")).contains(new RulePlayPolicy().chooseForContractTrial(v).card()));
  }

  @Test
  void earlierOffSuitDiscardWeakensEvidenceOfAnExtendedRun() {
    var history = List.of(
        row(1, NT, p(0, "C4"), p(1, "C6"), p(2, "CQ"), p(3, "CA"), p(4, "C5")),
        row(2, NT, p(3, "HA"), p(4, "H2"), p(0, "H3"), p(1, "C3"), p(2, "SA")),
        row(3, NT, p(2, "D3"), p(3, "DQ"), p(4, "D4"), p(0, "H5"), p(1, "DK")),
        row(4, NT, p(1, "D5"), p(2, "DA"), p(3, "D10"), p(4, "D7"), p(0, "JK")),
        row(5, NT, p(0, "HK"), p(1, "D6"), p(2, "H6"), p(3, "H8"), p(4, "D9")));
    var v = view(3, 0, NT, 15, "HJ C8 S3 H4 DJ", "", SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(3)), history, List.of(p(0, "HQ"), p(1, "S2"), p(2, "H7")));
    assertEquals(card("H4"), new RulePlayPolicy().chooseForContractTrial(v).card());
  }

  @Test
  void forcedClubFollowDoesNotOverrideSpadeReturn() {
    var first = row(1, NT, p(0, "S6"), p(1, "S10"), p(2, "S3"), p(3, "SK"), p(4, "SQ"));
    var friend = new CardFriend(Joker.INSTANCE);
    var v = view(3, 0, NT, 16, "S9 D8 DK C6 C7 CQ H6 HK JK", "",
        friend, UnrevealedFriend.INSTANCE, List.of(first), List.of());
    var policy = new RulePlayPolicy();
    assertEquals(card("S9"), policy.choose(withPriorContract(v, new Bid(15, NT))).card());
    var second = row(2, NT, new mighty.game.trick.PublicPlay(new Seat(3),
        new mighty.game.action.JokerLead(Suit.CLUB)), p(4, "C3"), p(0, "C5"), p(1, "C4"), p(2, "C8"));
    var shown = new RevealedFriend(new Seat(3));
    var returnView = view(3, 0, NT, 16, "S9 D8 DK C6 C7 CQ H6 HK", "",
        friend, shown, List.of(first, second), List.of());
    assertEquals(card("S9"), policy.choose(returnView).card());
  }

  @Test
  void unblocksConfirmedClubRunAfterDeclarerTakesOver() {
    var first = row(1, NT, p(0, "S6"), p(1, "S10"), p(2, "S3"), p(3, "SK"), p(4, "SQ"));
    var friend = new CardFriend(Joker.INSTANCE);
    var second = row(2, NT, new mighty.game.trick.PublicPlay(new Seat(3),
        new mighty.game.action.JokerLead(Suit.CLUB)), p(4, "C3"), p(0, "C5"), p(1, "C4"), p(2, "C8"));
    var shown = new RevealedFriend(new Seat(3));
    var policy = new RulePlayPolicy();
    var third = row(3, NT, p(3, "C6"), p(4, "H2"), p(0, "CA"), p(1, "C2"), p(2, "D2"));
    var follow = view(3, 0, NT, 16, "S9 D8 DK C7 CQ H6 HK", "", friend, shown,
        List.of(first, second, third), List.of(p(0, "CK"), p(1, "D3"), p(2, "D4")));
    assertEquals(card("CQ"), policy.chooseForContractTrial(follow).card());
    assertEquals(card("CQ"), policy.choose(follow).card());
  }

  @Test
  void preserveMightyHandoffAndTheOnlyReturnAfterConversion() {
    var first = row(1, NT, p(0, "HA"), p(1, "H2"), p(2, "H9"), p(3, "H4"), p(4, "H5"));
    for (int points : List.of(16, 17)) {
      var v = view(2, 0, NT, points, "S4 SA D4 D6 D10 DK DA C6 C8", "",
          new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, List.of(first),
          List.of(p(0, "S2"), p(1, "S3")));
      if (points == 17) v = withPriorContract(v, new Bid(16, Trump.CLUB));
      var policy = new RulePlayPolicy();
      assertEquals(card("SA"), policy.chooseForContractTrial(v).card());
      assertEquals(card("SA"), policy.choose(v).card());
    }
  }

  @Test
  void soloCoversLastEffectiveJokerTurnOrRecoversAfterTheLoss() {
    var history = new ArrayList<>(List.of(
        row(1, NT, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
        row(2, NT, p(0, "HK"), p(1, "H6"), p(2, "H7"), p(3, "H8"), p(4, "H9")),
        row(3, NT, p(0, "DA"), p(1, "D2"), p(2, "D3"), p(3, "D4"), p(4, "D5")),
        row(4, NT, p(0, "DK"), p(1, "D6"), p(2, "D7"), p(3, "D8"), p(4, "D9")),
        row(5, NT, p(0, "DQ"), p(1, "D10"), p(2, "DJ"), p(3, "C2"), p(4, "C3")),
        row(6, NT, p(0, "SK"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5")),
        row(7, NT, p(0, "SQ"), p(1, "S6"), p(2, "S7"), p(3, "S8"), p(4, "S9"))));
    for (boolean lost : List.of(false, true)) {
      history.add(row(8, NT, p(0, "SJ"), p(1, "C5"), p(2, "C7"), p(3, "C8"),
          p(4, lost ? "JK" : "C10")));
      var v = view(0, 0, NT, 17, "SA S10", "C4 C6 C9", SpecialFriend.NONE, NoFriend.INSTANCE,
          history, lost ? List.of(p(4, "HQ")) : List.of());
      var policy = new RulePlayPolicy();
      assertEquals(card("SA"), policy.chooseForContractTrial(v).card());
      assertEquals(card("SA"), policy.choose(v).card());
      history.remove(history.size() - 1);
    }
  }

  @Test
  void soloKeepsMightyWhileAnOrdinaryRunCanAbsorbJoker() {
    var first = row(1, NT, p(0, "HA"), p(1, "H3"), p(2, "H5"), p(3, "H7"), p(4, "H9"));
    var v = view(0, 0, NT, 17, "SA SK SQ SJ S10 DA DK DQ HK", "C4 C6 C9",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(first), List.of());
    var policy = new RulePlayPolicy();
    assertEquals(card("HK"), policy.choose(v).card());
    assertEquals(card("HK"), policy.chooseForContractTrial(v).card());
  }

  private static List<PublicTrick> returnedPrimary(String discarded) {
    return List.of(
        row(1, NT, p(0, "C6"), p(1, "CA"), p(2, "C2"), p(3, "C4"), p(4, "C5")),
        row(2, NT, p(1, "D4"), p(2, "D5"), p(3, "D7"), p(4, "D8"), p(0, "DK")),
        row(3, NT, p(0, "D6"), p(1, "DA"), p(2, "D9"), p(3, "D10"), p(4, "H2")),
        row(4, NT, p(1, "DJ"), p(2, "H3"), p(3, "H4"), p(4, "H5"), p(0, discarded)));
  }

  @Test
  void friendStopsReturningSettledPrimaryAndUsesOpeningProbe() {
    var v =
        view(
            1,
            0,
            NT,
            15,
            "D2 C8 S8 H6 H8 H9",
            "",
            ACE,
            new RevealedFriend(new Seat(1)),
            returnedPrimary("D3"),
            List.of());
    assertEquals(card("C8"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void threeWinsDoNotProveThatALongQueenHoldingWasCleared() {
    var history =
        List.of(
            row(1, NT, p(0, "C6"), p(1, "CA"), p(2, "C2"), p(3, "C4"), p(4, "C5")),
            row(2, NT, p(1, "D4"), p(2, "D5"), p(3, "C7"), p(4, "H2"), p(0, "DK")),
            row(3, NT, p(0, "D6"), p(1, "DA"), p(2, "D7"), p(3, "H3"), p(4, "H4")),
            row(4, NT, p(1, "DJ"), p(2, "D8"), p(3, "H5"), p(4, "H6"), p(0, "D3")));
    var v =
        view(
            1,
            0,
            NT,
            15,
            "D2 C8 S8 H7 H8 H9",
            "",
            ACE,
            new RevealedFriend(new Seat(1)),
            history,
            List.of());
    assertEquals(card("D2"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void spadeReturnNeedsBothDiscardEvidenceAndLastPosition() {
    var favourable =
        view(
            1,
            0,
            NT,
            15,
            "D2 C8 S8 H6 H8 H9",
            "",
            ACE,
            new RevealedFriend(new Seat(1)),
            returnedPrimary("S4"),
            List.of());
    assertEquals(card("S8"), new RulePlayPolicy().choose(favourable).card());
    var history =
        List.of(
            row(1, NT, p(0, "C6"), p(1, "C2"), p(2, "CA"), p(3, "C4"), p(4, "C5")),
            row(2, NT, p(2, "D4"), p(3, "D5"), p(4, "D7"), p(0, "DK"), p(1, "D8")),
            row(3, NT, p(0, "D6"), p(1, "D9"), p(2, "DA"), p(3, "D10"), p(4, "H2")),
            row(4, NT, p(2, "DJ"), p(3, "H3"), p(4, "H4"), p(0, "S4"), p(1, "H5")));
    var unfavourable =
        view(
            2,
            0,
            NT,
            15,
            "D2 C8 S8 H6 H8 H9",
            "",
            ACE,
            new RevealedFriend(new Seat(2)),
            history,
            List.of());
    assertNotEquals(card("S8"), new RulePlayPolicy().choose(unfavourable).card());
  }
}
