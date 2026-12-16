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
      "CQ C10 C5,C10", "CQ C7 C5,C5", "CK CQ C5,C5", "CA CQ C5,C5", "C10 C7 C5,C10",
      "CQ CJ C5,CJ", "CJ C10 C5,C10", "CK CJ C5,CJ", "CK CQ C10 C5,C10",
      "CQ CJ C10 C5,C10", "CK CQ CJ C5,C5", "CA CQ CJ C5,C5", "CA CJ C10 C5,C10",
      "CQ CJ C7 C5,CJ", "CQ CJ C10 C7 C5,C10", "CK CQ C7 C5,C5", "CK CQ CJ C10 C5,C5"})
  void developsSideWithoutBreakingPromotablePoints(String side, String expected) {
    String trumps = String.join(" ", List.of("HA", "HK", "HQ", "HJ", "H9", "H8")
        .subList(0, 9 - side.split(" ").length));
    var v = view(0, 0, Trump.HEART, 17, trumps + " D3 " + side, "S4 S5 S6", MIGHTY,
        UnrevealedFriend.INSTANCE, List.of(), List.of());
    assertEquals(card(expected), policy.choose(v).card());
    assertEquals(card(expected), policy.chooseForContractTrial(v).card());
  }

  @Test
  void uncertainSupportDoesNotExposeTheTen() {
    for (var friend : List.<mighty.game.friend.FriendSelection>of(
        mighty.game.friend.SpecialFriend.FIRST_TRICK, new CardFriend(card("JK")))) {
      var v = view(0, 0, Trump.HEART, 17, "HA HK HQ HJ H9 H8 D3 CQ C10 C5", "S4 S5 S6",
          friend, UnrevealedFriend.INSTANCE, List.of(), List.of());
      assertEquals(card("C5"), policy.choose(v).card());
    }
  }

  @Test
  void savesGunAndTakesAceFirst() {
    var v = view(0, 0, Trump.HEART, 17, "HA HK HQ HJ H9 D3 CA CQ C5 C3", "S4 S5 S6", MIGHTY,
        UnrevealedFriend.INSTANCE, List.of(), List.of());
    assertEquals(card("CA"), policy.choose(v).card());
  }

  private static final CardFriend MIGHTY = new CardFriend(card("SA"));
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void keepsMightyUnderDeclarersOrdinaryTopWhenAnotherFollowIsLegal() {
    var position = view(1, 0, Trump.SPADE, 16, "D5 D3 D9 C7 S3 DA HJ D2 SA SQ",
        "", new CardFriend(card("DA")), UnrevealedFriend.INSTANCE, List.of(), List.of(p(0, "DK")));
    org.junit.jupiter.api.Assertions.assertNotEquals(card("DA"), policy.choose(position).card());
    org.junit.jupiter.api.Assertions.assertNotEquals(card("DA"),
        policy.chooseForContractTrial(position).card());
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
  }

  @Test
  void mightyFriendTakesThePointLeadWhenThereIsNoOrdinaryWinner() {
    var position = view(1, 0, Trump.DIAMOND, 17, "SA C2 D3 D8 DJ H4 H5 H6 S3 S4",
        "", MIGHTY, UnrevealedFriend.INSTANCE, List.of(), List.of(p(0, "C10")));
    assertEquals(card("SA"), policy.choose(position).card());
  }

  @Test
  void mightyFriendWinsWithAnOrdinaryAceWhenThatIsEnough() {
    var position = view(4, 0, Trump.DIAMOND, 17, "SA CA D3 D8 DJ H4 H5 H6 S3 S4", "",
        MIGHTY, UnrevealedFriend.INSTANCE, List.of(),
        List.of(p(0, "C10"), p(1, "C4"), p(2, "CQ"), p(3, "C5")));
    assertEquals(card("CA"), policy.choose(position).card());
  }
}
