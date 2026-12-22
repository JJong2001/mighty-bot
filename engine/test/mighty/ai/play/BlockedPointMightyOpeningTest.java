package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class BlockedPointMightyOpeningTest {

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.CsvSource({
      "CQ C10 C5,C10", "CQ C7 C5,C5", "CK CQ C5,C5", "CA CQ C5,CA|C5", "C10 C7 C5,C10",
      "CQ CJ C5,CQ|CJ", "CJ C10 C5,CJ|C10", "CK CJ C5,CJ", "CK CQ C10 C5,C10",
      "CQ CJ C10 C5,CQ|CJ|C10", "CK CQ CJ C5,C5", "CA CQ CJ C5,C5", "CA CJ C10 C5,CJ|C10",
      "CQ CJ C7 C5,CQ|CJ", "CQ CJ C10 C7 C5,CQ|CJ|C10", "CK CQ C7 C5,C5|C7", "CK CQ CJ C10 C5,C5"})
  void developsSideWithoutBreakingPromotablePoints(String side, String expected) {
    String trumps = String.join(" ", List.of("HA", "HK", "HQ", "HJ", "H9", "H8")
        .subList(0, 9 - side.split(" ").length));
    var v = view(0, 0, Trump.HEART, 17, trumps + " D3 " + side, "S4 S5 S6", MIGHTY,
        UnrevealedFriend.INSTANCE, List.of(), List.of());
    // 연결된 점수의 순서는 자유다. KQ처럼 A 하나로 승격되는 묶음은 물패로 호출한다.
    var allowed = java.util.List.of(expected.split("[|]"));
    for (var choice : List.of(policy.choose(v), policy.chooseForContractTrial(v)))
      org.junit.jupiter.api.Assertions.assertTrue(allowed.contains(choice.card().toCode()), choice::toString);
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(booleans = {false, true})
  void seeksMightyAfterDrawingTrumpsAccordingToJokerExposure(boolean spent) {
    var t = Trump.HEART;
    var bid = new mighty.game.bidding.Bid(17, t);
    var hands = List.of(
        "HA HK HQ HJ H9 H8 D3 CA CQ C5", "C2 H2 H6 S3 SA D2 D4 D5 D6 D7",
        "C3 H3 H7 S7 C7 C8 C9 C10 CJ CK", "C4 H4 H10 S8 D8 D9 D10 DJ DQ DK",
        "C6 H5 JK S2 S9 S10 SJ SQ SK DA");
    var opening = row(1, t, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C6"));
    var lead = replay(bid, bid, MIGHTY, hands, "S4 S5 S6", List.of(opening));
    var history = new java.util.ArrayList<>(List.of(opening));
    history.add(row(2, t, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"),
        p(4, spent ? "JK" : "H5")));
    if (spent) {
      history.add(row(3, t, p(4, "S2"), p(0, "H8"), p(1, "S3"), p(2, "S7"), p(3, "S8")));
    }
    history.add(row(history.size() + 1, t, p(0, "HK"), p(1, "H6"), p(2, "H7"),
        p(3, "H10"), p(4, spent ? "H5" : "DA")));
    var request = replay(bid, bid, MIGHTY, hands, "S4 S5 S6", history);
    org.junit.jupiter.api.Assertions.assertAll(
        () -> assertEquals(card("HA"), policy.choose(lead).card(), "after CA"),
        () -> assertEquals(card("HA"), policy.chooseForContractTrial(lead).card(), "trial after CA"),
        () -> assertEquals(card("CQ"), policy.choose(request).card(), "request"),
        () -> assertEquals(card("CQ"), policy.chooseForContractTrial(request).card(), "trial request"));
  }

  @Test
  void uncertainSupportDoesNotExposeTheTen() {
    for (var friend : List.<mighty.game.friend.FriendSelection>of(
        mighty.game.friend.SpecialFriend.FIRST_TRICK, new CardFriend(card("JK")))) {
      var v = view(0, 0, Trump.HEART, 17, "HA HK HQ HJ H9 H8 D3 CQ C10 C5", "S4 S5 S6",
          friend, UnrevealedFriend.INSTANCE, List.of(), List.of());
      assertEquals(card("C5"), policy.choose(v).card());
      assertEquals(card("C5"), policy.chooseForContractTrial(v).card());
    }
  }

  @Test
  void savesGunAndTakesAceFirst() {
    var v = view(0, 0, Trump.HEART, 17, "HA HK HQ HJ H9 D3 CA CQ C5 C3", "S4 S5 S6", MIGHTY,
        UnrevealedFriend.INSTANCE, List.of(), List.of());
    assertEquals(card("CA"), policy.choose(v).card());
    assertEquals(card("CA"), policy.chooseForContractTrial(v).card());
  }

  private static final CardFriend MIGHTY = new CardFriend(card("SA"));
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void keepsMightyUnderDeclarersOrdinaryTopWhenAnotherFollowIsLegal() {
    var position = view(1, 0, Trump.SPADE, 16, "D5 D3 D9 C7 S3 DA HJ D2 SA SQ",
        "", new CardFriend(card("DA")), UnrevealedFriend.INSTANCE, List.of(), List.of(p(0, "DK")));
    for (var choice : List.of(policy.choose(position), policy.chooseForContractTrial(position)))
      org.junit.jupiter.api.Assertions.assertTrue(
          List.of("D2", "D3", "D5", "D9").contains(choice.card().toCode()), choice::toString);
  }

  @Test
  void leadsBlockedTenFromTheShortSideAndKeepsTheTrumpRun() {
    var position = view(0, 0, Trump.DIAMOND, 17, "D2 D4 D5 D6 D7 D9 D10 DA C6 C10",
        "S2 H2 H3", MIGHTY, UnrevealedFriend.INSTANCE, List.of(), List.of());
    assertEquals(card("C10"), policy.choose(position).card());
    assertEquals(card("C10"), policy.chooseForContractTrial(position).card());
  }

  @Test
  void keepsTheKingWhenOneOutsideAboveItCanBeCleared() {
    var position = view(0, 0, Trump.DIAMOND, 17, "D2 D4 D5 D6 D7 D9 D10 DA C6 CK",
        "S2 H2 H3", MIGHTY, UnrevealedFriend.INSTANCE, List.of(), List.of());
    assertEquals(card("C6"), policy.choose(position).card());
    assertEquals(card("C6"), policy.chooseForContractTrial(position).card());
  }

  @Test
  void mightyFriendTakesThePointLeadWhenThereIsNoOrdinaryWinner() {
    var position = view(1, 0, Trump.DIAMOND, 17, "SA C2 D3 D8 DJ H4 H5 H6 S3 S4",
        "", MIGHTY, UnrevealedFriend.INSTANCE, List.of(), List.of(p(0, "C10")));
    assertEquals(card("SA"), policy.choose(position).card());
    assertEquals(card("SA"), policy.chooseForContractTrial(position).card());
  }

  @Test
  void mightyFriendWinsWithAnOrdinaryAceWhenThatIsEnough() {
    var position = view(4, 0, Trump.DIAMOND, 17, "SA CA D3 D8 DJ H4 H5 H6 S3 S4", "",
        MIGHTY, UnrevealedFriend.INSTANCE, List.of(),
        List.of(p(0, "C10"), p(1, "C4"), p(2, "CQ"), p(3, "C5")));
    assertEquals(card("CA"), policy.choose(position).card());
    assertEquals(card("CA"), policy.chooseForContractTrial(position).card());
  }
}
