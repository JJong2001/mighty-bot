package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.Seat;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ObservedRouteTest {
  @Test
  void declarerDistributionSharesSlotsAndRespectsTheShownVoid() {
    var facts = new PlayFacts(view(0, 0, Trump.SPADE, 16,
        "S4 S7 S9 SQ DA H6 H7 HJ JK", "C4 C6 DK",
        SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
        List.of(row(1, Trump.SPADE, p(0, "H5"), p(1, "SJ"), p(2, "H2"), p(3, "H3"), p(4, "H4"))),
        List.of(p(1, "C10"), p(2, "CJ"), p(3, "CQ"), p(4, "CA"))));
    var friend = new Seat(1);
    assertEquals(0, facts.locations().jointOwnership(Map.of(card("HA"), friend)).orElseThrow());
    var owners = facts.locations().sampleOpponents(new Random(37)).orElseThrow();
    assertEquals(32, owners.size());
    assertEquals(8, Collections.frequency(owners.values(), friend));
    assertNotEquals(friend, owners.get(card("HA")));
  }

  @Test
  void noMightyOnEstablishedDeclarerRun() {
    var trump = Trump.DIAMOND;
    var history = List.of(
        row(1, trump, p(0, "DA"), p(1, "DQ"), p(2, "D3"), p(3, "D6"), p(4, "D8")),
        row(2, trump, p(0, "DK"), p(1, "DJ"), p(2, "D9"), p(3, "C2"), p(4, "H3")),
        row(3, trump, p(0, "D10"), p(1, "C7"), p(2, "S6"), p(3, "C5"), p(4, "H6")));
    var v = view(4, 0, trump, 18, "SA S4 C8 C9 H7 H8 HK", "",
        new CardFriend(card("SA")), UnrevealedFriend.INSTANCE, history,
        List.of(p(0, "D2"), p(1, "C6"), p(2, "S5"), p(3, "S7")));
    var policy = new RulePlayPolicy();
    assertNotEquals(card("SA"), policy.choose(v).card());
    assertNotEquals(card("SA"), policy.chooseForContractTrial(v).card());
  }
}
