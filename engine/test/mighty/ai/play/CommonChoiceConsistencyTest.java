package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class CommonChoiceConsistencyTest {
  @Test
  void losingTrumpControlCannotBeOffsetByAddingUnrelatedPointCover() {
    var lostTrump = new CardResources.ControlExposure(true, 0, 1, 0);
    var lostRuff = new CardResources.ControlExposure(false, 1, 0, 0);
    var loosePoints = new CardResources.ControlExposure(false, 0, 0, 4);
    assertTrue(lostTrump.compareTo(lostRuff) > 0);
    assertTrue(lostRuff.compareTo(loosePoints) > 0);
    var v = coverView(false);
    var facts = new PlayFacts(v);
    var best = new RulePlayPolicy().choose(v);
    assertTrue(facts.resources().exposure(best).protectedPoints()
        <= facts.resources().exposure(p(4, "H2").action()).protectedPoints());
  }

  @Test
  void ordinaryCardsPrecedeSpecialsAndRetentionPrecedesRank() {
    var v = coverView(true);
    var resources = new PlayFacts(v).resources();
    var order = PlaySupport.spendingOrder(v);
    for (var pair : List.of(List.of("D2", "HQ"), List.of("HQ", "JK"), List.of("JK", "SA"))) {
      assertTrue(order.compare(p(4, pair.get(0)).action(), p(4, pair.get(1)).action()) < 0);
    }
    for (var a : v.hand()) {
      for (var b : v.hand()) {
        if (resources.retentionPriority(a) < resources.retentionPriority(b)) {
          assertTrue(resources.preservationCost(a).compareTo(resources.preservationCost(b)) < 0);
        }
      }
    }
  }

  @Test
  void declarerUsesTheSupportSignalAsAnExpectationNotASecuredWin() {
    var all = supportSignalHistory("CK");
    var fourth = row(4, Trump.NO_TRUMP, p(1, "D5"), p(2, "D6"), p(3, "DK"), p(4, "D7"), p(0, "D8"));
    var history = List.of(all.get(0), all.get(1), all.get(2), fourth);
    var current = List.of(p(3, "C7"), p(4, "C8"));
    var v =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "SA C4 HQ D9 D10 S6",
            "H10 HJ C10",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(1)),
            history,
            current);
    var facts = new PlayFacts(v);
    assertFalse(facts.allyWinning());
    assertTrue(
        new TrickContinuation(v, facts)
            .alliedFollowBehind()
            .orElseThrow()
            .alliedEvidenceDominates());
    var decision = policy.recommend(v);
    assertEquals(card("C4"), decision.action().card());
    assertTrue(decision.reason().contains("공개 상위 보유 근거"));
    var without = List.of(all.get(0), all.get(1), supportSignalHistory("CJ").get(2), fourth);
    var boundary =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            17,
            "SA C4 HQ D9 D10 S6",
            "H10 HJ C10",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(1)),
            without,
            current);
    assertFalse(policy.recommend(boundary).reason().contains("공개 상위 보유 근거"));
  }

  private java.util.List<mighty.game.trick.PublicTrick> supportSignalHistory(String honor) {
    return List.of(
        row(1, Trump.NO_TRUMP, p(0, "D2"), p(1, "DA"), p(2, "JK"), p(3, "D3"), p(4, "D4")),
        row(2, Trump.NO_TRUMP, p(1, "H2"), p(2, "HA"), p(3, "H3"), p(4, "H4"), p(0, "H5")),
        row(3, Trump.NO_TRUMP, p(2, "C2"), p(3, "C3"), p(4, "C5"), p(0, "C6"), p(1, honor)),
        row(4, Trump.NO_TRUMP, p(1, "D5"), p(2, "D6"), p(3, "DK"), p(4, "D7"), p(0, "SA")),
        row(5, Trump.NO_TRUMP, p(0, "H6"), p(1, "H7"), p(2, "H8"), p(3, "HK"), p(4, "H9")));
  }

  @Test
  void oppositionLeadActuallyUsesTheRetainedControlSignal() {
    var withSignal =
        view(
            3,
            0,
            Trump.NO_TRUMP,
            17,
            "C7 C8 S7 S8 D10",
            "",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(1)),
            supportSignalHistory("CK"),
            List.of());
    var noTopSignal =
        view(
            3,
            0,
            Trump.NO_TRUMP,
            17,
            "C7 C8 S7 S8 D10",
            "",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(1)),
            supportSignalHistory("CJ"),
            List.of());
    assertTrue(
        new TrickContinuation(withSignal, new PlayFacts(withSignal))
            .opposingLeadAfter(p(3, "C7").action())
            .isPresent());
    assertEquals(Suit.SPADE, ((StandardCard) policy.choose(withSignal).card()).suit());
    assertEquals(Suit.CLUB, ((StandardCard) policy.choose(noTopSignal).card()).suit());
  }

  @Test
  void risksAnOrdinaryAceToKeepMightyOnAScorelessOpening() {
    var contract = new mighty.game.bidding.Bid(16, Trump.DIAMOND);
    var v = replay(contract, contract, new CardFriend(card("SA")),
        List.of("H3 SK D6 D7 D8 D9 D10 DJ DQ DK",
                "SA HA H2 D2 D3 D4 C2 C3 S2 S3",
                "D5 S4 S5 S6 S7 S8 S9 S10 SJ SQ",
                "DA H4 H5 H6 H7 H8 H9 H10 HJ HQ",
                "HK C7 C8 C9 C10 CJ CQ CK CA JK"),
        "C4 C5 C6", List.of(), List.of(p(0, "H3")));
    assertEquals(UnrevealedFriend.INSTANCE, v.context().friendStatus());
    var facts = new PlayFacts(v);
    assertTrue(facts.legalActions().contains(p(1, "HA").action()));
    assertTrue(facts.legalActions().contains(p(1, "SA").action()));
    assertFalse(facts.isSecured(p(1, "HA")));
    assertEquals(card("HA"), policy.choose(v).card());
  }

  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void equivalentWinningRanksCollectThePointNow() {
    var v =
        view(
            4,
            0,
            Trump.NO_TRUMP,
            17,
            "H9 H10 D2 D3 C2 C3 CJ S2 S3",
            "",
            new CardFriend(card("CJ")),
            mighty.game.friend.UnrevealedFriend.INSTANCE,
            List.of(
                row(1, Trump.NO_TRUMP, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S4"))),
            List.of(p(0, "H2"), p(1, "H3"), p(2, "H4"), p(3, "H5")));
    assertEquals(card("H10"), policy.choose(v).card());
  }

  @Test
  void ordinaryKingCanAnswerMightySuitOpening() {
    for (var trump : List.of(Trump.HEART, Trump.SPADE)) {
      String m = trump == Trump.SPADE ? "D" : "S";
      var v =
          view(
              4,
              0,
              trump,
              16,
              m + "4 " + m + "K " + m + "A H2 H3 H4 C2 C3 C4 C5",
              "",
              new CardFriend(card(m + "A")),
              mighty.game.friend.UnrevealedFriend.INSTANCE,
              List.of(),
              List.of(p(0, m + "2"), p(1, m + "3"), p(2, m + "5"), p(3, m + "6")));
      assertEquals(card(m + "K"), policy.choose(v).card());
    }
  }

  @Test
  void jokerSupportKeepsTheCoverOfAnUnseenUpper() {
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "HK HJ DJ DQ D9 S2 S3 S4 S5",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(2)),
            List.of(
                row(1, Trump.HEART, p(0, "D2"), p(1, "D3"), p(2, "SA"), p(3, "D4"), p(4, "D5"))),
            List.of(p(2, "C2"), p(3, "JK"), p(4, "C3"), p(0, "C4")));
    assertTrue(
        Set.of(card("DJ"), card("DQ")).contains(policy.choose(v).card()),
        () -> policy.recommend(v).toString());
  }

  @Test
  void intermediateOutsideRankPreventsPointEquivalence() {
    var v =
        view(
            4,
            0,
            Trump.NO_TRUMP,
            17,
            "H8 H10 D2 D3 C2 C3 CJ S2 S3",
            "",
            new CardFriend(card("CJ")),
            mighty.game.friend.UnrevealedFriend.INSTANCE,
            List.of(
                row(1, Trump.NO_TRUMP, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S4"))),
            List.of(p(0, "H2"), p(1, "H3"), p(2, "H4"), p(3, "H5")));
    var chosen = new PlayDecision(p(4, "H8").action(), "대조 후보");
    assertEquals(
        card("H8"),
        new CardResources(v, new PlayFacts(v))
            .collectEquivalentPoint(chosen, new PlayFacts(v).legalActions())
            .action()
            .card());
  }

  @Test
  void theSameRankPrincipleAppliesToOtherRoles() {
    for (int declarer : List.of(4, 1)) {
      var v =
          view(
              4,
              declarer,
              Trump.NO_TRUMP,
              17,
              "H9 H10 D2 D3 C2 C3 CJ S2 S3",
              declarer == 4 ? "D7 D8 D9" : "",
              new CardFriend(card("SK")),
              new RevealedFriend(new Seat(2)),
              List.of(
                  row(1, Trump.NO_TRUMP,
                      java.util.stream.IntStream.range(0, 5)
                          .map(offset -> (declarer + offset) % 5)
                          .mapToObj(seat -> p(seat, List.of("SA", "S5", "SK", "S7", "S4").get(seat)))
                          .toArray(mighty.game.trick.PublicPlay[]::new))),
              List.of(p(0, "H2"), p(1, "H3"), p(2, "H4"), p(3, "H5")));
      assertEquals(card("H10"), policy.choose(v).card());
    }
  }

  @Test
  void pointCoverComparisonDoesNotRequireExactlyTwoCards() {
    var v = coverView(false);
    var f = new PlayFacts(v);
    var decision =
        new CardResources(v, f)
            .preservePointCover(new PlayDecision(p(4, "H2").action(), "물패 후보"), f.legalActions());
    assertEquals(card("H10"), decision.action().card());
    // 전체 후보 비교에서는 다른 문양의 불필요한 점수를 지원해 하트 받침을 모두 남길 수 있습니다.
    var actual = policy.choose(v);
    assertEquals(1, actual.card().points());
    assertTrue(f.resources().controlLoss(actual) < f.resources().controlLoss(decision.action()));
  }

  @Test
  void safeRecoveryKeepsTheDevelopableCover() {
    var v = coverView(true);
    var f = new PlayFacts(v);
    var decision =
        new CardResources(v, f)
            .preservePointCover(new PlayDecision(p(4, "H2").action(), "물패 후보"), f.legalActions());
    assertEquals(card("H2"), decision.action().card());
  }

  private mighty.game.observation.View coverView(boolean recovery) {
    return view(
        4,
        4,
        Trump.NO_TRUMP,
        17,
        "HQ H10 H2 DJ D10 SJ S10 D2 " + (recovery ? "JK" : "S2"),
        "D7 D8 D9",
        new CardFriend(card("CA")),
        new RevealedFriend(new Seat(1)),
        List.of(row(1, Trump.NO_TRUMP, p(4, "S4"), p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"))),
        List.of(p(0, "C2"), p(1, "CA"), p(2, "C3"), p(3, "C4")));
  }

  @Test
  void aLowSecuredRuffPreservesTheTopThatBlocksTheExternalQueen() {
    var v =
        view(
            4,
            0,
            Trump.HEART,
            17,
            "HK H2 H3 D4 D5 D6 SJ S10 S2",
            "",
            new CardFriend(card("HA")),
            new RevealedFriend(new Seat(1)),
            List.of(
                row(1, Trump.HEART, p(0, "SA"), p(1, "HA"), p(2, "S5"), p(3, "S6"), p(4, "S7"))),
            List.of(p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C7")));
    var f = new PlayFacts(v);
    var selected = new PlayDecision(p(4, "HK").action(), "높은 간 후보");
    var played = new CardResources(v, f).preserveRuffControls(selected, f.legalActions()).action().card();
    assertTrue(java.util.Set.of(card("H2"), card("H3")).contains(played),
        () -> "Expected H2 or H3, got " + played);
  }

  @Test
  void uncertainOverruffDoesNotReplaceSecuredHighRuff() {
    var v =
        view(
            1,
            0,
            Trump.HEART,
            17,
            "HK H2 H3 D4 D5 D6 SJ S10 S2",
            "",
            new CardFriend(card("SK")),
            new RevealedFriend(new Seat(4)),
            List.of(
                row(1, Trump.HEART, p(0, "SA"), p(1, "S7"), p(2, "HA"), p(3, "S6"), p(4, "SK"))),
            List.of(p(0, "CA")));
    var f = new PlayFacts(v);
    var selected = new PlayDecision(p(1, "HK").action(), "높은 간 후보");
    assertEquals(
        card("HK"),
        new CardResources(v, f).preserveRuffControls(selected, f.legalActions()).action().card());
  }

  @Test
  void connectedSupportMakesASoftPublicHintWithoutReadingTheActorHand() {
    var first = row(1, Trump.HEART, p(0, "S2"), p(1, "S3"), p(2, "S4"), p(3, "S5"), p(4, "SA"));
    var second = row(2, Trump.HEART, p(4, "D2"), p(0, "DA"), p(1, "D3"), p(2, "D4"), p(3, "D5"));
    var current = List.of(p(0, "C2"), p(1, "C3"), p(2, "C5"), p(3, "C6"));
    var friend =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "CK CA C4 JK H2 H3 H4 D6",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(4)),
            List.of(first, second),
            current);
    assertEquals(card("CK"), policy.choose(friend).card());
    var completed = row(3, Trump.HEART, p(0, "C2"), p(1, "C3"), p(2, "C5"), p(3, "C6"), p(4, "CK"));
    for (String hand : List.of("H5 H6 H7 H8 H9 H10 D7", "H5 H6 H7 H8 H9 HJ D7")) {
      var observer =
          view(
              0,
              0,
              Trump.HEART,
              16,
              hand,
              "D8 D9 D10",
              new CardFriend(card("SA")),
              new RevealedFriend(new Seat(4)),
              List.of(first, second, completed),
              List.of(p(4, "C4")));
      var facts = new PlayFacts(observer);
      assertTrue(
          facts.behavior().holdingHints().stream()
              .anyMatch(
                  h ->
                      h.seat().equals(new Seat(4))
                          && h.card().equals(card("CA"))
                          && h.strength() == BoardInference.HoldingAssessment.HINT));
      assertTrue(facts.locations().possibleHolders(card("CA")).size() > 1);
      assertTrue(
          facts.locations().behavioralWeight(new Seat(4), card("CA"))
              > facts.locations().behavioralWeight(new Seat(1), card("CA")));
    }
  }

  @Test
  void traceDistinguishesAnActualOverrideFromUnselectedCandidates() {
    var v =
        view(
            4,
            0,
            Trump.NO_TRUMP,
            17,
            "H9 H10 D2 D3 C2 C3 CJ S2 S3",
            "",
            new CardFriend(card("CJ")),
            mighty.game.friend.UnrevealedFriend.INSTANCE,
            List.of(
                row(1, Trump.NO_TRUMP, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S4"))),
            List.of(p(0, "H2"), p(1, "H3"), p(2, "H4"), p(3, "H5")));
    var trace = new java.util.concurrent.atomic.AtomicReference<TurnTrace>();
    policy.recommend(v, trace::set);
    assertTrue(
        trace.get().revisions().stream()
            .anyMatch(
                r -> r.before().card().equals(card("H9")) && r.after().card().equals(card("H10"))));
    assertTrue(
        trace.get().resources().stream()
            .anyMatch(r -> r.action().card().equals(card("H10")) && r.secured()));
  }
}
