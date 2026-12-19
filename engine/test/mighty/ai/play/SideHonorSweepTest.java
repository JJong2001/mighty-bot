package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.card;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import mighty.data.ActionConverter;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class SideHonorSweepTest {
  private static final String[] SEPARATED_HISTORY = {
    "SA S2 H3 S3 H4",
    "HA HK H5 H6 H7",
    "HQ H8 H9 H10 HJ",
    "JK:D D4 D5 S4 C2",
    "DA D6 D7 S5 C4",
    "CA D8 C5 S6 C6"
  };
  private static final String[] SEPARATED_HANDS = {
    "D3 D9 DQ H2", "DJ S7 S8 S9", "DK C7 C8 C9", "S10 SJ SQ SK", "C10 CJ CQ CK"
  };
  private static final String SEPARATED_KITTY = "D2 D10 C3";

  @Test
  void leadsMiddleWhenPublicCardsRequireTwoSeparateFollowers() {
    var view = round(0, SEPARATED_HISTORY, SEPARATED_HANDS, SEPARATED_KITTY).currentView();
    var locations = new PlayFacts(view).locations();
    assertEquals(Set.of(new Seat(1), new Seat(2)), locations.possibleHolders(card("DK")));
    assertEquals(3, locations.countRange(new Seat(1), Suit.SPADE).minimum());
    assertEquals(3, locations.countRange(new Seat(2), Suit.CLUB).minimum());
    assertChoice("D9", view);
  }

  @Test
  void identifiesMiddleAndHigherRanksFromTheHand() {
    var history =
        Arrays.stream(SEPARATED_HISTORY).map(SideHonorSweepTest::shiftRanks).toArray(String[]::new);
    var hands =
        Arrays.stream(SEPARATED_HANDS).map(SideHonorSweepTest::shiftRanks).toArray(String[]::new);
    assertChoice("D8", round(0, history, hands, shiftRanks(SEPARATED_KITTY)).currentView());
  }

  @Test
  void usesPlayOrderAcrossSeatWraparound() {
    var view = round(4, SEPARATED_HISTORY, SEPARATED_HANDS, SEPARATED_KITTY).currentView();
    var facts = new PlayFacts(view);
    assertEquals(List.of(new Seat(0), new Seat(1), new Seat(2), new Seat(3)), facts.remainingSeats());
    assertChoice("D9", view);
  }

  @Test
  void keepsLowWhenEitherSplitOrSameSeatIsConsistentWithTheObservation() {
    String[] history = {
      "CA C2 C4 C5 C6",
      "HA HK H3 H5 H6",
      "HQ H4 H7 H8 H9",
      "JK:D DA D4 H10 D5",
      "SA S2 S3 HJ S5",
      "CK C8 C9 CJ D6"
    };
    String[] common = {"D3 D9 DQ H2", "DJ D2 S4 S8", "DK D7 S9 S10", "C3 C7 C10 CQ", "D8 SJ SQ SK"};
    var same = common.clone();
    same[1] = "DJ D2 S4 DK";
    same[2] = "S8 D7 S9 S10";
    var splitView = round(0, history, common, "D10 S6 S7").currentView();
    var sameView = round(0, history, same, "D10 S6 S7").currentView();
    assertEquals(splitView.privateInfo(), sameView.privateInfo());
    assertEquals(splitView.context().history(), sameView.context().history());
    assertEquals(splitView.context().playOrder().seats(), sameView.context().playOrder().seats());
    assertChoice("D3", splitView);
    assertChoice("D3", sameView);
  }

  @Test
  void keepsExistingPlayWhenAnOpponentHasARuffPath() {
    var history = SEPARATED_HISTORY.clone();
    history[0] = "SA S2 H3 S3 C10";
    var hands = SEPARATED_HANDS.clone();
    hands[4] = "H4 CJ CQ CK";
    var view = round(0, history, hands, SEPARATED_KITTY).currentView();
    var facts = new PlayFacts(view);
    assertTrue(facts.cards().trumps().enemiesMayHold(facts));
    assertTrue(facts.cards().isVoid(new Seat(4), Suit.DIAMOND));
    assertChoice("D3", view);
  }

  @Test
  void keepsMiddleForALaterTrickWhenAResidualRankCanBeatTheLowCard() {
    var history = SEPARATED_HISTORY.clone();
    history[5] = "CA S7 C5 S6 C6";
    var hands = SEPARATED_HANDS.clone();
    hands[1] = "DJ D8 S8 S9";
    var view = round(0, history, hands, SEPARATED_KITTY).currentView();
    var facts = new PlayFacts(view);
    assertTrue(facts.cards().outsideCards(Suit.DIAMOND).contains(card("D8")));
    assertFalse(facts.cards().trumps().enemiesMayHold(facts));
    assertChoice("D3", view);
  }

  @Test
  void holdsLastTrumpAndDiscardsWithoutFeedingPoints() {
    var history = SEPARATED_HISTORY.clone();
    history[5] = "C7 D8 CK S6 C6";
    var hands = SEPARATED_HANDS.clone();
    hands[2] = "DK CA C8 C9";
    hands[4] = "C10 CJ CQ C5";
    var round = round(0, history, hands, SEPARATED_KITTY);
    round.play(play(2, "C8"));
    round.play(play(3, "S10"));
    round.play(play(4, "C5"));
    var view = round.currentView();
    assertEquals(new Seat(0), view.self());
    assertEquals(List.of(new Seat(1)), new PlayFacts(view).remainingSeats());
    var policy = new RulePlayPolicy();
    var chosen = policy.choose(view);
    assertTrue(new PlayFacts(view).legalActions().contains(chosen));
    assertTrue(List.of(card("D3"), card("D9")).contains(chosen.card()),
        () -> {
          var traces = new java.util.ArrayList<TurnTrace>();
          policy.recommend(view, traces::add);
          return "Hold the last trump against the live diamond attack without donating DQ; got "
              + chosen + "; trace=" + traces.get(0);
        });
  }

  private static void assertChoice(String expected, View view) {
    assertEquals(expected, ActionConverter.encode(new RulePlayPolicy().choose(view)));
  }

  private static String shiftRanks(String cards) {
    var alternatives =
        Map.of("D3", "D2", "D2", "D3", "D9", "D8", "D8", "D9", "DQ", "DJ", "DJ", "D10",
            "D10", "DK", "DK", "DQ");
    return Arrays.stream(cards.split(" "))
        .map(c -> alternatives.getOrDefault(c, c))
        .collect(Collectors.joining(" "));
  }

  private static RoundState round(int declarer, String[] history, String[] remaining, String kitty) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var hands = new LinkedHashMap<Seat, List<Card>>();
    var plays = new ArrayList<PublicPlay>();
    for (int seat = 0; seat < seats.size(); seat++) {
      hands.put(
          new Seat((declarer + seat) % seats.size()),
          new ArrayList<>(CardParser.parseList(remaining[seat])));
    }
    for (String trick : history) {
      String[] actions = trick.split(" ");
      for (int seat = 0; seat < seats.size(); seat++) {
        var play = play((declarer + seat) % seats.size(), actions[seat]);
        hands.get(play.seat()).add(play.action().card());
        plays.add(play);
      }
    }
    var actor = new Seat(declarer);
    var buried = CardParser.parseList(kitty);
    var round =
        RoundState.start(order, new BiddingResult(actor, new Bid(16, Trump.HEART)), hands, buried);
    round.takeKitty(actor);
    round.discard(actor, buried);
    round.chooseFriend(actor, SpecialFriend.NONE);
    plays.forEach(round::play);
    return round;
  }

  private static PublicPlay play(int seat, String action) {
    return new PublicPlay(new Seat(seat), ActionConverter.decode(action));
  }
}
