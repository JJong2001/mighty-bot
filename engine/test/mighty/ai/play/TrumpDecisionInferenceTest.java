package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.*;
import org.junit.jupiter.api.Test;

/** 사용자 원본이 아닌, 공개 진행과 행동자 패만으로 구성한 A~E 가정 재현입니다. */
class TrumpDecisionInferenceTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void deepTrumpGuardCanDeclineOverruff() {
    var v = guardView(16, "SK S2 S3 S4 D2 D3");
    assertEquals(card("D2"), policy.choose(v).card());
  }

  @Test
  void takesDeepGuardWhenCaptureDefeatsContractNow() {
    assertEquals(card("SK"), policy.choose(guardView(17, "SK S2 S3 S4 D2 D3")).card());
  }

  @Test
  void shallowGuardStillCapturesInsteadOfBlindlyWaiting() {
    assertEquals(card("SK"), policy.choose(guardView(16, "SK S2 C7 C8 D2 D3")).card());
  }

  @Test
  void lowerFollowCanLeaveAWinForDefenderBehind() {
    var v = delegation(1, false);
    var selectedPlay = policy.choose(v);
    assertEquals(
        card("H6"),
        selectedPlay.card(),
        () ->
            selectedPlay
                + " / "
                + new TrickContinuation(v, new PlayFacts(v)).alliedTrumpFollowBehind());
  }

  @Test
  void takesAceWhenNoDefenderRemainsBehind() {
    assertEquals(card("HA"), policy.choose(delegation(4, false)).card());
  }

  @Test
  void takesAceWhenDefendersBehindAreTrumpVoid() {
    assertEquals(card("HA"), policy.choose(delegation(1, true)).card());
  }

  @Test
  void takesAceWhenCurrentPointsAreDecisive() {
    var own = "HA H6 D6 D7 S2 S3";
    var current = List.of(p(0, "H8"), p(1, "D10"), p(2, "CQ"));
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "JK")),
            row(2, Trump.HEART, p(0, "HK"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(3, Trump.HEART, p(0, "HQ"), p(1, "C3"), p(2, "C4"), p(3, "HJ"), p(4, "C5")),
            row(4, Trump.HEART, p(0, "H10"), p(1, "C6"), p(2, "C7"), p(3, "H7"), p(4, "C8")));
    var v = view(3, 0, Trump.HEART, 20, own, "", SpecialFriend.NONE, NoFriend.INSTANCE, h, current);
    assertEquals(card("HA"), policy.choose(v).card());
  }

  @Test
  void friendDoesNotTradeTwoAlliedTrumpsForOnePossibleDefender() {
    var v = returnView("H2 H9 C6 C7 D6", "DQ");
    var f = new PlayFacts(v);
    assertEquals(3, f.cards().trumps().outside().size());
    assertFalse(Trump.HEART.matches(((StandardCard) policy.choose(v).card()).suit()));
  }

  @Test
  void friendMayReturnWinningTrumpForAUsefulDraw() {
    var v = returnView("H2 HK C6 C7 D6", "DQ");
    assertEquals(card("HK"), policy.choose(v).card());
  }

  @Test
  void friendAlreadyStopsWhenOnlyTwoExternalTrumpsRemain() {
    var v = returnView("H2 H9 C6 C7 D6", "HQ");
    assertFalse(Trump.HEART.matches(((StandardCard) policy.choose(v).card()).suit()));
  }

  @Test
  void feedsSideGuardWhenDeclarerHasNoSideCardsLeft() {
    assertEquals(card("DK"), policy.choose(lastSide(true)).card());
  }

  @Test
  void mayKeepSideGuardWhenDeclarerCanStillHoldThatSuit() {
    assertEquals(card("D2"), policy.choose(lastSide(false)).card());
  }

  @Test
  void jokerBeforeOrdinaryTopIsEvidenceNotAHolderExclusion() {
    var v = jokerTopView(true);
    var f = new PlayFacts(v);
    assertTrue(f.locations().possibleHolders(card("HA")).contains(new Seat(0)));
    assertTrue(f.locations().behavioralWeight(new Seat(0), card("HA")) < 1);
    assertTrue(
        new TrickContinuation(v, f)
            .alliedTrumpFollowBehind()
            .orElseThrow()
            .alliedEvidenceDominates());
    assertEquals(card("D10"), policy.choose(v).card());
  }

  @Test
  void ordinaryTopCannotBeatJokerOnTheSameTrick() {
    var v = jokerTopView(true);

    // 같은 조커를 이력과 현재에 중복시키지 않고, 조커 사용 전 관측을 만듭니다.
    var before =
        view(
            3,
            0,
            Trump.HEART,
            16,
            "D10 D2 CQ C2 S2 S3 S4 S9",
            "",
            new CardFriend(card("C5")),
            mighty.game.friend.UnrevealedFriend.INSTANCE,
            v.context().history().subList(0, 2),
            List.of(
                new mighty.game.trick.PublicPlay(
                    new Seat(2), new mighty.game.action.JokerLead(Suit.HEART))));
    assertTrue(
        new TrickContinuation(before, new PlayFacts(before)).alliedTrumpFollowBehind().isEmpty());
  }

  @Test
  void noJokerBypassDoesNotInventOrdinaryTopEvidence() {
    var v = jokerTopView(false);
    var facts = new PlayFacts(v);
    var ace = (mighty.model.StandardCard) card("HA");
    assertFalse(facts.behavior().bypassedOrdinaryControl(new Seat(0), ace));
    // 초구 조커 소진 뒤 2구에 주공이 낮은 기루를 선출했다. 3구 K 후출과는 별개의 근거다.
    assertEquals(1.0, facts.behavior().trumpHonorEvidence(ace));
    var weight = facts.locations().behavioralWeight(new Seat(0), ace);
    assertTrue(weight > 0 && weight < 1, "낮은 기루 선출은 A 보유 가능성을 낮추지만 배제하지 않는다");
  }

  @Test
  void exactTrumpRangeIsDifferentFromAPossibleLastSide() {
    var confirmed = lastSide(true);
    assertEquals(
        0,
        new PlayFacts(confirmed).locations().remainingResources(new Seat(0)).nonTrumps().maximum());
    var possible = lastSide(false);
    assertTrue(
        new PlayFacts(possible).locations().remainingResources(new Seat(0)).nonTrumps().maximum()
            > 0);
  }

  @Test
  void declarerUsesSameExchangeAssessmentWithOwnPrivateCounting() {
    var source = returnView("H2 H9 C6 C7 D6", "DQ");
    var h = new java.util.ArrayList<>(source.context().history());
    h.set(4, row(5, Trump.HEART, p(1, "D2"), p(2, "D8"), p(3, "D3"), p(4, "D4"), p(0, "DA")));
    var v =
        view(
            0,
            0,
            Trump.HEART,
            16,
            "H2 H9 C6 C7 D6",
            "C8 D7 S2",
            new CardFriend(Joker.INSTANCE),
            new RevealedFriend(new Seat(2)),
            h,
            List.of());
    var f = new PlayFacts(v);
    assertTrue(f.cards().trumps().exchangeOutlook(f).wastesAlliedControl());
    assertFalse(Trump.HEART.matches(((StandardCard) policy.choose(v).card()).suit()));
  }

  @Test
  void possibleAlliedFollowDoesNotBecomeCertainOwnership() {
    var v = delegation(1, false);
    var f = new PlayFacts(v);
    assertTrue(f.locations().possibleHolders(card("H9")).contains(new Seat(0)));
    assertFalse(
        new TrickContinuation(v, f).alliedTrumpFollowBehind().orElseThrow().onlyAlliedCandidates());
  }

  @Test
  void ownPointCanBeDecisiveEvenBeforeAnyPointsAreOnTable() {
    var source = delegation(1, false);
    var v =
        view(
            1,
            0,
            Trump.HEART,
            20,
            "HA H6 D6 D7 S2 S3",
            "",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            source.context().history(),
            source.trick());
    assertEquals(card("HA"), policy.choose(v).card());
  }

  @Test
  void liveMightyPreventsOrdinaryTopBypassEvidence() {
    var source = jokerTopView(true);
    var h = new java.util.ArrayList<>(source.context().history());
    h.set(0, row(1, Trump.HEART, p(0, "SK"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S8")));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "D10 D2 CQ C2 S2 S3 S4",
            "",
            new CardFriend(card("C5")),
            new RevealedFriend(new Seat(4)),
            h,
            source.trick());
    assertFalse(
        new PlayFacts(v)
            .behavior()
            .bypassedOrdinaryControl(new Seat(0), (StandardCard) card("HA")));
  }

  @Test
  void changingOnlyHiddenHandsCannotChangeTrumpInferenceOrPolicy() {
    var own = mighty.data.CardParser.parseList("SK S2 S3 S4 D2 D3 HA H2 C2 C3");
    var kitty = mighty.data.CardParser.parseList("D4 C4 H3");
    var views = new java.util.ArrayList<View>();
    for (int seed : List.of(7, 19)) {
      var pool = new java.util.ArrayList<>(mighty.game.deal.DeckFactory.create());
      pool.removeAll(own);
      pool.removeAll(kitty);
      java.util.Collections.shuffle(pool, new java.util.Random(seed));
      var round =
          mighty.ai.evaluation.PreparedRoundEvaluator.createRound(
              own, new mighty.game.bidding.Bid(16, Trump.SPADE), kitty, pool);
      round.takeKitty(new Seat(0));
      round.discard(new Seat(0), kitty);
      round.chooseFriend(new Seat(0), new CardFriend(card("D5")));
      views.add(round.currentView());
    }
    var a = new PlayFacts(views.get(0));
    var b = new PlayFacts(views.get(1));
    for (var seat : views.get(0).context().playOrder().seats()) {
      assertEquals(a.locations().remainingResources(seat), b.locations().remainingResources(seat));
      for (Suit suit : Suit.values()) {
        assertEquals(a.locations().countRange(seat, suit), b.locations().countRange(seat, suit));
      }
    }
    assertEquals(a.cards().trumps().exchangeOutlook(a), b.cards().trumps().exchangeOutlook(b));
    assertEquals(policy.choose(views.get(0)), policy.choose(views.get(1)));
  }

  private static View jokerTopView(boolean bypass) {
    var first =
        bypass
            ? row(1, Trump.HEART, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "S8"))
            : row(1, Trump.HEART, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "JK"));
    var h =
        List.of(
            first,
            row(2, Trump.HEART, p(0, "H2"), p(1, "C3"), p(2, "H5"), p(3, "H3"), p(4, "H4")),
            row(
                3,
                Trump.HEART,
                p(2, "H6"),
                p(3, "HJ"),
                p(4, "C5"),
                p(0, bypass ? "JK" : "HK"),
                p(1, "C4")));
    return view(
        1,
        0,
        Trump.HEART,
        16,
        "D10 D2 CQ C2 S2 S3 S4",
        "",
        new CardFriend(card("C5")),
        new RevealedFriend(new Seat(4)),
        h,
        List.of(p(0, "H7")));
  }

  private static View guardView(int points, String own) {
    var h =
        List.of(
            row(1, Trump.SPADE, p(0, "CA"), p(1, "C3"), p(2, "C4"), p(3, "C5"), p(4, "C6")),
            row(2, Trump.SPADE, p(0, "S8"), p(1, "S5"), p(2, "SA"), p(3, "S6"), p(4, "S7")),
            row(3, Trump.SPADE, p(2, "D4"), p(3, "DA"), p(4, "D5"), p(0, "D6"), p(1, "D7")),
            row(
                4,
                Trump.SPADE,
                new mighty.game.trick.PublicPlay(
                    new Seat(3), new mighty.game.action.JokerLead(Suit.HEART)),
                p(4, "H3"),
                p(0, "H4"),
                p(1, "H5"),
                p(2, "H6")));
    return view(
        1,
        0,
        Trump.SPADE,
        points,
        own,
        "",
        new CardFriend(card("D5")),
        new RevealedFriend(new Seat(4)),
        h,
        List.of(p(3, "H2"), p(4, "C2"), p(0, "SJ")));
  }

  private static View delegation(int self, boolean voidBehind) {
    String own = "HA H6 D6 D7 S2 S3";
    var current =
        self == 4 ? List.of(p(0, "H8"), p(1, "D2"), p(2, "D3"), p(3, "D4")) : List.of(p(0, "H8"));
    PublicTrick last =
        voidBehind
            ? row(4, Trump.HEART, p(0, "H10"), p(1, "H7"), p(2, "C6"), p(3, "C4"), p(4, "C5"))
            : null;
    var h =
        voidBehind
            ? List.of(
            row(1, Trump.HEART, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "JK")),
            row(2, Trump.HEART, p(0, "HK"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
            row(3, Trump.HEART, p(0, "HQ"), p(1, "HJ"), p(2, "C7"), p(3, "C8"), p(4, "C9")),
            last)
            : List.of(
                row(1, Trump.HEART, p(0, "SA"), p(1, "S5"), p(2, "S6"), p(3, "S7"), p(4, "JK")),
                row(2, Trump.HEART, p(0, "H7"), p(1, "H2"), p(2, "H3"), p(3, "H4"), p(4, "H5")),
                row(3, Trump.HEART, p(0, "HK"), p(1, "H10"), p(2, "HJ"), p(3, "HQ"), p(4, self == 4 ? "H9" : "D8")),
                row(4, Trump.HEART, p(0, "CA"), p(1, "C8"), p(2, "C9"), p(3, "C10"), p(4, "CJ")));
    return view(
        self, 0, Trump.HEART, 16, own, "", SpecialFriend.NONE, NoFriend.INSTANCE, h, current);
  }

  private static View returnView(String own, String secondLast) {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5")),
            row(2, Trump.HEART, p(0, "H4"), p(1, "H5"), p(2, "JK"), p(3, "HJ"), p(4, secondLast)),
            row(3, Trump.HEART, p(2, "H6"), p(3, "C10"), p(4, "D10"), p(0, "SA"), p(1, "H7")),
            row(4, Trump.HEART, p(0, "H3"), p(1, "HA"), p(2, "H8"), p(3, "CJ"), p(4, "DJ")),
            row(5, Trump.HEART, p(1, "D2"), p(2, "DA"), p(3, "D3"), p(4, "D4"), p(0, "D5")));
    return view(
        2,
        0,
        Trump.HEART,
        16,
        own,
        "",
        new CardFriend(Joker.INSTANCE),
        new RevealedFriend(new Seat(2)),
        h,
        List.of());
  }

  private static View lastSide(boolean confirmed) {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "DQ"), p(1, "D6"), p(2, "D7"), p(3, "D8"), p(4, "D9")),
            row(2, Trump.HEART, p(0, "HK"), p(1, "HJ"), p(2, "C8"), p(3, "H10"), p(4, "C9")),
            row(
                3,
                Trump.HEART,
                p(0, "HA"),
                p(1, confirmed ? "C10" : "H2"),
                p(2, "CJ"),
                p(3, "CQ"),
                p(4, "D10")));
    return view(
        3,
        0,
        Trump.HEART,
        16,
        "DK D2 C2 C6 S2 S3 S4",
        "",
        SpecialFriend.NONE,
        NoFriend.INSTANCE,
        h,
        List.of(p(0, "D4"), p(1, "D5"), p(2, "DA")));
  }
}
