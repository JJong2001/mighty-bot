package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.friend.NoFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.LegalActionContext;
import mighty.game.rule.LegalActions;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** 조커콜의 실제 응답으로만 보유 후보를 줄이고 기존 전략에 전달하는지 확인합니다. */
class JokerCallInferenceTest {
  @ParameterizedTest
  @EnumSource(Trump.class)
  void completedCallKeepsOnlyLeaderAndMightyResponder(Trump trump) {
    var history = List.of(opening(trump), calledTrick(trump, true));
    var current = List.of(p(3, "H8"));
    var v =
        view(
            4,
            1,
            trump,
            16,
            ownCards(8, history, current),
            "",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            history,
            current);
    var facts = new PlayFacts(v);
    assertEquals(
        Set.of(new Seat(2), new Seat(3)), facts.locations().possibleHolders(Joker.INSTANCE));
    assertEquals(Set.of(new Seat(2), new Seat(3)), facts.joker().relativeWeights().keySet());
  }

  @ParameterizedTest
  @EnumSource(Trump.class)
  void currentCallDoesNotExcludeMightyResponderOrSeatStillWaiting(Trump trump) {
    var history = List.of(opening(trump));
    var current = calledTrick(trump, true).cards().subList(0, 3);
    var v =
        view(
            0,
            1,
            trump,
            16,
            ownCards(9, history, current),
            "",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            history,
            current);
    var holders = new PlayFacts(v).locations().possibleHolders(Joker.INSTANCE);
    assertEquals(Set.of(new Seat(1), new Seat(2), new Seat(3)), holders);
    assertTrue(holders.contains(new Seat(1)), "아직 응답하지 않은 자리는 남깁니다.");
    assertTrue(holders.contains(new Seat(3)), "마이티 응답은 조커 동시 보유를 배제하지 않습니다.");
  }

  @ParameterizedTest
  @EnumSource(Trump.class)
  void ordinaryGunLeadDoesNotForceAnyResponse(Trump trump) {
    var history = List.of(opening(trump), calledTrick(trump, false));
    var current = List.of(p(3, "H8"));
    var v =
        view(
            4,
            1,
            trump,
            16,
            ownCards(8, history, current),
            "",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            history,
            current);
    assertEquals(
        Set.of(new Seat(0), new Seat(1), new Seat(2), new Seat(3)),
        new PlayFacts(v).locations().possibleHolders(Joker.INSTANCE));
  }

  @Test
  void actualCallKeepsWaitingSeatAndMightyResponderInThePlan() {
    var trump = Trump.NO_TRUMP;
    var history = List.of(opening(trump));
    var current = calledTrick(trump, true).cards().subList(0, 3);
    var v = view(0, 2, trump, 16, ownCards(9, history, current), "",
        new CardFriend(Rules.mighty(trump)), new mighty.game.friend.RevealedFriend(new Seat(3)),
        history, current);
    var facts = new PlayFacts(v);
    assertFalse(facts.joker().normalNoTrumpAssumption());
    assertTrue(facts.locations().suggestedHolders(Joker.INSTANCE).isEmpty());
    assertEquals(Set.of(new Seat(1), new Seat(2), new Seat(3)), facts.joker().relativeWeights().keySet());
  }

  @Test
  void callerWithoutJokerCanIdentifyOnlyMightyResponder() {
    var trump = Trump.HEART;
    var history = List.of(opening(trump), calledTrick(trump, true));
    var current = List.of(p(3, "H8"), p(4, "H9"), p(0, "H10"), p(1, "HJ"));
    var v =
        view(
            2,
            1,
            trump,
            16,
            ownCards(8, history, current),
            "",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            history,
            current);
    var facts = new PlayFacts(v);
    assertFalse(v.hand().contains(Joker.INSTANCE));
    assertEquals(Set.of(new Seat(3)), facts.locations().possibleHolders(Joker.INSTANCE));
    assertEquals(Set.of(new Seat(3)), facts.joker().relativeWeights().keySet());
    assertTrue(facts.joker().likelyAt(Set.of(new Seat(3))));
  }

  @Test
  void ownJokerRemainsKnownBeforeForcedResponse() {
    var trump = Trump.HEART;
    var history = List.of(opening(trump));
    var current = calledTrick(trump, true).cards().subList(0, 3);
    String own = ownCards(8, history, current) + " JK";
    var v = view(0, 1, trump, 16, own, "", SpecialFriend.NONE, NoFriend.INSTANCE, history, current);
    var facts = new PlayFacts(v);
    assertEquals(Set.of(v.self()), facts.locations().possibleHolders(Joker.INSTANCE));
    assertTrue(!facts.legalActions().isEmpty());
    assertTrue(facts.legalActions().stream().allMatch(a -> a.card() instanceof Joker));
  }

  @ParameterizedTest
  @EnumSource(Trump.class)
  void mightyResponseRemainsLegalWithJokerInSameHand(Trump trump) {
    var lead = List.of(calledTrick(trump, true).cards().get(0));
    var hand = List.<Card>of(Joker.INSTANCE, Rules.mighty(trump), card("H7"));
    var legal =
        LegalActions.legalActions(new LegalActionContext(hand, trump, new TrickNumber(2), lead));
    assertEquals(
        Set.of(Joker.INSTANCE, Rules.mighty(trump)),
        legal.stream().map(Action::card).collect(java.util.stream.Collectors.toSet()));
  }

  @Test
  void playedJokerIsNotAssignedToAnyRemainingHand() {
    var trump = Trump.HEART;
    var first = opening(trump);
    var call = row(2, trump, call(2, trump, true), p(3, "JK"), p(4, "C4"), p(0, "C5"), p(1, "C6"));
    var history = List.of(first, call);
    var current = List.of(p(1, "H8"));
    var v =
        view(
            2,
            1,
            trump,
            16,
            ownCards(8, history, current),
            "",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            history,
            current);
    var facts = new PlayFacts(v);
    assertTrue(facts.locations().possibleHolders(Joker.INSTANCE).isEmpty());
    assertTrue(facts.joker().relativeWeights().isEmpty());
  }

  @Test
  void callEvidenceStopsAddingFourthPointToDeclarerWinner() {
    var v = supportView(true);
    var facts = new PlayFacts(v);
    var point =
        facts.legalActions().stream()
            .filter(a -> a.card().equals(card("C10")))
            .findFirst()
            .orElseThrow();
    var action = new RulePlayPolicy().choose(v);
    assertEquals(Role.FRIEND, v.role());
    assertEquals(3, facts.trickPoints());
    assertTrue(facts.behavior().missedJokerCaptures().isEmpty());
    assertEquals(
        Set.of(new Seat(2), new Seat(3)), facts.locations().possibleHolders(Joker.INSTANCE));
    assertTrue(facts.joker().likelyHeldByOpposition());
    assertFalse(PointExposurePlan.allows(v, facts, point));
    assertTrue(facts.legalActions().contains(action));
    assertEquals(0, action.card().points(), "추론을 점수 지원에 실제로 반영합니다.");
    assertEquals(card("D5"), action.card());
    assertFalse(facts.winningActions().contains(action));
  }

  @Test
  void sameCardsWithoutCallDoNotNarrowJokerOwnership() {
    var v = supportView(false);
    var facts = new PlayFacts(v);
    assertEquals(
        Set.of(new Seat(0), new Seat(2), new Seat(3), new Seat(4)),
        facts.locations().possibleHolders(Joker.INSTANCE));
    assertFalse(facts.joker().likelyHeldByOpposition());
  }

  @ParameterizedTest
  @CsvSource({"true,OWN_SIDE", "false,UNRESOLVED"})
  void existingPlanAfterUsesCallConstraints(boolean called, BoardInference.LeadProspect expected) {
    var trump = Trump.NO_TRUMP;
    var history = List.of(opening(trump), calledTrick(trump, called));
    var v =
        view(
            4,
            1,
            trump,
            16,
            "HK HQ HJ H10 H6 D2 D3 D4",
            "",
            SpecialFriend.NONE,
            NoFriend.INSTANCE,
            history,
            List.of(p(3, "H8")));
    var facts = new PlayFacts(v);
    var action =
        facts.legalActions().stream()
            .filter(a -> a.card().equals(card("HK")))
            .findFirst()
            .orElseThrow();
    assertEquals(expected, facts.board().planAfter(v, action).leadProspect());
  }

  private static View supportView(boolean called) {
    var trump = Trump.SPADE;
    var history =
        List.of(
            row(1, trump, p(0, "DK"), p(1, "D2"), p(2, "S2"), p(3, "D3"), p(4, "D4")),
            row(2, trump, call(2, trump, called), p(3, "DA"), p(4, "C4"), p(0, "C5"), p(1, "C6")));
    return view(
        1,
        0,
        trump,
        16,
        "CA C10 C7 C8 C9 D5 D6 S3",
        "",
        new CardFriend(card("CA")),
        UnrevealedFriend.INSTANCE,
        history,
        List.of(p(3, "HK"), p(4, "HQ"), p(0, "HA")));
  }

  private static PublicTrick opening(Trump trump) {
    String suit = trump == Trump.HEART ? "D" : "H";
    return row(
        1,
        trump,
        p(1, suit + "2"),
        p(2, suit + "A"),
        p(3, suit + "3"),
        p(4, suit + "4"),
        p(0, suit + "5"));
  }

  private static PublicPlay call(int seat, Trump trump, boolean called) {
    return new PublicPlay(new Seat(seat), new StandardPlay(Rules.gun(trump), called));
  }

  private static PublicTrick calledTrick(Trump trump, boolean called) {
    String suit = trump == Trump.CLUB ? "S" : "C";
    return row(
        2,
        trump,
        call(2, trump, called),
        new PublicPlay(new Seat(3), new StandardPlay(Rules.mighty(trump), false)),
        p(4, suit + "4"),
        p(0, suit + "5"),
        p(1, suit + "6"));
  }

  /** 자기 손패만 구성합니다. 다른 자리의 실제 패나 주공의 묻은 카드는 만들지 않습니다. */
  private static String ownCards(int size, List<PublicTrick> history, List<PublicPlay> current) {
    var unavailable = new HashSet<Card>();
    history.forEach(t -> t.cards().forEach(p -> unavailable.add(p.action().card())));
    current.forEach(p -> unavailable.add(p.action().card()));
    unavailable.add(Joker.INSTANCE);
    return DeckFactory.create().stream()
        .filter(c -> !unavailable.contains(c))
        .limit(size)
        .map(Card::toCode)
        .collect(java.util.stream.Collectors.joining(" "));
  }
}
