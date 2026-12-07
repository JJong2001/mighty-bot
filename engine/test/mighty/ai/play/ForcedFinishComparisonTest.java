package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ForcedFinishComparisonTest {
  @Test
  void finalPairComparesUnknownLastTrumpWithoutAssigningItToDeclarer() {
    String owned = "C10 C2";
    var last = row(8, Trump.HEART, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    var current = List.of(p(1, "C3"), p(2, "C4"), p(3, "C5"), p(4, "C6"));
    var h = countedHistory(Trump.HEART, owned, "D7 D8 D9", "SA JK", "S2 S3 S4 H6", current, last);
    var v =
        view(
            0,
            3,
            Trump.HEART,
            16,
            owned,
            "",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(1)),
            h,
            current);
    var f = new PlayFacts(v);
    assertTrue(f.locations().possibleHolders(card("H6")).size() > 1, "마지막 기루 위치는 미확정입니다.");
    var direct =
        new TrickContinuation(v, f)
            .compareForcedFinish(
                new PlayDecision(p(0, "C2").action(), "동료 아래 흘리기"), f.legalActions());
    assertEquals(card("C10"), direct.action().card());
    var chosen = new RulePlayPolicy().recommend(v);
    assertEquals(card("C10"), chosen.action().card(), chosen.reason());
  }

  @Test
  void noTrumpFinalLeadCanMakePassingBetterThanTakingThePointNow() {
    String owned = "C10 C2";
    var last = row(8, Trump.NO_TRUMP, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    var current = List.of(p(1, "C3"), p(2, "C4"), p(3, "C5"), p(4, "C6"));
    var h =
        countedHistory(Trump.NO_TRUMP, owned, "D7 D8 D9", "SA JK", "HA CA S2 S3", current, last);
    var v =
        view(
            0,
            3,
            Trump.NO_TRUMP,
            16,
            owned,
            "",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(1)),
            h,
            current);
    var f = new PlayFacts(v);
    var usual = new PlayDecision(p(0, "C2").action(), "동료에게 마지막 선출을 맡기기");
    assertFalse(f.locations().possibleHolders(card("HA")).isEmpty());
    assertEquals(
        usual.action(),
        new TrickContinuation(v, f).compareForcedFinish(usual, f.legalActions()).action());
  }

  @Test
  void finalPairDoesNotWaitForAnOperatingSuitDefenseThatCannotAddAnotherTrick() {
    String owned = "C10 C2";
    var last = row(8, Trump.HEART, p(2, "D2"), p(3, "DA"), p(4, "D3"), p(0, "D4"), p(1, "D5"));
    var current = List.of(p(3, "C3"), p(4, "C4"), p(0, "C5"), p(1, "C6"));
    var h = countedHistory(Trump.HEART, owned, "D7 D8 D9", "SA JK", "S2 S3 S4 H6", current, last);
    var v =
        withPriorContract(
            view(
                2,
                3,
                Trump.HEART,
                16,
                owned,
                "",
                new CardFriend(card("DA")),
                new RevealedFriend(new Seat(1)),
                h,
                current),
            new mighty.game.bidding.Bid(15, Trump.CLUB));
    var f = new PlayFacts(v);
    assertTrue(f.locations().possibleHolders(card("H6")).size() > 1);
    var d = new RulePlayPolicy().recommend(v);
    assertEquals(card("C10"), d.action().card(), d.reason());
  }
}
