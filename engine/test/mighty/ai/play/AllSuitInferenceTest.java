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
  void consumptionIsCompositionEvidenceRatherThanACertainVoid() {
    var v = consumptionView(false, false);
    var f = new PlayFacts(v);
    assertTrue(f.behavior().expensiveFollow(new Seat(2), Suit.CLUB).isPresent());
    assertEquals(
        CardLocationInference.VoidEvidence.NONE,
        f.locations().voidEvidence(new Seat(2), Suit.CLUB));
    assertTrue(f.locations().possibleHolders(card("CK")).contains(new Seat(2)));
    assertTrue(f.locations().possibleHolders(card("C5")).contains(new Seat(2)));
    assertTrue(
        f.locations().behavioralWeight(new Seat(2), card("C5"))
            < f.locations().behavioralWeight(new Seat(2), card("CK")));
  }

  @Test
  void aceBeforeMightyDoesNotSayThereWasNoCheapAlternative() {
    var v = consumptionView(true, false);
    assertTrue(new PlayFacts(v).behavior().expensiveFollow(new Seat(0), Suit.CLUB).isEmpty());
  }

  @Test
  void offSuitPointDiscardDoesNotBecomeForcedFollowEvidence() {
    var v = consumptionView(false, true);
    assertTrue(new PlayFacts(v).behavior().expensiveFollow(new Seat(2), Suit.DIAMOND).isEmpty());
  }

  @Test
  void laterCheapFollowCancelsPointOnlyComposition() {
    var h =
        List.of(
            row(1, Trump.HEART, p(4, "C4"), p(0, "C2"), p(1, "SA"), p(2, "CA"), p(3, "C3")),
            row(2, Trump.HEART, p(1, "C6"), p(2, "C5"), p(3, "C7"), p(4, "C8"), p(0, "C9")));
    var v =
        view(
            0,
            4,
            Trump.HEART,
            16,
            "D2 D3 D4 D5 H2 H3 H4 H5",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    assertTrue(new PlayFacts(v).behavior().expensiveFollow(new Seat(2), Suit.CLUB).isEmpty());
  }

  @Test
  void sameTeamPointSupportDoesNotBecomeForcedConsumption() {
    var h =
        List.of(row(1, Trump.HEART, p(2, "D6"), p(3, "D7"), p(4, "D8"), p(0, "D9"), p(1, "DA")),
            row(2, Trump.HEART, p(1, "SA"), p(2, "SK"), p(3, "S4"), p(4, "S5"), p(0, "S6")));
    var v =
        view(
            1,
            2,
            Trump.HEART,
            16,
            "D2 D3 D4 D5 H2 H3 H4 H5",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    assertTrue(new PlayFacts(v).behavior().expensiveFollow(new Seat(2), Suit.SPADE).isEmpty());
  }

  @Test
  void trumpPossessionAloneDoesNotEstablishRuffLegality() {
    var v = consumptionView(true, false);
    var f = new PlayFacts(v);
    assertTrue(f.locations().countRange(new Seat(2), Suit.HEART).maximum() > 0);
    assertFalse(new TrickContinuation(v, f).credibleRuff(new Seat(2), Suit.CLUB));
  }

  @Test
  void finalOppositionLeadUsesEarlierConsumptionWithoutForcingJokerUse() {
    var h =
        List.of(
            row(1, Trump.HEART, p(0, "C2"), p(1, "SA"), p(2, "CA"), p(3, "C3"), p(4, "C4")),
            row(2, Trump.HEART, p(1, "D2"), p(2, "D3"), p(3, "DA"), p(4, "D4"), p(0, "D5")));
    var v =
        view(
            3,
            0,
            Trump.HEART,
            16,
            "C5 C6 H2 H3 H4 S2 S3 S4",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    var f = new PlayFacts(v);
    var lead = p(3, "C5").action();
    assertTrue(new TrickContinuation(v, f).alliedLeadAfter(lead).isPresent());
    assertEquals(card("C5"), new RulePlayPolicy().choose(v).card());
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

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.EnumSource(Suit.class)
  void consumptionRuleAppliesToEverySuit(Suit suit) {
    Trump trump = suit == Suit.SPADE ? Trump.SPADE : Trump.HEART;
    var ma = Rules.mighty(trump);
    var lead = new mighty.game.action.StandardPlay(new StandardCard(suit, Rank.TWO), false);
    var ace = new StandardCard(suit, Rank.ACE);
    var plays =
        List.of(
            new PublicPlay(new Seat(0), lead),
            new PublicPlay(new Seat(1), new mighty.game.action.StandardPlay(ma, false)),
            new PublicPlay(new Seat(2), new mighty.game.action.StandardPlay(ace, false)),
            new PublicPlay(
                new Seat(3),
                new mighty.game.action.StandardPlay(new StandardCard(suit, Rank.THREE), false)),
            new PublicPlay(
                new Seat(4),
                new mighty.game.action.StandardPlay(new StandardCard(suit, Rank.FOUR), false)));
    var first = suit == Suit.CLUB
        ? row(1, trump, p(0, "DA"), p(1, "D2"), p(2, "D3"), p(3, "D4"), p(4, "D5"))
        : row(1, trump, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "C5"));
    Set<Card> used = new HashSet<>();
    first.cards().forEach(play -> used.add(play.action().card()));
    plays.forEach(play -> used.add(play.action().card()));
    used.add(new StandardCard(suit, Rank.FIVE));
    used.add(new StandardCard(suit, Rank.KING));
    String own =
        mighty.game.deal.DeckFactory.create().stream()
            .filter(c -> !used.contains(c))
            .limit(8)
            .map(Card::toCode)
            .collect(java.util.stream.Collectors.joining(" "));
    var v =
        view(
            1,
            0,
            trump,
            16,
            own,
            "",
            new CardFriend(ma),
            new RevealedFriend(new Seat(1)),
            List.of(first, new PublicTrick(new TrickNumber(2), plays, new Seat(1))),
            List.of());
    var f = new PlayFacts(v);
    assertTrue(f.behavior().expensiveFollow(new Seat(2), suit).isPresent());
    assertTrue(
        f.locations().possibleHolders(new StandardCard(suit, Rank.KING)).contains(new Seat(2)));
  }

  @Test
  void countedVoidDoesNotEraseMightyExceptions() {
    var v = capacityView();
    var f = new PlayFacts(v);
    assertEquals(Set.of(new Seat(4)), f.locations().possibleHolders(card("DA")));
    assertEquals(0, f.locations().countRange(new Seat(4), Suit.DIAMOND).maximum());
  }

  @Test
  void ordinarySettledLastSeatCanProvideTheSameCompositionEvidence() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "CA"), p(1, "C2"), p(2, "C3"), p(3, "C4"), p(4, "CK")));
    var v =
        view(
            0,
            0,
            Trump.HEART,
            16,
            "SA H2 H3 H4 D2 D3 D4 S2 S3",
            "D6 D7 D8",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            h,
            List.of());
    assertTrue(new PlayFacts(v).behavior().expensiveFollow(new Seat(4), Suit.CLUB).isPresent());
  }

  @Test
  void soloOppositionPointSupportIsNotForcedCompositionEvidence() {
    var h =
        List.of(row(1, Trump.HEART, p(0, "C2"), p(1, "CA"), p(2, "C3"), p(3, "C4"), p(4, "CK")));
    var v =
        view(
            1,
            0,
            Trump.HEART,
            16,
            "SA H2 H3 H4 D2 D3 D4 S2 S3",
            "",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            h,
            List.of());
    assertTrue(new PlayFacts(v).behavior().expensiveFollow(new Seat(4), Suit.CLUB).isEmpty());
  }

  @Test
  void friendCanCashLongAceWhenOpponentsCannotRuff() {
    var h =
        List.of(
            row(1, Trump.SPADE, p(0, "HA"), p(1, "SA"), p(2, "H2"), p(3, "H3"), p(4, "H4")),
            row(2, Trump.SPADE, p(1, "S2"), p(2, "D2"), p(3, "D3"), p(4, "D4"), p(0, "SJ")),
            row(3, Trump.SPADE, p(0, "D5"), p(1, "DA"), p(2, "D6"), p(3, "D7"), p(4, "D8")));
    var v =
        view(
            1,
            0,
            Trump.SPADE,
            16,
            "CA C2 C3 C4 C5 D9 D10",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    assertFalse(new TrickContinuation(v, new PlayFacts(v)).enemyRuffPossible(Suit.CLUB));
    assertEquals(card("CA"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void friendAvoidsShortAceWhenAnOpponentIsKnownVoidAndMayHaveTrump() {
    var h =
        List.of(
            row(1, Trump.SPADE, p(0, "HA"), p(1, "SA"), p(2, "H2"), p(3, "H3"), p(4, "H4")),
            row(2, Trump.SPADE, p(1, "S2"), p(2, "S3"), p(3, "D3"), p(4, "D4"), p(0, "SJ")),
            row(3, Trump.SPADE, p(0, "C6"), p(1, "DA"), p(2, "S4"), p(3, "C7"), p(4, "C8")));
    var v =
        view(
            1,
            0,
            Trump.SPADE,
            16,
            "CA D5 D6 D7 D8 D9 D10",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    assertTrue(new TrickContinuation(v, new PlayFacts(v)).enemyRuffRisk(Suit.CLUB));
    assertNotEquals(card("CA"), new RulePlayPolicy().choose(v).card());
  }

  @Test
  void freshDeclarerRequestCanDeliberatelyAcceptKnownRuffRisk() {
    var h =
        List.of(
            row(1, Trump.SPADE, p(0, "HA"), p(1, "SA"), p(2, "JK"), p(3, "H3"), p(4, "H4")),
            row(2, Trump.SPADE, p(1, "S2"), p(2, "S3"), p(3, "D3"), p(4, "D4"), p(0, "SJ")),
            row(3, Trump.SPADE, p(0, "C6"), p(1, "DA"), p(2, "S4"), p(3, "C7"), p(4, "C8")),
            row(4, Trump.SPADE, p(1, "D9"), p(2, "D10"), p(3, "DJ"), p(4, "DQ"), p(0, "SK")),
            row(5, Trump.SPADE, p(0, "C9"), p(1, "CK"), p(2, "D2"), p(3, "C10"), p(4, "CJ")));
    var v =
        view(
            1,
            0,
            Trump.SPADE,
            16,
            "CA D7 D8 D5 D6",
            "",
            new CardFriend(card("SA")),
            new RevealedFriend(new Seat(1)),
            h,
            List.of());
    var f = new PlayFacts(v);
    assertTrue(new TrickContinuation(v, f).enemyRuffRisk(Suit.CLUB));
    assertTrue(mighty.ai.play.friend.FriendReturnSafety.allows(Suit.CLUB, v, f));
    assertEquals(card("CA"), new RulePlayPolicy().choose(v).card());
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

  private static View consumptionView(boolean before, boolean offSuit) {
    var h =
        List.of(
            before
                ? row(1, Trump.HEART, p(0, "CA"), p(1, "SA"), p(2, "C2"), p(3, "C3"), p(4, "C4"))
                : row(
                    1,
                    Trump.HEART,
                    p(0, "C2"),
                    p(1, "SA"),
                    p(2, offSuit ? "DA" : "CA"),
                    p(3, "C3"),
                    p(4, "C4")));
    return view(
        1,
        0,
        Trump.HEART,
        16,
        "D2 D3 D4 D5 H2 H3 H4 H5 H6",
        "",
        new CardFriend(card("SA")),
        new RevealedFriend(new Seat(1)),
        h,
        List.of());
  }
}
