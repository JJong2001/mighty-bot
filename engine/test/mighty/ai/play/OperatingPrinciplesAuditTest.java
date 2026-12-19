package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.NoFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OperatingPrinciplesAuditTest {
  private static final RulePlayPolicy POLICY = new RulePlayPolicy();

  @Test void queenSurvivesTheFriendsFirstAceReturnWithoutOwningJoker() {
    var v = queenReturn("C2");
    assertEquals(card("H4"), traced("Q4 from start", v).action().card());
  }

  @Test void queenSurvivesWhenAThirdTrumpWasAlreadyPlayed() {
    assertEquals(card("H4"), traced("Q4 after H2", queenReturn("H2")).action().card());
  }

  @Test void conversionReturnsTheCallSuitOnlyAfterTheAnnouncedTopsWereCashed() {
    assertEquals(card("H10"), traced("16 hearts, suit still live", conversion("H8")).action().card());
    assertEquals(card("D10"), traced("16 hearts, ace and king cashed", conversion("HK")).action().card());
  }

  @Test void knownVoidAttackPursuesMorePointsOnlyAfterTheContractIsAlreadySet() {
    assertEquals(card("H9"), traced("not set", voidAttack(16)).action().card());
    assertEquals(card("D10"), traced("already set", voidAttack(20)).action().card());
  }

  @Test void aGoodNextSeatDoesNotGiveUpTheTrickPoint() {
    var usual = OppositionNextPositionTest.side(2, 0);
    var changed = view(4, 2, Trump.HEART, 15, "D7 DK H3 S2 S3 C6 C7 C8 D6", "",
        usual.friendSelection(), usual.context().friendStatus(), usual.context().history(), usual.trick());
    var result = traced("different points", changed);
    assertEquals(card("DK"), result.action().card());
  }

  @Test void trumpMustBeFollowedEvenIfDeclarerOvertookWithMighty() {
    var history = List.of(row(1, Trump.HEART, p(2, "C2"), p(3, "C5"), p(4, "C6"),
        p(0, "C7"), p(1, "CA")));
    var v = view(3, 2, Trump.HEART, 16, "H3 HQ DJ C8 C9 DA DQ S2 S3", "",
        new CardFriend(card("CA")), new RevealedFriend(new Seat(1)), history,
        List.of(p(1, "HA"), p(2, "SA")));
    assertFalse(new PlayFacts(v).legalActions().stream().anyMatch(a -> a.card().equals(card("DJ"))));
    assertTrue(Trump.HEART.matches(((mighty.model.StandardCard) traced("forced trump", v).action().card()).suit()));
  }

  @Test void openingAceIndicatesMightyFriendWithoutRevealingTheSeat() {
    var friend = new CardFriend(card("SA"));
    var pending = mighty.game.friend.UnrevealedFriend.INSTANCE;
    var opening = view(4, 0, Trump.HEART, 17, "CA SA H3 H5 D5 D6 D7 D8 C3 S6", "",
        friend, pending, List.of(), List.of(p(0, "C2"), p(1, "C5"), p(2, "C6"), p(3, "C7")));
    assertEquals(card("CA"), traced("mighty friend response", opening).action().card());

    var history = List.of(row(1, Trump.HEART, p(0, "C2"), p(1, "CA"),
        p(2, "C5"), p(3, "C6"), p(4, "C7")));
    var declarer = view(0, 0, Trump.HEART, 17, "H2 H4 HQ D2 D3 D4 D9 S2 S3", "S4 C8 C9",
        friend, pending, history, List.of(p(1, "DA"), p(2, "D5"), p(3, "D6"), p(4, "D7")));
    assertSame(pending, declarer.context().friendStatus());
    var knowledge = new PlayFacts(declarer).teams();
    assertTrue(knowledge.isLikelyAlly(new Seat(1)));
    assertFalse(knowledge.isAlly(new Seat(1)));
    assertTrue(traced("declarer reads side ace", declarer).action().card().toCode().startsWith("D"));
  }

  @Test void keepsAnUnplayedCallWhenTheDeclarersPublicVoidIsAvailable() {
    var v = voidAttack(16);
    var withGun = view(1, 0, Trump.NO_TRUMP, 16, "D10 H9 C3 CJ CQ S2 S7", "",
        v.friendSelection(), v.context().friendStatus(), v.context().history(), List.of());
    var action = traced("keep gun and pressure void", withGun).action();
    assertEquals(card("H9"), action.card());
  }

  @Test void aSafeMainCanPrepareAnExtraFriendWinnerButABlockedMainKeepsItsSideEntry() {
    var prior = new Bid(16, Trump.DIAMOND);
    var friend = new CardFriend(card("JK"));
    var pending = mighty.game.friend.UnrevealedFriend.INSTANCE;
    var safe = withPriorContract(view(0, 0, Trump.NO_TRUMP, 17,
        "DA DK DQ DJ CA CK CQ H8 S3 SA", "D2 D3 H2", friend, pending, List.of(), List.of()), prior);
    var needsEntry = withPriorContract(view(0, 0, Trump.NO_TRUMP, 17,
        "DA DK DQ D9 CA CK CQ H8 S3 SA", "D2 D3 H2", friend, pending, List.of(), List.of()), prior);
    var strategy = new mighty.ai.play.declarer.DeclarerStrategy();
    var safeFacts = new PlayFacts(safe);
    var insuranceFacts = new PlayFacts(needsEntry);
    assertEquals(card("CA"), strategy.spreadTopLead(safe, safeFacts, safeFacts.legalActions())
        .orElseThrow().action().card());
    assertTrue(strategy.spreadTopLead(needsEntry, insuranceFacts, insuranceFacts.legalActions()).isEmpty());
    traced("safe main with side water", safe);
    assertEquals(card("DA"), traced("blocked main keeps side entry", needsEntry).action().card());
  }

  private static View queenReturn(String opening) {
    boolean trumpOpening = opening.equals("H2");
    var prefix = List.of(
        row(1, Trump.HEART, p(0, "DA"), p(1, "D9"), p(2, "D10"), p(3, "DJ"), p(4, "DQ")),
        row(2, Trump.HEART, p(0, opening), p(1, "SA"),
        p(2, trumpOpening ? "H8" : "C5"), p(3, trumpOpening ? "H9" : "C6"),
        p(4, trumpOpening ? "H10" : "C7")));
    return view(0, 0, Trump.HEART, 16, "HQ H4 C8 D2 D3 D4 S2 S3", "D6 D7 D8",
        new CardFriend(card("SA")), new RevealedFriend(new Seat(1)), prefix,
        List.of(p(1, "HA"), p(2, "H5"), p(3, "H6"), p(4, "H7")));
  }

  private static View conversion(String second) {
    var history = List.of(
        row(1, Trump.NO_TRUMP, p(0, "HA"), p(1, "H3"), p(2, "H4"), p(3, "H5"), p(4, "H6")),
        row(2, Trump.NO_TRUMP, p(0, second), p(1, "H7"), p(2, "H2"), p(3, "C4"), p(4, "C5")),
        row(3, Trump.NO_TRUMP, p(0, "D2"), p(1, "JK"), p(2, "D4"), p(3, "D5"), p(4, "D6")));
    return withPriorContract(view(1, 0, Trump.NO_TRUMP, 17, "H10 D10 D9 H9 S2 S3 S4", "",
        new CardFriend(card("JK")), new RevealedFriend(new Seat(1)), history, List.of()),
        new Bid(16, Trump.HEART));
  }

  private static View voidAttack(int points) {
    return view(1, 0, Trump.NO_TRUMP, points, "D10 H9 C10 CJ CQ S2 S7", "",
        SpecialFriend.NONE, NoFriend.INSTANCE, List.of(
            row(1, Trump.NO_TRUMP, p(0, "C4"), p(1, "CA"), p(2, "C5"), p(3, "C6"), p(4, "C7")),
            row(2, Trump.NO_TRUMP, p(1, "DA"), p(2, "D2"), p(3, "D4"), p(4, "D5"), p(0, "S8")),
            row(3, Trump.NO_TRUMP, p(1, "HA"), p(2, "HJ"), p(3, "H5"), p(4, "H6"), p(0, "C8"))),
        List.of());
  }

  private static PlayDecision traced(String label, View view) {
    var trace = new ArrayList<TurnTrace>();
    var decision = POLICY.recommend(view, trace::add);
    System.out.println(label + " " + decision.action() + " " + trace.get(0).branch()
        + " " + trace.get(0).revisions());
    return decision;
  }
}
