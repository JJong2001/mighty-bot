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

class JokerOperatingInferenceTest {
  @Test
  void normalNoTrumpHasStrongDeclarerJokerPremiseWithoutRuleExclusion() {
    var v = ntLead("C3 C2 C4 D2 D3 D4 H2 H3 H4");
    var f = new PlayFacts(v);
    assertTrue(f.joker().normalNoTrumpAssumption());
    assertTrue(f.joker().likelyAt(Set.of(new Seat(0))));
    assertTrue(f.locations().possibleHolders(Joker.INSTANCE).contains(new Seat(2)));
    var action = new RulePlayPolicy().choose(v);
    assertTrue(action instanceof StandardPlay p && p.call());
  }

  @Test
  void ownJokerOverridesNormalNoTrumpPremiseAndPreventsCallingIt() {
    var v = ntLead("C3 C2 JK D2 D3 D4 H2 H3 H4");
    var f = new PlayFacts(v);
    assertFalse(f.joker().normalNoTrumpAssumption());
    assertEquals(Map.of(new Seat(1), 1.0), f.joker().relativeWeights());
    assertTrue(JokerCallPlan.call(v, f, f.legalActions()).isEmpty());
  }

  @Test
  void noTrumpFriendDiscardsGunWithoutDeclaringCall() {
    var v =
        view(
            1,
            0,
            Trump.NO_TRUMP,
            16,
            "DA C3 C2 C4 D2 D3 D4 H2 H3 H4",
            "",
            new CardFriend(card("DA")),
            UnrevealedFriend.INSTANCE,
            List.of(),
            List.of(p(0, "SA")));
    var action = new RulePlayPolicy().choose(v);
    assertEquals(card("C3"), action.card());
    assertTrue(action instanceof StandardPlay a && !a.call());
  }

  @Test
  void threeValuableMissedCapturesPointFromFriendTowardDeclarer() {
    var v = missed(true);
    var f = new PlayFacts(v);
    assertTrue(f.joker().likelyAt(Set.of(new Seat(0))), f.joker().relativeWeights().toString());
    for (int i = 1; i <= 3; i++) assertTrue(f.behavior().jokerAbsenceStrength(new Seat(i)) > 0);
    assertTrue(f.locations().possibleHolders(Joker.INSTANCE).contains(new Seat(1)));
  }

  @Test
  void mightyStillPossibleBehindWeakensAbsenceEvidence() {
    var safe = new PlayFacts(missed(true));
    var risky = new PlayFacts(missed(false));
    assertTrue(
        safe.behavior().jokerAbsenceStrength(new Seat(2))
            > risky.behavior().jokerAbsenceStrength(new Seat(2)));
    assertTrue(!risky.behavior().jokerOpportunities().isEmpty());
    assertTrue(
        risky.behavior().jokerOpportunities().stream()
            .allMatch(PublicBehaviorInference.JokerOpportunity::mightyRiskBehind));
  }

  @Test
  void declarerWithoutJokerNarrowsSameMissesTowardFriend() {
    var h = new ArrayList<>(missed(true).context().history());
    h.add(row(2, Trump.HEART, p(0, "HA"), p(1, "D10"), p(2, "HJ"), p(3, "H2"), p(4, "H3")));
    var v =
        view(
            0,
            0,
            Trump.HEART,
            16,
            "HK HQ H4 H5 C2 C3 D2 D3",
            "S9 S10 SJ",
            new CardFriend(card("S5")),
            new RevealedFriend(new Seat(4)),
            h,
            List.of());
    assertTrue(new PlayFacts(v).joker().likelyAt(Set.of(new Seat(4))));
  }

  @Test
  void publicMissedEvidenceDoesNotReadObserversPrivateJoker() {
    var a = missed(true);
    var b =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "JK C3 C4 D2 D3 D4 S6 S7 S8",
            "",
            a.friendSelection(),
            a.context().friendStatus(),
            a.context().history(),
            a.trick());
    assertEquals(
        new PlayFacts(a).behavior().jokerOpportunities(),
        new PlayFacts(b).behavior().jokerOpportunities());
    assertEquals(Map.of(new Seat(4), 1.0), new PlayFacts(b).joker().relativeWeights());
  }

  @Test
  void suitedCallCanEstablishLongTrumpDefense() {
    var v = suitedLead("HK HQ HJ H2 C3 C2 C4 D6");
    var f = new PlayFacts(v);
    var call = JokerCallPlan.legalCall(v, f.legalActions()).orElseThrow();
    assertTrue(JokerCallPlan.outlook(v, f, call).establishesDefense());
    assertTrue(new RulePlayPolicy().choose(v) instanceof StandardPlay p && p.call());
  }

  @Test
  void uncertainSuitedCallDoesNotReplaceUsefulSideLeadWithoutDefense() {
    var v = suitedLead("CA C3 C2 H2 H3 D6 D7 S6");
    var f = new PlayFacts(v);
    var call = JokerCallPlan.legalCall(v, f.legalActions()).orElseThrow();
    assertFalse(JokerCallPlan.outlook(v, f, call).establishesDefense());
    assertTrue(JokerCallPlan.call(v, f, f.legalActions()).isEmpty());
    assertFalse(new RulePlayPolicy().choose(v) instanceof StandardPlay p && p.call());
  }

  @Test
  void unresolvedSuitedTargetDoesNotForceACallWithoutATrumpPlan() {
    var trump = Trump.CLUB;
    var v =
        view(
            1,
            0,
            trump,
            16,
            "D10 S3 HQ D8 D6 H3 D3 H6",
            "",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            List.of(
                row(1, trump, p(0, "H4"), p(1, "H10"), p(2, "H2"), p(3, "HA"), p(4, "H8")),
                row(2, trump, p(3, "C8"), p(4, "C10"), p(0, "C2"), p(1, "CQ"), p(2, "C5"))),
            List.of());
    var f = new PlayFacts(v);
    assertEquals(JokerBelief.CallTarget.UNRESOLVED, f.joker().oppositionCallTarget());
    var call = JokerCallPlan.legalCall(v, f.legalActions()).orElseThrow();
    assertFalse(JokerCallPlan.outlook(v, f, call).establishesDefense());
    assertTrue(JokerCallPlan.call(v, f, f.legalActions()).isEmpty());
    assertEquals(card("D3"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void designatedJokerIdentifiesTheTargetTeamWithoutIdentifyingTheSeat() {
    var own = "C3 C2 C4 D6 D7 D8 H2 H3";
    var sample = suitedLead(own);
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            own,
            "",
            new CardFriend(Joker.INSTANCE),
            UnrevealedFriend.INSTANCE,
            sample.context().history(),
            List.of());
    var f = new PlayFacts(v);
    assertTrue(f.locations().possibleHolders(Joker.INSTANCE).size() > 1);
    assertEquals(
        JokerBelief.CallTarget.DECLARER_TEAM_BY_LOCATION, f.joker().oppositionCallTarget());
    assertTrue(JokerCallPlan.call(v, f, f.legalActions()).isPresent());
  }

  @Test
  void callCanKeepAPointTrumpUsefulForRuffingWithoutAGuaranteedDefense() {
    var trump = Trump.SPADE;
    var v =
        view(
            3,
            4,
            trump,
            15,
            "S10 CQ D3 C3 C9 D2",
            "",
            new CardFriend(card("DA")),
            UnrevealedFriend.INSTANCE,
            List.of(
                row(1, trump, p(4, "HA"), p(0, "H2"), p(1, "H5"), p(2, "HJ"), p(3, "H3")),
                row(2, trump, p(4, "S2"), p(0, "SQ"), p(1, "S4"), p(2, "SK"), p(3, "S8")),
                row(3, trump, p(2, "D5"), p(3, "D8"), p(4, "D4"), p(0, "D10"), p(1, "DQ")),
                row(4, trump, p(1, "H6"), p(2, "H9"), p(3, "SJ"), p(4, "HK"), p(0, "H4"))),
            List.of());
    var f = new PlayFacts(v);
    assertEquals(JokerBelief.CallTarget.UNRESOLVED, f.joker().oppositionCallTarget());
    var call = JokerCallPlan.legalCall(v, f.legalActions()).orElseThrow();
    assertFalse(JokerCallPlan.outlook(v, f, call).establishesDefense());
    assertEquals(call, new RulePlayPolicy().choose(v));
  }

  @Test
  void supportedAlliedJokerIsNotCalledAway() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5")),
            row(2, Trump.HEART, p(0, "H2"), p(1, "HA"), p(2, "HJ"), p(3, "H10"), p(4, "H3")),
            row(3, Trump.HEART, p(1, "D2"), p(2, "DA"), p(3, "DJ"), p(4, "DQ"), p(0, "D3")));
    var v =
        view(
            2,
            0,
            Trump.HEART,
            16,
            "C3 CA C2 H4 H5 S6 S7",
            "",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            h,
            List.of());
    var f = new PlayFacts(v);
    assertTrue(f.joker().likelyHeldByOpposition());
    assertTrue(JokerCallPlan.call(v, f, f.legalActions()).isEmpty());
  }

  @Test
  void fewerSupportedPointsProduceWeakerAbsenceEvidence() {
    var safe = missed(true);
    var prefix = List.of(p(0, "HA"), p(1, "D9"), p(2, "HJ"), p(3, "H2"));
    var lower =
        view(
            4,
            0,
            Trump.HEART,
            16,
            "C2 C3 C4 D2 D3 D4 S6 S7 S8",
            "",
            safe.friendSelection(),
            safe.context().friendStatus(),
            safe.context().history(),
            prefix);
    assertTrue(
        new PlayFacts(safe).behavior().jokerAbsenceStrength(new Seat(2))
            > new PlayFacts(lower).behavior().jokerAbsenceStrength(new Seat(2)));
  }

  @Test
  void lastSeatNoLongerFacesAHiddenMightyBehind() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "D2"), p(1, "D5"), p(2, "D6"), p(3, "D7"), p(4, "DA")),
            row(2, Trump.HEART, p(4, "H2"), p(0, "HA"), p(1, "D10"), p(2, "HJ"), p(3, "H3")));
    var v =
        view(
            0,
            0,
            Trump.HEART,
            16,
            "C2 C3 D3 D4 S2 S3 H4 H5",
            "C6 C7 C8",
            new CardFriend(card("DA")),
            new RevealedFriend(new Seat(4)),
            h,
            List.of());
    var evidence = new PlayFacts(v).behavior().jokerOpportunities();
    assertTrue(evidence.stream().anyMatch(o -> o.actor().equals(new Seat(2))));
    assertTrue(
        evidence.stream()
            .filter(o -> o.actor().equals(new Seat(2)))
            .allMatch(PublicBehaviorInference.JokerOpportunity::mightyRiskBehind));
    assertTrue(
        evidence.stream().anyMatch(o -> o.actor().equals(new Seat(3)) && !o.mightyRiskBehind()));
  }

  @Test
  void jokerFriendDesignationOverridesNormalNoTrumpPremise() {
    var old = ntLead("C3 C2 C4 D2 D3 D4 H2 H3 H4");
    var v =
        view(
            1,
            0,
            Trump.NO_TRUMP,
            16,
            "C3 C2 C4 D2 D3 D4 H2 H3 H4",
            "",
            new CardFriend(Joker.INSTANCE),
            UnrevealedFriend.INSTANCE,
            old.context().history(),
            List.of());
    var f = new PlayFacts(v);
    assertFalse(f.joker().normalNoTrumpAssumption());
    assertFalse(f.locations().possibleHolders(Joker.INSTANCE).contains(new Seat(0)));
    assertTrue(new RulePlayPolicy().choose(v) instanceof StandardPlay p && p.call());
  }

  @Test
  void playedJokerAndDeclarerPrivateBurialOverrideOperatingPremise() {
    var h =
        List.of(row(1, Trump.NO_TRUMP, p(0, "SA"), p(1, "JK"), p(2, "S2"), p(3, "S3"), p(4, "S4")));
    var v =
        view(
            1,
            0,
            Trump.NO_TRUMP,
            16,
            "C3 C2 C4 D2 D3 D4 H2 H3 H4",
            "",
            new CardFriend(card("S4")),
            new RevealedFriend(new Seat(4)),
            h,
            List.of(p(0, "HA")));
    assertFalse(new PlayFacts(v).joker().normalNoTrumpAssumption());
    assertTrue(new PlayFacts(v).joker().relativeWeights().isEmpty());
    var buried =
        view(
            0,
            0,
            Trump.NO_TRUMP,
            16,
            "SA C3 C2 C4 D2 D3 D4 H2 H3 H4",
            "JK C6 C7",
            new CardFriend(card("DA")),
            UnrevealedFriend.INSTANCE,
            List.of(),
            List.of());
    assertTrue(new PlayFacts(buried).joker().relativeWeights().isEmpty());
  }

  @Test
  void strongNoTrumpPremiseAllowsFriendlyGunDiscardOnOrdinaryTop() {
    var v =
        view(
            1,
            0,
            Trump.NO_TRUMP,
            16,
            "SA C3 C2 C4 D2 D3 D4 D5 D6 D7",
            "",
            new CardFriend(card("SA")),
            UnrevealedFriend.INSTANCE,
            List.of(),
            List.of(p(0, "HA")));
    var action = new RulePlayPolicy().choose(v);
    assertEquals(card("C3"), action.card());
    assertTrue(action instanceof StandardPlay p && !p.call());
  }

  private static View ntLead(String own) {
    var h =
        List.of(row(1, Trump.NO_TRUMP, p(0, "S2"), p(1, "SK"), p(2, "S3"), p(3, "S4"), p(4, "S5")));
    return view(
        1,
        0,
        Trump.NO_TRUMP,
        16,
        own,
        "",
        new CardFriend(card("S5")),
        new RevealedFriend(new Seat(4)),
        h,
        List.of());
  }

  private static View suitedLead(String own) {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5")),
            row(2, Trump.HEART, p(0, "D2"), p(1, "DA"), p(2, "D3"), p(3, "D4"), p(4, "D5")));
    return view(
        1,
        0,
        Trump.HEART,
        16,
        own,
        "",
        new CardFriend(card("S5")),
        new RevealedFriend(new Seat(4)),
        h,
        List.of());
  }

  private static View missed(boolean mightySpent) {
    var h =
        List.of(
            mightySpent
                ? row(1, Trump.HEART, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5"))
                : row(1, Trump.HEART, p(0, "DA"), p(1, "D5"), p(2, "D6"), p(3, "D7"), p(4, "D8")));
    return view(
        4,
        0,
        Trump.HEART,
        16,
        "C2 C3 C4 D2 D3 D4 S6 S7 S8",
        "",
        new CardFriend(card(mightySpent ? "S5" : "D8")),
        new RevealedFriend(new Seat(4)),
        h,
        List.of(p(0, "HA"), p(1, "D10"), p(2, "HJ"), p(3, "H2")));
  }
}
