package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BiddingResult;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.NonDeclarerInfo;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class HighNoTrumpJokerReturnTest {
  private static final Seat DECLARER = new Seat(0);
  private static final Seat FRIEND = new Seat(1);
  private static final Trump NT = Trump.NO_TRUMP;
  private static final CardFriend JOKER_FRIEND = new CardFriend(Joker.INSTANCE);
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @ParameterizedTest
  @ValueSource(strings = {"SK", "SQ", "SJ"})
  void readsTheOpeningBeforeTheLowJokerCall(String opening) {
    var history = List.of(
        row(1, NT, p(0, opening), p(1, "S2"), p(2, "S4"), p(3, "S5"), p(4, "S7")),
        row(2, NT, p(0, "D5"), p(1, "JK"), p(2, "D6"), p(3, "D7"), p(4, "D8")));
    var view = withPriorContract(view(1, 0, NT, 16, "S3 S6 S8 S9 S10 H4 H5 C4", "",
        JOKER_FRIEND, new RevealedFriend(FRIEND), history, List.of()), new Bid(16, Trump.CLUB));
    assertEquals(opening.equals("SK"), FriendSupportIntent.spentOpeningSuit(view).isPresent());
    if (opening.equals("SK")) {
      for (var action : List.of(policy.choose(view), policy.chooseForContractTrial(view))) {
        assertTrue(((StandardCard) action.card()).suit() != Suit.SPADE);
      }
    }
  }

  @ParameterizedTest
  @CsvSource({"16,17", "17,18", "18,19", "16,19"})
  void returnsTheLowRequestWithoutSeeingTheSpadeHonors(int prior, int points) {
    assertEquals(Suit.DIAMOND, fixedReturn(prior, points, Trump.SPADE, "S3 S6 S8 D4 D8 H4 H5 C3"));
  }

  @ParameterizedTest
  @ValueSource(ints = {17, 18, 19})
  void returnsTheAnnouncedNonMightySuit(int points) {
    assertEquals(Suit.HEART,
        fixedReturn(points - 1, points, Trump.HEART, "S3 S6 S8 D4 D8 H4 H5 C3"));
  }

  @ParameterizedTest
  @ValueSource(ints = {17, 18, 19})
  void keepsTheOrdinaryFallbackWhenTheRequestedSuitIsAbsent(int points) {
    assertEquals(Suit.SPADE,
        fixedReturn(points - 1, points, Trump.SPADE, "S3 S6 S8 H8 C5 H4 H5 C3"));
  }

  @ParameterizedTest
  @ValueSource(ints = {17, 18, 19})
  void cashesTheSpadeHonorsBeforeCallingJokerInDiamonds(int points) {
    var round = deal(Trump.SPADE, points, "SQ");
    for (String expected : List.of("CA", "SK", "SQ", "D2")) {
      assertEquals(DECLARER, round.currentSeat().orElseThrow());
      var opening = policy.recommend(round.currentView());
      assertEquals(card(expected), opening.action().card(), opening.reason());
      round.play(new PublicPlay(DECLARER, opening.action()));
      for (int follower = 0; follower < 4; follower++) {
        var view = round.currentView();
        if (expected.equals("D2") && view.self().equals(FRIEND)) {
          assertEquals(Joker.INSTANCE, policy.choose(view).card());
        }
        round.play(new PublicPlay(view.self(), policy.choose(view)));
      }
      if (!expected.equals("D2")) {
        assertEquals(DECLARER, round.history().get(round.history().size() - 1).winner());
      }
    }
    assertTrue(round.history().stream().flatMap(trick -> trick.cards().stream())
        .noneMatch(play -> play.action().card().equals(card("SA"))));
    assertEquals(FRIEND, round.currentSeat().orElseThrow());
    assertEquals(Suit.DIAMOND, ((StandardCard) policy.choose(round.currentView()).card()).suit());
  }

  @Test
  void keepsTheExistingEarlyCallWithoutTheSpadeConversion() {
    assertEarlyDiamondCall(deal(Trump.HEART, 17, "SQ"));
  }

  @Test
  void keepsTheEarlyCallWhenTheSecondSpadeHonorIsNotATop() {
    assertEarlyDiamondCall(deal(Trump.SPADE, 17, "SJ"));
  }

  private void assertEarlyDiamondCall(RoundState round) {
    for (int turn = 0; turn < 5; turn++) {
      var view = round.currentView();
      round.play(new PublicPlay(view.self(), policy.choose(view)));
    }
    assertEquals(card("D2"), policy.choose(round.currentView()).card());
  }

  private Suit fixedReturn(int prior, int points, Trump announced, String hand) {
    var history = List.of(
        row(1, NT, p(0, "CA"), p(1, "C6"), p(2, "C7"), p(3, "C8"), p(4, "C9")),
        row(2, NT, p(0, "D2"), p(1, "JK"), p(2, "D7"), p(3, "DJ"), p(4, "DQ")));
    var view = withPriorContract(
        view(1, 0, NT, points, hand, "", JOKER_FRIEND, new RevealedFriend(FRIEND), history, List.of()),
        new Bid(prior, announced));
    assertTrue(view.privateInfo() instanceof NonDeclarerInfo);
    return ((StandardCard) policy.choose(view).card()).suit();
  }

  private static RoundState deal(Trump announced, int points, String secondHonor) {
    List<Card> declarer = CardParser.parseList("SA SK " + secondHonor + " DA D6 D5 D2 HA H7 CA");
    List<Card> friend = CardParser.parseList("JK S3 S6 S8 D4 D8 H4 H5 C3 C6");
    List<Card> buried = CardParser.parseList("C2 H2 D3");
    var rest = new ArrayList<>(DeckFactory.create());
    rest.removeAll(declarer);
    rest.removeAll(friend);
    rest.removeAll(buried);
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var hands = new LinkedHashMap<Seat, List<Card>>();
    hands.put(DECLARER, declarer);
    hands.put(FRIEND, friend);
    for (int seat = 2; seat < 5; seat++) {
      int from = (seat - 2) * 10;
      hands.put(seats.get(seat), rest.subList(from, from + 10));
    }
    var round = RoundState.start(
        order, new BiddingResult(DECLARER, new Bid(points - 1, announced)), hands, buried);
    round.reviseContract(DECLARER, new Bid(points, NT));
    round.takeKitty(DECLARER);
    round.discard(DECLARER, buried);
    round.chooseFriend(DECLARER, JOKER_FRIEND);
    return round;
  }
}
