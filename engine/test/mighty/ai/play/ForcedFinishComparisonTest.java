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
    var h =
        List.of(
            row(1, Trump.HEART, p(3, "D6"), p(4, "D10"), p(0, "DK"), p(1, "DQ"), p(2, "DJ")),
            row(2, Trump.HEART, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S8")),
            row(3, Trump.HEART, p(0, "SK"), p(1, "S9"), p(2, "S10"), p(3, "SJ"), p(4, "SQ")),
            row(4, Trump.HEART, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(5, Trump.HEART, p(0, "HK"), p(1, "H7"), p(2, "H8"), p(3, "H9"), p(4, "H10")),
            row(6, Trump.HEART, p(0, "HQ"), p(1, "HJ"), p(2, "JK"), p(3, "C7"), p(4, "C8")),
            row(7, Trump.HEART, p(2, "C9"), p(3, "CJ"), p(4, "CQ"), p(0, "CA"), p(1, "CK")),
            last);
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
        List.of(
            row(1, Trump.NO_TRUMP, p(3, "D6"), p(4, "D10"), p(0, "DK"), p(1, "DQ"), p(2, "DJ")),
            row(2, Trump.NO_TRUMP, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S8")),
            row(3, Trump.NO_TRUMP, p(0, "SK"), p(1, "S9"), p(2, "S10"), p(3, "SJ"), p(4, "SQ")),
            row(4, Trump.NO_TRUMP, p(0, "HK"), p(1, "HQ"), p(2, "HJ"), p(3, "H10"), p(4, "H9")),
            row(5, Trump.NO_TRUMP, p(0, "H8"), p(1, "H7"), p(2, "H6"), p(3, "H5"), p(4, "H4")),
            row(6, Trump.NO_TRUMP, p(0, "H3"), p(1, "H2"), p(2, "JK"), p(3, "S4"), p(4, "C8")),
            row(7, Trump.NO_TRUMP, p(2, "C9"), p(3, "CJ"), p(4, "CQ"), p(0, "CK"), p(1, "C7")),
            last);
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
    var h =
        List.of(
            row(1, Trump.HEART, p(3, "D6"), p(4, "D10"), p(0, "DK"), p(1, "DQ"), p(2, "DJ")),
            row(2, Trump.HEART, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S8")),
            row(3, Trump.HEART, p(0, "SK"), p(1, "S9"), p(2, "S10"), p(3, "SJ"), p(4, "SQ")),
            row(4, Trump.HEART, p(0, "HA"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(5, Trump.HEART, p(0, "HK"), p(1, "H7"), p(2, "H8"), p(3, "H9"), p(4, "H10")),
            row(6, Trump.HEART, p(0, "HQ"), p(1, "HJ"), p(2, "JK"), p(3, "C7"), p(4, "C8")),
            row(7, Trump.HEART, p(2, "CA"), p(3, "CJ"), p(4, "CQ"), p(0, "C9"), p(1, "CK")),
            last);
    var v =
        withPriorContract(
            view(
                2,
                3,
                Trump.HEART,
                16,
                owned,
                "",
                new CardFriend(card("CK")),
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
