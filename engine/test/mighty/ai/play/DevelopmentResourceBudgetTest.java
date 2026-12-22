package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class DevelopmentResourceBudgetTest {
  @Test
  void developmentCannotReuseTheJokerAlreadyBudgetedForExtraction() {
    var v =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "SA D2 DQ DK C2 C3 C5 C10 CQ JK",
            "H2 H3 H4",
            new CardFriend(card("DA")),
            UnrevealedFriend.INSTANCE,
            List.of(),
            List.of());
    var f = new PlayFacts(v);
    var plan = SuitDevelopment.analyze(v, f, Suit.CLUB);
    var free = ControlRecoveryPlan.development(v, f, plan, card("SA"));
    assertTrue(free.routes().stream().anyMatch(x -> x.card() instanceof Joker));
    var r = ControlRecoveryPlan.development(v, f, plan, card("SA"), Set.of(Joker.INSTANCE));
    assertTrue(
        r.routes().stream().noneMatch(x -> x.card() instanceof Joker),
        "개발에 쓸 조커를 이후 회수로 중복 계산하지 않습니다.");
  }

  @Test
  void returnedSideIsTakenOrdinarilyBeforeBudgetingJokerForDevelopment() {
    var h =
        List.of(row(1, Trump.NO_TRUMP, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5")));
    var v =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "SA DQ DK C2 C3 C5 C10 CQ JK",
            "H2 H3 H4",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of(p(1, "D6"), p(2, "D7"), p(3, "D8"), p(4, "D9")));
    var d = new RulePlayPolicy().recommend(v);
    assertTrue(Set.of(card("DQ"), card("DK")).contains(d.action().card()), d.reason());
  }

  @Test
  void receivingTheSideDoesNotImmediatelySpendTheSavedRecoveryOnTheNextLead() {
    var h =
        List.of(
            row(1, Trump.NO_TRUMP, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5")),
            row(2, Trump.NO_TRUMP, p(1, "D6"), p(2, "D7"), p(3, "D8"), p(4, "D9"), p(0, "DQ")));
    var v =
        withPriorContract(
            view(
                0,
                0,
                Trump.NO_TRUMP,
                17,
                "SA DK C2 C3 C5 C10 CQ JK",
                "H2 H3 H4",
                new CardFriend(card("DA")),
                new RevealedFriend(new Seat(1)),
                h,
                List.of()),
            new mighty.game.bidding.Bid(16, Trump.DIAMOND));
    var d = new RulePlayPolicy().recommend(v);
    assertNotEquals(card("SA"), d.action().card(), d.reason());
    if (d.action() instanceof JokerLead j) assertEquals(Suit.CLUB, j.declaredSuit());
  }

  @Test
  void aFullyDevelopedSuitDoesNotReserveMightyForAnInventedFurtherLoss() {
    var h =
        List.of(
            row(1, Trump.NO_TRUMP, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5")),
            row(2, Trump.NO_TRUMP, p(1, "D6"), p(2, "D7"), p(3, "D8"), p(4, "D9"), p(0, "DQ")));
    var v =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "SA DK C2 C10 CQ CK CA JK",
            "H2 H3 H4",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    var f = new PlayFacts(v);
    assertTrue(
        ControlRecoveryPlan.preserveDevelopmentRecovery(
                v, f, f.legalActions(), new PlayDecision(p(0, "SA").action(), "개발이 끝난 상태의 마이티 사용"))
            .isEmpty());
  }
}
