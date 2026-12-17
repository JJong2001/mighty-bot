package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.trick.PublicPlay;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class MightyFriendTrumpCloseoutTest {
  private static final Trump D = Trump.DIAMOND;
  private static final CardFriend MIGHTY = new CardFriend(card("SA"));

  @ParameterizedTest
  @ValueSource(ints = {2, 3})
  void spendsMightyWhenTheDeclarerCanClearWaterAndTakeEveryRemainingTrick(int trumps) {
    var view = defenderLead(trumps, false);
    var facts = new PlayFacts(view);
    var resources = facts.locations().remainingResources(new Seat(0));
    assertEquals(trumps, resources.trumps().minimum());
    assertEquals(1, resources.nonTrumps().maximum());
    assertEquals(card("SA"), MightyFriendTrumpCloseout.choose(view, facts, facts.legalActions())
        .orElseThrow().action().card());
    var policy = new RulePlayPolicy();
    assertEquals(card("SA"), policy.choose(view).card());
    assertEquals(card("SA"), policy.chooseForContractTrial(view).card());
  }

  @Test
  void doesNotTreatUnconfirmedTrumpControlAsAClosedRun() {
    var view = defenderLead(3, true);
    var facts = new PlayFacts(view);
    assertTrue(facts.locations().remainingResources(new Seat(0)).nonTrumps().maximum() > 1);
    assertTrue(MightyFriendTrumpCloseout.choose(view, facts, facts.legalActions()).isEmpty());
  }

  @Test
  void declarerActuallyDiscardsTheLastSideCardUnderTheFriendlyMighty() {
    var view = view(0, 0, D, 16, "DA DQ DJ CJ", "C10 S8 S9", MIGHTY,
        new RevealedFriend(new Seat(2)), history(3), List.of(
            p(1, "S10"), p(2, "SA"), p(3, "SJ"), p(4, "SQ")));
    var policy = new RulePlayPolicy();
    assertEquals(card("CJ"), policy.choose(view).card());
    assertEquals(card("CJ"), policy.chooseForContractTrial(view).card());
  }

  private static View defenderLead(int trumps, boolean uncertain) {
    var h = new ArrayList<>(history(trumps));
    if (uncertain) {
      h.set(2, row(3, D, p(0, "D9"), p(1, "H10"), p(2, "D10"), p(3, "D4"), p(4, "H7")));
    }
    return view(2, 0, D, 16, trumps == 2 ? "SA S2 C6" : "SA S2 C6 C7", "",
        MIGHTY, UnrevealedFriend.INSTANCE, h, List.of(p(1, "S10")));
  }

  private static List<mighty.game.trick.PublicTrick> history(int trumps) {
    var rows = new ArrayList<>(List.of(
        row(1, D, p(0, "H2"), p(1, "HA"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
        row(2, D, p(1, "D5"), p(2, "D6"), p(3, "D7"), p(4, "D8"), p(0, "DK")),
        row(3, D, p(0, "D9"), p(1, "H10"), p(2, "D10"), p(3, "H6"), p(4, "H7")),
        row(4, D, p(2, "C2"), p(3, "C3"), p(4, "C4"), p(0, "C5"), p(1, trumps == 2 ? "CA" : "JK")),
        row(5, D, p(1, "S3"), p(2, "S4"), p(3, "S5"), p(4, "S6"), p(0, "S7")),
        row(6, D, p(0, "H8"), p(1, "HK"), p(2, "H9"), p(3, "HJ"), p(4, "HQ"))));
    if (trumps == 2) {
      rows.add(row(7, D, new PublicPlay(new Seat(1), new JokerLead(Suit.CLUB)),
          p(2, "C8"), p(3, "C9"), p(4, "C10"), p(0, "D2")));
    }
    return rows;
  }
}