package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BiddingResult;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendSelection;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.game.round.RoundState;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Trump;

/** Historical deal reconstruction and fixed public-prefix replay for intent and strategy checks. */
public class PlayPolicyCharacterizationTest {

  private static final String RESOURCE = "/play-policy-0.15.41.tsv";
  private static final String STRATEGY_DELTAS = "/play-policy-operating-suit-deltas.tsv";
  private static final String SUPPORT_DELTAS = "/play-policy-support-flow-deltas.tsv";
  private static final String DESCENDING_DELTAS = "/play-policy-friend-descending-deltas.tsv";
  private static final String SUPPORT_ORDER_DELTAS = "/play-policy-support-order-deltas.tsv";
  private static final String MIGHTY_SUPPORT_DELTAS = "/play-policy-mighty-support-deltas.tsv";
  private static final String RECOVERY_DELTAS = "/play-policy-joint-special-recovery-deltas.tsv";
  private static final String APPROVED_ACTION_DELTAS = "/play-policy-approved-action-deltas.tsv";

  static record Scenario(Trump trump, int friend, boolean sixSeats, int seed) {

    String id() {
      return trump + ":friend=" + friend + ":six=" + sixSeats + ":seed=" + seed;
    }

    RoundState preparedRound() {
      var seats = IntStream.range(0, sixSeats ? 6 : 5).mapToObj(Seat::new).toList();
      var active = new HashSet<>(seats);
      if (sixSeats) {
        active.remove(new Seat(2));
      }
      var order =
          PlayOrder.from(
              new TableLayout(sixSeats ? GameMode.SIX_PLAYER : GameMode.FIVE_PLAYER, seats),
              active);
      List<Card> deck = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck, new Random(seed));
      var hands = new HashMap<Seat, List<Card>>();
      for (int index = 0; index < 5; index++) {
        hands.put(order.seats().get(index), List.copyOf(deck.subList(index * 10, index * 10 + 10)));
      }
      var kitty = List.copyOf(deck.subList(50, 53));
      var declarer = order.seats().get(seed % 5);
      var round =
          RoundState.start(order, new BiddingResult(declarer, new Bid(15, trump)), hands, kitty);
      // 준비 정책이 기루를 변경하지 않도록 고정 배분의 바닥만 다시 묻습니다.
      round.takeKitty(declarer);
      round.discard(declarer, kitty);
      FriendSelection selection =
          switch (friend) {
            case 0 -> new CardFriend(Rules.mighty(trump));
            case 1 -> new CardFriend(Joker.INSTANCE);
            case 2 -> SpecialFriend.FIRST_TRICK;
            default -> SpecialFriend.NONE;
          };
      round.chooseFriend(declarer, selection);
      return round;
    }

    View viewAtTurn(int targetTurn) {
      var round = preparedRound();
      List<String> baseline;
      try {
        baseline = baselineTraces();
      } catch (Exception failure) {
        throw new IllegalStateException("의도 검사에 사용할 기존 공개 진행을 읽을 수 없습니다.", failure);
      }
      String[] recorded =
          baseline.stream()
              .filter(line -> line.startsWith(id() + "\t"))
              .findFirst()
              .orElseThrow()
              .split("\t")[1]
              .split("\\|");
      for (int turn = 1; turn < targetTurn; turn++) {
        var view = round.currentView();
        // 앞 차례의 새 정책 때문에 검사할 손패 자체가 달라지지 않도록 입력을 고정합니다.
        String[] entry = recorded[turn - 1].split(":", 2);
        assertEquals(view.self().index(), Integer.parseInt(entry[0]));
        round.play(new PublicPlay(view.self(), recordedAction(entry[1])));
      }
      return round.currentView();
    }

  }

  private static List<String> baselineTraces() throws Exception {
    var expected = new ArrayList<>(readFixture(RESOURCE));
    for (String resource :
        List.of(
            STRATEGY_DELTAS,
            SUPPORT_DELTAS,
            DESCENDING_DELTAS,
            SUPPORT_ORDER_DELTAS,
            MIGHTY_SUPPORT_DELTAS,
            RECOVERY_DELTAS,
            APPROVED_ACTION_DELTAS)) {
      applyActionDeltas(expected, resource);
    }
    return expected;
  }

  private static List<String> readFixture(String resource) throws Exception {
    var input = PlayPolicyCharacterizationTest.class.getResourceAsStream(resource);
    assertNotNull(input, "전략 변경 검토 기준이 필요합니다: " + resource);
    try (var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
      return reader.lines().toList();
    }
  }

  private static int traceIndex(List<String> traces, String id) {
    return IntStream.range(0, traces.size())
        .filter(i -> traces.get(i).startsWith(id + "\t"))
        .findFirst()
        .orElseThrow();
  }

  private static void applyActionDeltas(List<String> traces, String resource) throws Exception {
    var ids = new HashSet<String>();
    for (String line : readFixture(resource)) {
      String[] fields = line.split("\t");
      assertEquals(4, fields.length, "행동 기준은 배분·행동·이유·정산을 포함합니다.");
      org.junit.jupiter.api.Assertions.assertTrue(ids.add(fields[0]), "중복 행동 기준: " + fields[0]);
      traces.set(traceIndex(traces, fields[0]), line);
    }
  }

  private static mighty.game.action.Action recordedAction(String text) {
    if (text.startsWith("StandardPlay[")) {
      String code = text.substring(text.indexOf("card=") + 5, text.indexOf(','));
      return mighty.data.ActionConverter.decode(code + (text.contains("call=true") ? ":CALL" : ""));
    }
    if (text.startsWith("JokerLead[")) {
      String suit = text.substring(text.indexOf('=') + 1, text.length() - 1);
      return new mighty.game.action.JokerLead(mighty.model.Suit.valueOf(suit));
    }
    if (text.equals("JokerFollow[]")) {
      return new mighty.game.action.JokerFollow();
    }
    throw new IllegalArgumentException("지원하지 않는 회귀 행동입니다: " + text);
  }
}
