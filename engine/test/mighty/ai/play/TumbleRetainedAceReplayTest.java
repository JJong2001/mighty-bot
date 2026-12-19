package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.IntStream;
import java.util.function.Consumer;
import mighty.game.friend.FriendSelection;

import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.StandardPlay;
import mighty.game.action.Action;
import mighty.game.bidding.*;

import mighty.game.round.RoundState;
import mighty.game.round.RoundSettlement;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 전략의 정답을 고정하지 않고, 조커 뒤에도 사이드 A가 남는 반례를 재현합니다. */
class TumbleRetainedAceReplayTest {
  @ParameterizedTest
  @ValueSource(ints = {6, 7})
  void comparesDefenderRepliesWithoutAssumingClubReturn(int trick) {
    var prefix = preparePrefix(round -> advanceAfterWaterLead(round, trick));
    var reference = prefix.replay();
    var observation = reference.currentView();
    assertEquals(trick + 1, observation.trickNumber().value());
    assertEquals(Role.OPPOSITION, observation.role());
    var legal = new PlayFacts(observation).legalActions();
    for (Action reply : legal) {
      var round = prefix.replay();
      assertEquals(reference.history(), round.history());
      assertEquals(observation.hand(), round.currentView().hand());
      // 야당 본인이 아는 손패에서 합법 응수만 고릅니다. 주공에게는 전달하지 않습니다.
      round.play(new PublicPlay(observation.self(), reply));
      var policy = new RulePlayPolicy();
      int actions = trick * 5 + 1;
      while (round.phase() == GamePhase.PLAY) {
        var view = round.currentView();
        var action = policy.choose(view);
        assertTrue(new PlayFacts(view).legalActions().contains(action));
        round.play(new PublicPlay(view.self(), action));
        assertTrue(++actions <= 50);
      }
      assertEquals(50, actions);
      var result = round.result().orElseThrow();
      System.out.println(
          "COUNTER trick="
              + trick
              + " seat="
              + observation.self().index()
              + " reply="
              + reply
              + " points="
              + result.teamPoints()
              + " nominal="
              + RoundSettlement.nominal(result, false).get(result.declarer()));
      round.history().stream().skip(trick).forEach(t -> System.out.println("REPLY " + t));
    }
  }

  private static void advanceAfterWaterLead(RoundState round, int trick) {
    advanceBeforeLead(round, trick);
    round.play(
        new PublicPlay(
            round.currentView().self(),
            new StandardPlay((StandardCard) CardParser.parse("S4"), false)));
    List.of("SJ", "S2", "S3", "S10").forEach(code ->
        round.play(new PublicPlay(round.currentView().self(), action(code))));
  }

  @ParameterizedTest
  @ValueSource(ints = {6, 7})
  void comparesLegalLeadsBeforeSpendingJoker(int trick) {
    var prefix = preparePrefix(round -> advanceBeforeLead(round, trick));
    var reference = prefix.replay();
    var observation = reference.currentView();
    var legal = new PlayFacts(observation).legalActions();
    var usual = new RulePlayPolicy().recommend(observation);
    System.out.println(
        "BEFORE "
            + trick
            + " hand="
            + observation.hand()
            + " friend="
            + observation.context().friendStatus()
            + " usual="
            + usual);
    reference.history().forEach(t -> System.out.println("PUBLIC " + t));
    for (Action candidate : legal) {
      var round = prefix.replay();
      assertEquals(reference.history(), round.history());
      assertEquals(observation.hand(), round.currentView().hand());
      assertEquals(legal, new PlayFacts(round.currentView()).legalActions());
      // 후보는 자기 관측에서 열거하고 상대 손패는 정책에 전달하지 않습니다.
      round.play(new PublicPlay(observation.self(), candidate));
      var policy = new RulePlayPolicy();
      int actions = (trick - 1) * 5 + 1;
      while (round.phase() == GamePhase.PLAY) {
        var view = round.currentView();
        var action = policy.choose(view);
        assertTrue(new PlayFacts(view).legalActions().contains(action));
        round.play(new PublicPlay(view.self(), action));
        assertTrue(++actions <= 50);
      }
      assertEquals(50, actions);
      var result = round.result().orElseThrow();
      var balances = new HashMap<Seat, Integer>();
      result.captured().keySet().forEach(s -> balances.put(s, 40));
      var collection = RoundSettlement.collect(result, false, balances);
      System.out.println(
          "PAIRED trick="
              + trick
              + " candidate="
              + candidate
              + " baseline="
              + candidate.equals(usual.action())
              + " points="
              + result.teamPoints()
              + " success="
              + result.succeeded()
              + " nominal="
              + RoundSettlement.nominal(result, false).get(result.declarer())
              + " collection40="
              + collection);
      round.history().stream().skip(trick - 1).forEach(t -> System.out.println("AFTER " + t));
    }
  }

  private static void advanceBeforeLead(RoundState round, int trick) {
    // Each row is an authored sequence, not a prediction about how today's policy opens.
    for (var trickActions : PREFIX.subList(0, trick - 1)) {
      for (String code : trickActions.split(" ")) {
        round.play(new PublicPlay(round.currentView().self(), action(code)));
      }
    }
    assertEquals(round.declarer(), round.currentView().self());
  }

  private static Action action(String code) {
    return mighty.data.ActionConverter.decode(code);
  }

  private static final List<String> PREFIX = List.of(
      "SK S9 S8 S7 S6", "D3 DA D4 D5 D8", "D2 C8 C9 C10 D6",
      "DQ D9 H8 H10 HQ", "DK D10 H9 HJ HK", "JK:H H4 H5 H6 HA", "C6 C2 C3 C4 C5");

  private record Deal(PlayOrder order, Map<Seat, List<Card>> hands, List<Card> kitty) {
    RoundState start() {
      return RoundState.start(order,
          new BiddingResult(new Seat(0), new Bid(15, Trump.NO_TRUMP)), hands, kitty);
    }
  }

  private record Prefix(Deal deal, List<Card> discards, FriendSelection friend, List<PublicPlay> plays) {
    RoundState replay() {
      var round = deal.start();
      round.takeKitty(round.declarer());
      round.discard(round.declarer(), discards);
      round.chooseFriend(round.declarer(), friend);
      plays.forEach(round::play);
      return round;
    }
  }

  private static Prefix preparePrefix(Consumer<RoundState> advance) {
    var deal = fixedDeal();
    var round = deal.start();
    var actor = round.declarer();
    round.takeKitty(actor);
    var discards = deal.kitty();
    round.discard(actor, discards);
    var friend = new mighty.game.friend.CardFriend(CardParser.parse("HQ"));
    round.chooseFriend(actor, friend);
    advance.accept(round);
    var plays = new ArrayList<PublicPlay>();
    round.history().forEach(trick -> plays.addAll(trick.cards()));
    plays.addAll(round.currentTrick());
    var prefix = new Prefix(deal, List.copyOf(discards), friend, List.copyOf(plays));
    var replay = prefix.replay();
    assertEquals(round.history(), replay.history());
    assertEquals(round.currentView(), replay.currentView());
    return prefix;
  }

  private static Deal fixedDeal() {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    List<String> dealt = List.of(
        "SK D3 D6 DQ DK JK C6 S4 SA CK",
        "S9 DA D2 D9 D10 H4 C2 SJ CA DJ",
        "S8 D4 C8 H8 H9 H5 C3 S2 C7 CJ",
        "S7 D5 C9 H10 HJ H6 C4 S3 S5 SQ",
        "S6 D8 C10 HQ HK HA C5 S10 H7 CQ");
    var hands = new HashMap<Seat, List<Card>>();
    for (int seat = 0; seat < seats.size(); seat++) {
      hands.put(seats.get(seat), CardParser.parseList(dealt.get(seat)));
    }
    return new Deal(order, Map.copyOf(hands), CardParser.parseList("H2 H3 D7"));
  }

  @Test
  void comparesThreeLegalContinuationsAfterTheSamePublicPrefix() {
    var prefix = preparePrefix(round -> advanceBeforeLead(round, 8));
    var reference = prefix.replay();
    var observation = reference.currentView();
    assertEquals(Set.copyOf(CardParser.parseList("S4 SA CK")), Set.copyOf(observation.hand()));
    var facts = new PlayFacts(observation);
    assertFalse(facts.cards().publicHistory().cards().contains(CardParser.parse("CA")));
    assertFalse(facts.isSuitTop(CardParser.parse("CK")));

    for (String continuation : List.of("S4", "CK", "SA")) {
      var round = prefix.replay();
      assertEquals(reference.history(), round.history());
      assertEquals(observation, round.currentView());
      assertTrue(facts.legalActions().contains(action(continuation)));
      round.play(new PublicPlay(observation.self(), action(continuation)));
      var policy = new RulePlayPolicy();
      int actions = 36;
      while (round.phase() == GamePhase.PLAY) {
        var view = round.currentView();
        var next = policy.choose(view);
        assertTrue(new PlayFacts(view).legalActions().contains(next));
        round.play(new PublicPlay(view.self(), next));
        assertTrue(++actions <= 50);
      }
      assertEquals(50, actions);
      var outcome = round.result().orElseThrow();
      System.out.println("RETAINED-ACE branch=" + continuation + " points=" + outcome.teamPoints()
          + " nominal=" + RoundSettlement.nominal(outcome, false).get(outcome.declarer()));
    }
  }
}
