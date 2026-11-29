package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.IntStream;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.data.ActionConverter;
import mighty.data.CardParser;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.rule.Rules;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.Test;

class AllySupportComparisonTest {

  @TestFactory
  List<DynamicTest> observedTurns() throws Exception {
    try (var reader =
        new BufferedReader(
            new InputStreamReader(
                Objects.requireNonNull(
                    getClass().getResourceAsStream("/ally-support-observations.tsv")),
                StandardCharsets.UTF_8))) {
      return reader
          .lines()
          .map(line -> line.split("\t"))
          .map(
              row ->
                  DynamicTest.dynamicTest(
                      "자연 입찰 " + row[0],
                      () ->
                          assertEquals(
                              row[9],
                              new RulePlayPolicy()
                                  .recommend(observation(row))
                                  .action()
                                  .card()
                                  .toCode())))
          .toList();
    }
  }

  private static String[] fixture(String seed) throws Exception {
    try (var reader =
        new BufferedReader(
            new InputStreamReader(
                Objects.requireNonNull(
                    AllySupportComparisonTest.class.getResourceAsStream(
                        "/ally-support-observations.tsv")),
                StandardCharsets.UTF_8))) {
      return reader
          .lines()
          .map(line -> line.split("\t"))
          .filter(row -> row[0].equals(seed))
          .findFirst()
          .orElseThrow();
    }
  }

  @Test
  void friendStillRuffsWhenOpponentWouldTakePoints() throws Exception {
    var row = fixture("12");
    row[8] = "4:H2 0:HA 1:H3 2:HQ";
    assertEquals("C5", new RulePlayPolicy().choose(observation(row)).card().toCode());
  }

  @Test
  void sideAceDoesNotGuaranteeItsOwnPointAgainstOutstandingTrump() throws Exception {
    var row = fixture("366");
    row[7] = row[7].replace("HQ", "CA");
    var view = observation(row);
    var facts = new PlayFacts(view);
    assertEquals(0, facts.board().planAfter(view, ActionConverter.decode("S9")).securedLater());
    assertEquals("CA", new RulePlayPolicy().choose(view).card().toCode());
  }

  @Test
  void winningTrumpCountsOnceAndFutureCaptureIsOnlyAnOpportunity() throws Exception {
    var view = observation(fixture("366"));
    var board = new PlayFacts(view).board();
    var spent = board.planAfter(view, ActionConverter.decode("HQ"));
    var kept = board.planAfter(view, ActionConverter.decode("S9"));
    assertEquals(
        List.of(2, 3, 0), List.of(spent.captured(), spent.securedNow(), spent.securedLater()));
    assertEquals(
        List.of(2, 2, 1), List.of(kept.captured(), kept.securedNow(), kept.securedLater()));
    assertEquals(List.of(CardParser.parse("H10")), kept.possibleFutureCaptures());
  }

  // 행동자 손패와 그 시점까지 공개된 카드에서만 각 구의 승자와 현재 선을 복원합니다.
  private static View observation(String[] row) {
    Bid bid = parseBid(row[1]);
    var auction =
        Arrays.stream(row[10].split(" "))
            .map(
                token -> {
                  String[] entry = token.split("=");
                  BiddingAction action =
                      entry[1].equals("PASS") ? BidPass.INSTANCE : new BidOffer(parseBid(entry[1]));
                  return new PublicBid(new Seat(Integer.parseInt(entry[0])), action);
                })
            .toList();
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var history = new ArrayList<PublicTrick>();
    var table = new ArrayList<PublicPlay>();
    for (String token : row[8].split(" ")) {
      String[] parts = token.split(":", 2);
      table.add(
          new PublicPlay(new Seat(Integer.parseInt(parts[0])), ActionConverter.decode(parts[1])));
      if (table.size() == 5) {
        var number = new TrickNumber(history.size() + 1);
        var winner = Rules.currentWinner(bid.trump(), number, table).orElseThrow().seat();
        history.add(new PublicTrick(number, List.copyOf(table), winner));
        table.clear();
      }
    }
    var status =
        row[6].equals("-")
            ? UnrevealedFriend.INSTANCE
            : new RevealedFriend(new Seat(Integer.parseInt(row[6])));
    FriendSelection friend =
        row[5].equals("FIRST_TRICK")
            ? SpecialFriend.FIRST_TRICK
            : new CardFriend(CardParser.parse(row[5]));
    var hand = CardParser.parseList(row[7]);
    return new View(
        new Seat(Integer.parseInt(row[3])),
        new NonDeclarerInfo(hand),
        Role.valueOf(row[4]),
        bid,
        friend,
        new Context(
            order, new Seat(Integer.parseInt(row[2])), status, history, List.of(bid), auction),
        table);
  }

  private static Bid parseBid(String value) {
    String[] parts = value.split(":");
    return new Bid(Integer.parseInt(parts[0]), Trump.valueOf(parts[1]));
  }
}
