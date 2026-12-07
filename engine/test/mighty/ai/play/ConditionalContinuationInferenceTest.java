package mighty.ai.play;

import static mighty.ai.play.ControlHorizonFixture.*;
import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicTrick;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ConditionalContinuationInferenceTest {
  @Test
  void conditionalFollowAndRuffBothLeaveTheSameThreeTrumps() {
    var v = seventh();
    var f = new PlayFacts(v);
    var conditions =
        Rules.conditionsFor(v.contract().trump(), v.trickNumber(), p(2, "D10").action());
    assertEquals(3, f.locations().countRange(new Seat(0), Suit.HEART).minimum());
    assertEquals(
        3,
        f.locations()
            .afterPlay(new Seat(0), card("D5"), conditions)
            .orElseThrow()
            .get(Suit.HEART)
            .minimum());
    assertEquals(
        3,
        f.locations()
            .afterPlay(new Seat(0), card("HJ"), conditions)
            .orElseThrow()
            .get(Suit.HEART)
            .minimum());
  }

  @Test
  void theSeventhTrickExampleHasALegalFullPrefix() {
    var hands = new ArrayList<List<Card>>();
    for (String hand :
        List.of(
            "DK H2 H7 D3 H9 H8 D5 H3 H5 HJ",
            "D4 HA C5 DA S7 C9 C8 S4 S5 S6",
            "D6 H6 CA DQ SK SA D10 D2 C2 C4",
            "D9 JK C3 D7 H4 C6 C10 CJ CQ CK",
            "D8 C7 DJ S3 S8 SQ S2 S9 S10 SJ"))
      hands.add(new ArrayList<>(mighty.data.CardParser.parseList(hand)));
    var past = new ArrayList<PublicTrick>();
    for (var trick : beforeSeventh()) {
      var current = new ArrayList<mighty.game.trick.PublicPlay>();
      for (var play : trick.cards()) {
        int actor = play.seat().index();
        var owned =
            hands.get(actor).stream()
                .map(Object::toString)
                .collect(java.util.stream.Collectors.joining(" "));
        var v =
            view(
                actor,
                0,
                Trump.HEART,
                15,
                owned,
                actor == 0 ? "H10 HQ HK" : "",
                SpecialFriend.NONE,
                NoFriend.INSTANCE,
                past,
                current);
        assertTrue(
            new PlayFacts(v).legalActions().contains(play.action()),
            "구=" + trick.number() + " 자리=" + actor + " 카드=" + play.action());
        assertTrue(hands.get(actor).remove(play.action().card()));
        current.add(play);
      }
      past.add(trick);
    }
    assertEquals(Set.of(card("D10"), card("D2"), card("C2"), card("C4")), Set.copyOf(hands.get(2)));
  }

  @Test
  void conditionalProjectionsDoNotBecomeObservedFacts() {
    var v = seventh();
    var f = new PlayFacts(v);
    var seat = new Seat(0);
    var before = f.locations().countRange(seat, Suit.DIAMOND);
    var condition =
        Rules.conditionsFor(v.contract().trump(), v.trickNumber(), p(2, "D10").action());
    var projected = f.locations().afterPlay(seat, card("HJ"), condition).orElseThrow();
    assertEquals(0, projected.get(Suit.DIAMOND).maximum());
    assertEquals(before, f.locations().countRange(seat, Suit.DIAMOND));
    assertTrue(f.locations().possibleHolders(card("D5")).contains(seat));
  }

  @Test
  void leadingTraceShowsAlternativeContinuationWindowsAndDoesNotAlterChoice() {
    var v = seventh();
    var traces = new ArrayList<TurnTrace>();
    var choice = new RulePlayPolicy().recommend(v, traces::add);
    assertEquals(choice.action(), new RulePlayPolicy(false).choose(v));
    assertTrue(
        traces.stream()
            .flatMap(t -> t.resources().stream())
            .anyMatch(
                r ->
                    r.action().card().equals(card("D10"))
                        && r.forcedRunAfter().isPresent()
                        && r.forcedRunAfter().get().tricks() == 3));
    assertTrue(
        traces.stream()
            .flatMap(t -> t.resources().stream())
            .anyMatch(r -> r.action().card().equals(card("C2")) && r.forcedRunAfter().isEmpty()));
  }
}
