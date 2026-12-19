package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.card;
import static mighty.ai.play.PlayTestFixture.p;
import static mighty.ai.play.PlayTestFixture.row;
import static mighty.ai.play.PlayTestFixture.view;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import mighty.data.ActionConverter;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.TrickNumber;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingAction;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendStatus;
import mighty.game.friend.NoFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.NonDeclarerInfo;
import mighty.game.observation.PrivateInfo;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class MainSuitMightyRecoveryTest {

  @Test
  void winsWithOrdinaryOrJokerWhileKeepingMightyForRecovery() {
    var view = clubFriendReturn("CQ", "CJ", "D2");
    assertFalse(new PlayFacts(view).declarerSuits().assess(Suit.CLUB).operating());
    var facts = new PlayFacts(view);
    var chosen = new RulePlayPolicy().choose(view);
    assertTrue(facts.winningActions().contains(chosen));
    assertTrue(Set.of(card("CK"), card("JK")).contains(chosen.card()));
  }

  @Test
  void keepsMightyWhenTheLongestSuitWouldStillBeBlocked() {
    var view = clubFriendReturn("C9", "C2", "DQ");
    assertFalse(new PlayFacts(view).declarerSuits().assess(Suit.CLUB).operating());
    assertEquals(card("CK"), new RulePlayPolicy().choose(view).card());
  }

  private static View clubFriendReturn(String secondCard, String thirdCard, String fourthCard) {
    var trump = Trump.NO_TRUMP;
    return view(
        0, 0, trump, 15, "S6 S7 SA DA C3 C6 C7 CK JK", "D6 HJ HQ",
        new CardFriend(card("CA")), new RevealedFriend(new Seat(1)),
        List.of(row(1, trump, p(0, "C4"), p(1, "CA"), p(2, "C5"), p(3, "C10"), p(4, "D3"))),
        List.of(p(1, "C8"), p(2, secondCard), p(3, thirdCard), p(4, fourthCard)));
  }

  @TestFactory
  List<DynamicTest> observedTurns() throws Exception {
    return observedRows().stream()
        .map(row -> DynamicTest.dynamicTest(row[0], () -> {
          var chosen = new RulePlayPolicy().choose(observation(row));
          assertEquals(row[1], ActionConverter.encode(chosen));
        }))
        .toList();
  }

  @Test
  void estimatesTheBlockerWithoutUsingAnotherPlayersHand() throws Exception {
    var view = observed("63/4/4");
    var board = new PlayFacts(view).board();
    var regular = board.planAfter(view, ActionConverter.decode("HA"), Suit.HEART)
        .mainSuitMightyOutlook().orElseThrow();
    var mighty = board.planAfter(view, ActionConverter.decode("SA"), Suit.HEART)
        .mainSuitMightyOutlook().orElseThrow();
    assertEquals("SA", regular.recovery().toCode());
    assertEquals("HA", mighty.recovery().toCode());
    assertEquals(CardParser.parseList("HQ HJ"), mighty.promotable());
    assertEquals(13.0 / 19, mighty.opposingBlockerShare(), 1e-12);
    assertTrue(mighty.clearsOnExtraRound() > mighty.survivesExtraRound());
    assertTrue(mighty.expectedPromotionPoints() > regular.expectedPromotionPoints());
  }

  @Test
  void moreUnseenClubsCanMakeTheTrumpSuitProjectionNegative() throws Exception {
    var view = observed("112/2/2");
    var mighty = new PlayFacts(view).board().planAfter(view, ActionConverter.decode("SA"), Suit.CLUB)
        .mainSuitMightyOutlook().orElseThrow();
    assertTrue(mighty.opposingBlockerShare() > 0);
    assertTrue(mighty.clearsOnExtraRound() < mighty.survivesExtraRound());
    assertTrue(mighty.expectedPromotionPoints() < 0);
  }

  private View observed(String label) throws Exception {
    return observedRows().stream().filter(row -> row[0].equals(label))
        .map(MainSuitMightyRecoveryTest::observation).findFirst().orElseThrow();
  }

  private List<String[]> observedRows() throws Exception {
    try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(
        getClass().getResourceAsStream("/p-main-suit-mighty.tsv")), StandardCharsets.UTF_8))) {
      return reader.lines().map(line -> line.split("\t", -1)).toList();
    }
  }

  // 손패는 행동자 몫만 복원하고 주공에게만 자기 버림을 전달합니다.
  private static View observation(String[] row) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    Bid contract = bid(row[4]);
    var role = Role.valueOf(row[3]);
    var hand = CardParser.parseList(row[8]);
    PrivateInfo info = role == Role.DECLARER ? new DeclarerInfo(hand, CardParser.parseList(row[9]))
        : new NonDeclarerInfo(hand);
    var friend = row[6].startsWith("CardFriend")
        ? new CardFriend(CardParser.parse(row[6].substring(16, row[6].length() - 1)))
        : SpecialFriend.valueOf(row[6]);
    FriendStatus status = row[7].startsWith("Revealed")
        ? new RevealedFriend(seat(row[7].replaceAll("[^0-9]", "")))
        : friend == SpecialFriend.NONE ? NoFriend.INSTANCE : UnrevealedFriend.INSTANCE;
    var history = new ArrayList<PublicTrick>();
    var past = plays(row[12]);
    for (int i = 0; i < past.size(); i += 5) {
      var number = new TrickNumber(i / 5 + 1);
      var cards = past.subList(i, i + 5);
      var winner = Rules.currentWinner(contract.trump(), number, cards).orElseThrow().seat();
      history.add(new PublicTrick(number, cards, winner));
    }
    var context = new Context(order, seat(row[5]), status, history,
        tokens(row[11]).map(MainSuitMightyRecoveryTest::bid).toList(),
        tokens(row[10]).map(MainSuitMightyRecoveryTest::publicBid).toList());
    return new View(seat(row[2]), info, role, contract, friend, context, plays(row[13]));
  }

  private static List<PublicPlay> plays(String text) {
    return tokens(text).map(token -> {
      var entry = token.split("=", 2);
      return new PublicPlay(seat(entry[0]), ActionConverter.decode(entry[1]));
    }).toList();
  }

  private static PublicBid publicBid(String token) {
    var entry = token.split("=", 2);
    BiddingAction action = entry[1].equals("PASS") ? BidPass.INSTANCE : new BidOffer(bid(entry[1]));
    return new PublicBid(seat(entry[0]), action);
  }

  private static Stream<String> tokens(String text) {
    return text.isBlank() ? Stream.empty() : Arrays.stream(text.split(" "));
  }

  private static Seat seat(String text) {
    return new Seat(Integer.parseInt(text));
  }

  private static Bid bid(String text) {
    var values = text.split(":");
    return new Bid(Integer.parseInt(values[0]), Trump.valueOf(values[1]));
  }
}
