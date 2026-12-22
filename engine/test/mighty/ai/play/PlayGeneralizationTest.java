package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.model.*;
import org.junit.jupiter.api.Test;

/** 원본 대국을 복원한 것이 아닌, 공개 관측의 관계와 경계를 검사하는 구성 상황입니다. */
class PlayGeneralizationTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void independentOpeningSignalsUseTheSameSoftEvidenceForKQJ() {
    for (String rank : List.of("K", "Q", "J", "10")) {
      var v =
          view(
              1,
              0,
              Trump.HEART,
              16,
              "SA H2 H3 H4 D2 D3 D4 S2 S3 S4",
              "",
              new CardFriend(Joker.INSTANCE),
              UnrevealedFriend.INSTANCE,
              List.of(),
              List.of(p(0, "C" + rank)));
      var hints =
          new PlayFacts(v)
              .behavior().holdingHints().stream()
                  .filter(
                      h ->
                          h.evidence()
                              == PublicBehaviorInference.HoldingEvidence
                                  .INDEPENDENT_FRIEND_OPENING_HONOR)
                  .toList();
      assertFalse(hints.isEmpty(), rank);
      assertTrue(
          hints.stream().allMatch(h -> h.strength() == BoardInference.HoldingAssessment.HINT));
      assertEquals(new HashSet<>(hints).size(), hints.size());
    }
  }

  @Test
  void mightyAndSameSuitAceRequestsDoNotClaimIndependentUpperControl() {
    for (String friend : List.of("SA", "CA")) {
      var v =
          view(
              1,
              0,
              Trump.HEART,
              16,
              "H2 H3 H4 D2 D3 D4 S2 S3 S4 C2",
              "",
              new CardFriend(card(friend)),
              UnrevealedFriend.INSTANCE,
              List.of(),
              List.of(p(0, "CQ")));
      assertTrue(
          new PlayFacts(v)
              .behavior().holdingHints().stream()
                  .noneMatch(
                      h ->
                          h.evidence()
                              == PublicBehaviorInference.HoldingEvidence
                                  .INDEPENDENT_FRIEND_OPENING_HONOR));
    }
  }

  private View attempt(boolean spentAK, int self, Trump trump) {
    var history = new ArrayList<mighty.game.trick.PublicTrick>();
    String hand = "CJ C7 SA D2 D3 H2 H3 H4";
    if (trump == Trump.CLUB && spentAK) {
      history.add(row(1, trump, p(0, "DA"), p(1, "D5"), p(2, "D6"), p(3, "D7"), p(4, "D4")));
    } else {
      hand += " D4";
    }
    if (spentAK) {
      history.add(
          row(history.size() + 1, trump, p(0, "CA"), p(1, "CK"), p(2, "C2"), p(3, "C3"), p(4, "C4")));
    } else {
      hand += " D5";
    }
    var current =
        self == 4 ? List.of(p(0, "C5"), p(1, "C6"), p(2, "C8"), p(3, "C9")) : List.of(p(0, "C5"));
    return view(
        self,
        0,
        trump,
        17,
        hand,
        "",
        new CardFriend(card("SA")),
        UnrevealedFriend.INSTANCE,
        history,
        current);
  }

  @Test
  void jackAfterAceKingHaveGoneIsAnOrdinaryAttemptInTrumpAndSideSuit() {
    for (var trump : List.of(Trump.CLUB, Trump.HEART)) {
      var v = attempt(true, 4, trump);
      var f = new PlayFacts(v);
      assertTrue(
          HonorGamble.openingHonorCandidates(v, f, f.legalActions()).contains(p(4, "CJ").action()));
      assertEquals(1, HonorGamble.outlook(v, f, p(4, "CJ").action()).upperAlreadyActed());
      assertEquals(0, HonorGamble.outlook(v, f, p(4, "CJ").action()).upperBehind());
      assertEquals(card("CJ"), policy.choose(v).card());
    }
  }

  @Test
  void multipleLivingUppersAreNotEquivalentToOneRemainingBlocker() {
    var developed = attempt(true, 1, Trump.HEART);
    var raw = attempt(false, 1, Trump.HEART);
    int one =
        HonorGamble.outlook(developed, new PlayFacts(developed), p(1, "CJ").action()).upperBehind();
    int many = HonorGamble.outlook(raw, new PlayFacts(raw), p(1, "CJ").action()).upperBehind();
    assertEquals(1, one);
    assertEquals(3, many);
    assertTrue(many > one);
  }

  @Test
  void movingTheSameHiddenUpperCandidatesBehindChangesTheAttemptRisk() {
    var front = attempt(true, 4, Trump.HEART);
    var behind = attempt(true, 1, Trump.HEART);
    assertEquals(
        0, HonorGamble.outlook(front, new PlayFacts(front), p(4, "CJ").action()).upperBehind());
    assertTrue(
        HonorGamble.outlook(behind, new PlayFacts(behind), p(1, "CJ").action()).upperBehind() > 0);
  }

  @Test
  void originalKingAttemptStillUsesTheSameRelativeComparison() {
    var v =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "CK SA C7 D2 D3 D4 H2 H3 H4 H5",
            "",
            new CardFriend(card("SA")),
            mighty.game.friend.UnrevealedFriend.INSTANCE,
            List.of(),
            List.of(p(0, "C8"), p(1, "C3"), p(2, "C4"), p(3, "C5")));
    var facts = new PlayFacts(v);
    assertTrue(
        HonorGamble.openingHonorCandidates(v, facts, facts.legalActions())
            .contains(p(4, "CK").action()));
    assertEquals(card("CK"), policy.choose(v).card());
  }

  @Test
  void developmentUsesRemainingBlockersRatherThanAbsoluteTenBoundary() {
    var low =
        new SuitDevelopment(
            Suit.CLUB,
            List.of((StandardCard) card("C9"), (StandardCard) card("C8")),
            List.of((StandardCard) card("C10")));
    assertTrue(low.canDevelop());
    var deep =
        new SuitDevelopment(
            Suit.CLUB, low.held(), List.of((StandardCard) card("C10"), (StandardCard) card("CJ")));
    assertFalse(deep.canDevelop());
  }

  @Test
  void bypassedOrdinaryControlWorksOutsideTrumpAndAfterRankPromotion() {
    var first = row(1, Trump.HEART, p(0, "D2"), p(1, "SA"), p(2, "D3"), p(3, "D4"), p(4, "D5"));
    var second = row(2, Trump.HEART, p(1, "CK"), p(2, "CA"), p(3, "C2"), p(4, "C3"), p(0, "C4"));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "H2 H3 H4 H5 H6 H7 D6 D7",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            List.of(first, second),
            List.of(p(2, "CJ"), p(3, "C5"), p(4, "C6"), p(0, "JK")));
    assertTrue(
        new PlayFacts(v)
            .behavior()
            .bypassedOrdinaryControl(new Seat(0), (StandardCard) card("CQ")));
    assertTrue(new PlayFacts(v).locations().possibleHolders(card("CQ")).size() > 1);
  }

  @Test
  void tracingCannotChangeTheFinalPolicySelection() {
    var v = attempt(true, 4, Trump.HEART);
    var plain = policy.choose(v);
    var observed = new ArrayList<TurnTrace>();
    assertEquals(plain, policy.recommend(v, observed::add).action());
    assertEquals(1, observed.size());
    assertEquals(plain, observed.get(0).selected());
  }

  @Test
  void jokerReturnFallbackReadsQueenConnectedControlWithoutKingSpecificOpening() {
    var nt = Trump.NO_TRUMP;
    var history =
        List.of(
            row(1, nt, p(0, "CQ"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(2, nt, p(0, "D2"), p(1, "JK"), p(2, "D3"), p(3, "D4"), p(4, "D5")));
    var v =
        view(
            1,
            0,
            nt,
            17,
            "C8 C9 H2 H3 H4 S2 S3 S4",
            "",
            new CardFriend(Joker.INSTANCE),
            new RevealedFriend(new Seat(1)),
            history,
            List.of());
    var decision = policy.recommend(v);
    assertEquals(card("C9"), decision.action().card());
    assertTrue(decision.reason().contains("연결 상위 보유 신호"), decision.reason());
  }

  @Test
  void bypassSignalComparesTheCurrentWinnerEvenThoughItIsAlreadyOnTheTable() {
    var history =
        List.of(row(1, Trump.CLUB, p(0, "H2"), p(1, "H3"), p(2, "HA"), p(3, "H4"), p(4, "H5")));
    var v =
        view(
            1,
            0,
            Trump.CLUB,
            16,
            "C2 C3 C4 D2 D3 D4 S2 S3 S4",
            "",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            history,
            List.of(p(2, "HQ"), p(3, "H6"), p(4, "H7"), p(0, "JK")));
    var facts = new PlayFacts(v);
    assertTrue(facts.cards().outsideCards().contains(card("SA")));
    assertTrue(facts.behavior().bypassedOrdinaryControl(new Seat(0), (StandardCard) card("HK")));
    assertTrue(facts.locations().possibleHolders(card("HK")).contains(new Seat(0)));
  }

  @Test
  void sideControlSignalDoesNotActivateTheLegacyTrumpAceSupportFlag() {
    var history =
        List.of(row(1, Trump.HEART, p(0, "D2"), p(1, "D3"), p(2, "DA"), p(3, "D4"), p(4, "D5")));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "H2 H3 H4 D6 D7 D8 S2 S3 S4",
            "",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            history,
            List.of(p(2, "CK"), p(3, "C2"), p(4, "C3"), p(0, "JK")));
    var behavior = new PlayFacts(v).behavior();
    assertTrue(behavior.bypassedOrdinaryControl(new Seat(0), (StandardCard) card("CA")));
    assertFalse(behavior.trumpAceBypassedAgainstKing());
  }
}
