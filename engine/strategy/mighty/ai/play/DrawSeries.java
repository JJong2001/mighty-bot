package mighty.ai.play;

import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import mighty.ai.bidding.*;
import mighty.ai.planning.RecoverySequence;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundState;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * 전략 경계 패 전용 표본. 같은 외부 배분을 모든 비교군에 재사용한다.
 */
public final class DrawSeries {

  private static final List<String> CASES = List.of(
      "H SK SQ SJ DA DK DQ D2 HA HK CA",
      "C SK SQ SJ S10 S9 DA D2 HA HK CA",
      "F SK SQ SJ S10 S8 DA D2 HA HK CA",
      "I SK SQ SJ S8 DA DK D2 HA HK CA",
      "J SK SQ S10 S9 S8 DA D2 HA HK CA",
      "K SK SQ SJ S9 S8 DA D2 HA HK CA",
      "CALL SK SQ SJ S10 S9 DA D2 HA HK C3");
  private static final List<Card> BURIED = CardParser.parseList("C4 C5 C6");
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER = PlayOrder.from(
      new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));

  private static List<String> sample(String hand, int seed) {
    var split = hand.split(" ", 2);
    var own = CardParser.parseList(split[1]);
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(own);
    pool.removeAll(BURIED);
    Collections.shuffle(pool, new Random(seed));
    var hands = new HashMap<Seat, List<Card>>();
    Seat actor = SEATS.get(0);
    hands.put(actor, own);
    for (int i = 1; i < 5; i++) {
      hands.put(SEATS.get(i), List.copyOf(pool.subList((i - 1) * 10, i * 10)));
    }
    var rows = new ArrayList<String>();
    var policy = new RulePlayPolicy();
    for (var bid : List.of(new Bid(16, Trump.NO_TRUMP), new Bid(17, Trump.NO_TRUMP),
        new Bid(18, Trump.NO_TRUMP), new Bid(19, Trump.NO_TRUMP), new Bid(19, Trump.SPADE))) {
      for (boolean call : List.of(false, true)) {
        if (call && (!own.contains(Rules.gun(Trump.NO_TRUMP)) || bid.trump() != Trump.NO_TRUMP)) {
          continue;
        }
        var scenario = new PlaySample(split[0], seed, ChipSeries.newGame(), () -> {
          var r = RoundState.start(ORDER, new BiddingResult(actor, bid), hands, BURIED);
          r.takeKitty(actor);
          r.discard(actor, BURIED);
          r.chooseFriend(actor, new CardFriend(call ? Rules.mighty(bid.trump()) : Joker.INSTANCE));
          if (call) {
            r.planOpeningLeads(actor,
                RecoverySequence.callOpening(own, BURIED, bid.trump()).orElseThrow(),
                Optional.of(Rules.gun(bid.trump())));
          }
          return r;
        });
        PairedPlay.Outcome end;
        try {
          end = PairedPlay.run(scenario, policy::chooseForContractTrial);
        } catch (RuntimeException failure) {
          throw new IllegalStateException(split[0] + " " + seed + " " + bid + " call=" + call,
              failure);
        }
        rows.add(String.join("\t", split[0], "" + seed, bid.points() + "-" + bid.trump(),
            call ? "MIGHTY" : "JOKER", end.result().succeeded() ? "1" : "0",
            "" + end.payment().net(actor)));
      }
    }
    return rows;
  }

  public static void main(String[] args) throws Exception {
    int count = Integer.parseInt(args[1]), seed = Integer.parseInt(args[2]);
    if (count <= 0 || seed < 0 || (long) seed + count > Integer.MAX_VALUE) {
      throw new IllegalArgumentException();
    }
    var dir = Files.createDirectories(Path.of(args[0]));
    try (var file = Files.newBufferedWriter(dir.resolve(seed + "-" + count + ".tsv"))) {
      file.write("hand\tseed\tcontract\tfriend\twon\tchips\n");
      for (var hand : CASES) {
        var results = IntStream.range(seed, seed + count).parallel().mapToObj(n -> sample(hand, n))
            .toList();
        for (var batch : results) {
          for (var line : batch) {
            file.write(line + "\n");
          }
        }
        file.flush();
        System.out.println(hand.split(" ")[0]);
      }
    }
  }
}
