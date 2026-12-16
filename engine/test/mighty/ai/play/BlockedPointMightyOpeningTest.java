package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class BlockedPointMightyOpeningTest {
  private static final CardFriend MIGHTY = new CardFriend(card("SA"));
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void keepsMightyUnderDeclarersOrdinaryTopWhenAnotherFollowIsLegal() {
    var position = view(1, 0, Trump.SPADE, 16, "D5 D3 D9 C7 S3 DA HJ D2 SA SQ",
        "", new CardFriend(card("DA")), UnrevealedFriend.INSTANCE, List.of(), List.of(p(0, "DK")));
    org.junit.jupiter.api.Assertions.assertNotEquals(card("DA"), policy.choose(position).card());
    org.junit.jupiter.api.Assertions.assertNotEquals(card("DA"), policy.chooseForContractTrial(position).card());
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
