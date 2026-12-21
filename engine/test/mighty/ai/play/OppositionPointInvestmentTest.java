package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
import mighty.model.Trump;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class OppositionPointInvestmentTest {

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
  void investsAndPreservesDefenseInTheSameTrick() throws Exception {
    var rows = observedRows();
    var fourth = observation(rowNamed(rows, "10/6/4"));
    var fifth = observation(rowNamed(rows, "10/6/5"));
    var policy = new RulePlayPolicy();
    var fourthAction = policy.choose(fourth);
    assertEquals("D10", ActionConverter.encode(fourthAction));

    // 네 번째 자리의 수정된 수를 공개하고, 다섯 번째 자리의 자기 패만 전달합니다.
    var updatedTrick = new ArrayList<>(fifth.trick().subList(0, 3));
    updatedTrick.add(new PublicPlay(fourth.self(), fourthAction));
    var updated = new View(
        fifth.self(), fifth.privateInfo(), fifth.role(), fifth.contract(), fifth.friendSelection(),
        fifth.context(), updatedTrick);
    assertEquals("H2", ActionConverter.encode(policy.choose(updated)));
  }

  @Test
  void lowLeadPressureCannotReintroduceACardFilteredForMightyCapture() {
    // Public fifth trick from a contract trial while replaying deal 19409727.
    var view = observation(new String[] {
        "low-lead-mighty-filter", "SA", "3", "OPPOSITION", "20:NO_TRUMP", "0",
        "CardFriend[card=JK]", "RevealedFriend[seat=Seat[index=4]]",
        "H8 C5 S4 SA SJ S10", "",
        "0=15:NO_TRUMP 1=16:HEART 2=PASS 3=PASS 4=PASS 0=16:NO_TRUMP 1=PASS",
        "16:NO_TRUMP 20:NO_TRUMP 20:DIAMOND 20:NO_TRUMP",
        "0=SK 1=S8 2=S2 3=S6 4=S5 0=D2 1=D7 2=D5 3=C2 4=JK "
            + "4=D9 0=D10 1=DJ 2=D4 3=CQ 1=H4 2=HJ 3=H2 4=D3 0=HA",
        "0=S9 1=S7 2=H5"
    });
    var policy = new RulePlayPolicy();
    assertEquals("SA", ActionConverter.encode(policy.chooseForContractTrial(view)));
    assertEquals("SA", ActionConverter.encode(policy.choose(view)));
  }



  private List<String[]> observedRows() throws Exception {
    try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(
        getClass().getResourceAsStream("/af-point-investment.tsv")), StandardCharsets.UTF_8))) {
      return reader.lines().map(line -> line.split("\t", -1)).toList();
    }
  }

  private static String[] rowNamed(List<String[]> rows, String name) {
    return rows.stream().filter(row -> row[0].equals(name)).findFirst().orElseThrow();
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
        tokens(row[11]).map(OppositionPointInvestmentTest::bid).toList(),
        tokens(row[10]).map(OppositionPointInvestmentTest::publicBid).toList());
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
