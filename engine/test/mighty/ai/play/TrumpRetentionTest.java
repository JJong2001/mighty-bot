package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.friend.*;
import mighty.model.Trump;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TrumpRetentionTest {

  @ParameterizedTest
  @CsvSource({"DK D9 D3 S2 S5 S7 C3 C5 C6,false", "DK D9 D3 SK SQ SJ CA CK CQ,true"})
  void lastSeatOverruffDependsOnRemainingDiscards(String hand, boolean take) {
    var v = view(0, 0, Trump.DIAMOND, 17, hand, "C2 C4 S3", SpecialFriend.NONE, NoFriend.INSTANCE,
        List.of(row(1, Trump.DIAMOND, p(0, "H2"), p(1, "HA"), p(2, "H3"), p(3, "H4"), p(4, "H5"))),
        List.of(p(1, "H6"), p(2, "DJ"), p(3, "H7"), p(4, "H8")));
    var choice = new RulePlayPolicy().chooseForContractTrial(v);
    assertEquals(take, choice.card().equals(card("DK")));
    if (!take) {
      assertFalse(new PlayFacts(v).cards().trumps().own().contains(choice.card()));
    }
  }


  @ParameterizedTest
  @CsvSource({"D2 D3 S10 S4 S5 S6 S7 S8 S9,false", "D2 S2 S3 S4 S5 S6 S7 S8 S9,false",
      "D2 S2 S10 S4 S5 S6 S7 S8 S9,true"})
  void oppositionNeedsBothAVoidAndPointsToLoad(String hand, boolean allowed) {
    var v = view(1, 0, Trump.DIAMOND, 17, hand, "", SpecialFriend.NONE, NoFriend.INSTANCE,
        List.of(row(1, Trump.DIAMOND, p(0, "H2"), p(1, "H3"), p(2, "H4"), p(3, "H5"), p(4, "HA"))),
        List.of(p(4, "H6"), p(0, "DJ")));
    var facts = new PlayFacts(v);
    assertEquals(allowed, TrumpRetention.withoutUndertrumps(v, facts, facts.legalActions()).stream()
        .anyMatch(a -> a.card().equals(card("D2"))));
  }

  @ParameterizedTest
  @CsvSource({"D10 D3 S2,S2", "D10 D3 SK,SK", "DQ D3,DQ", "D10 D3,forced"})
  void declarerPreservesLosingTrumpsUnlessForced(String hand, String expected) {
    var current = List.of(p(2, "H6"), p(3, "DJ"), p(4, "H7"));
    var history = countedHistory(Trump.DIAMOND, hand, "C2 C3 C4", "", "SA DK", current,
        row(10 - hand.split(" ").length, Trump.DIAMOND, p(0, "H2"), p(1, "H3"),
            p(2, "HA"), p(3, "H4"), p(4, "H5")));
    var v = view(0, 0, Trump.DIAMOND, 17, hand, "C2 C3 C4", new CardFriend(card("SA")),
        UnrevealedFriend.INSTANCE, history, current);
    var facts = new PlayFacts(v);
    var filtered = TrumpRetention.withoutUndertrumps(v, facts, facts.legalActions());
    var policy = new RulePlayPolicy();
    if (expected.equals("forced")) {
      assertEquals(facts.legalActions(), filtered);
    } else {
      assertEquals(List.of(card(expected)), filtered.stream().map(a -> a.card()).toList());
    }
    assertTrue(filtered.contains(policy.chooseForContractTrial(v)));
    assertTrue(filtered.contains(policy.choose(v)));
  }
}
