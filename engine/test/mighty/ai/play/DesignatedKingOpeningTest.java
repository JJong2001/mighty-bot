package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.trick.PublicPlay;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class DesignatedKingOpeningTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test void usesDesignatedKingOnLowOpeningInSuitedAndNoTrumpContracts() {
    for (var trump : List.of(Trump.CLUB, Trump.NO_TRUMP)) {
      var view = opening(2, trump, List.of(p(0,"H9"), p(1,"HJ")));
      assertEquals(card("HK"), policy.choose(view).card());
      assertEquals(card("HK"), policy.chooseForContractTrial(view).card());
    }
  }

  @Test void doesNotForceDesignatedKingIntoAnExistingRuff() {
    var view = opening(2, Trump.CLUB, List.of(p(0,"H9"), p(1,"C2")));
    assertNotEquals(card("HK"), policy.choose(view).card());
  }

  @Test void doesNotOvertakeAnAlreadySecuredDeclarer() {
    var view = opening(4, Trump.NO_TRUMP,
        List.of(p(0,"H9"), p(1,"H2"), p(2,"H3"), p(3,"H4")));
    assertNotEquals(card("HK"), policy.choose(view).card());
  }

  private static mighty.game.observation.View opening(
      int self, Trump trump, List<PublicPlay> plays) {
    return view(self, 0, trump, 20, "HK H5 H8 C7 C8 D4 D5 D6 S5 S6", "",
        new CardFriend(card("HK")), UnrevealedFriend.INSTANCE, List.of(), plays);
  }
}
