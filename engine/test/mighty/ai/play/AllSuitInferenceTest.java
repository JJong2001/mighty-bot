package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class AllSuitInferenceTest {
  @Test
  void sharedCapacityDerivesOtherSuitVoidsWithoutAnObservedDiscard() {
    var v = capacityView();
    var f = new PlayFacts(v);
    assertEquals(
        new CardLocationInference.CountRange(9, 9),
        f.locations().countRange(new Seat(0), Suit.SPADE));
    for (Suit suit : List.of(Suit.HEART, Suit.CLUB, Suit.DIAMOND)) {
      assertEquals(
          CardLocationInference.VoidEvidence.COUNTED,
          f.locations().voidEvidence(new Seat(0), suit));
      assertFalse(f.cards().isVoid(new Seat(0), suit));
    }
    assertFalse(f.locations().possibleHolders(card("CK")).contains(new Seat(0)));
    assertEquals(
        CardLocationInference.VoidEvidence.OBSERVED,
        f.locations().voidEvidence(new Seat(1), Suit.SPADE));
  }















  @Test
  void lowLeadAndReturnSignalsNeverBecomeRuleHolderExclusions() {
    var v =
        view(
            1,
            0,
            Trump.NO_TRUMP,
            15,
            "H2 H3 D2 D3 C2 C4 S2 S4 S5 S6",
            "",
            new CardFriend(Joker.INSTANCE),
            UnrevealedFriend.INSTANCE,
            List.of(),
            List.of(p(0, "HK")));
    var f = new PlayFacts(v);
    assertTrue(f.locations().suggestedHolders(card("HA")).contains(new Seat(0)));
    assertTrue(f.locations().possibleHolders(card("HA")).contains(new Seat(4)));
  }



  @Test
  void countedVoidDoesNotEraseMightyExceptions() {
    var v = capacityView();
    var f = new PlayFacts(v);
    assertEquals(Set.of(new Seat(4)), f.locations().possibleHolders(card("DA")));
    assertEquals(0, f.locations().countRange(new Seat(4), Suit.DIAMOND).maximum());
  }











  private static View capacityView() {
    return view(
        4,
        0,
        Trump.SPADE,
        16,
        "DA H2 H3 H4 H5 H6 H7 H8 H9 H10",
        "",
        SpecialFriend.NONE,
        NoFriend.INSTANCE,
        List.of(),
        List.of(p(0, "S2"), p(1, "D2"), p(2, "D3"), p(3, "D4")));
  }


}
