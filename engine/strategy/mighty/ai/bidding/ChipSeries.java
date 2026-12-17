package mighty.ai.bidding;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import mighty.ai.evaluation.StrategyReport;
import mighty.application.round.RoundService;
import mighty.game.Seat;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.ChipEvaluation;
import mighty.game.round.RoundSettlement;

/** 기존 재입찰 실험의 대국 경로를 사용하되 첫 입찰은 강제하지 않는다. */
public final class ChipSeries {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();

  public static ChipEvaluation.Table newGame() {
    var balances = new HashMap<Seat, Integer>();
    SEATS.forEach(s -> balances.put(s, 40));
    return new ChipEvaluation.Table(SEATS, balances, 0);
  }

  public static void main(String[] args) throws IOException {
    Path directory = Path.of(args[0]);
    long seed = Long.parseLong(args[1]);
    int rounds = Integer.parseInt(args[2]);
    if (rounds < 1) throw new IllegalArgumentException("최소 한 판이 필요합니다.");
    var random = new Random(seed);
    int game = 1;
    var table = newGame();
    Seat opening = SEATS.get(0);
    try (var report = new StrategyReport(directory);
         var ledger = Files.newBufferedWriter(directory.resolve("ledger.tsv"))) {
      ledger.write("case\tgame\topening\tmisses\tsoftLimit\thardLimit\tpot\tended\tbalances0to4\n");
      for (int n = 0; n < rounds; n++) {
        String id = seed + ":" + n;
        var deck = new ArrayList<>(DeckFactory.create());
        Collections.shuffle(deck, random);
        var auction = OpeningPairReplay.auction(deck, opening, table.balances(), table.pot(),
            null, random.nextLong());
        var round = auction.round();
        try (var scope = ChipEvaluation.bind(auction.table(), round.declarer())) {
          var result = RoundService.strategic().playToEnd(round);
          boolean solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
          var start = auction.table();
          var payment = RoundSettlement.settle(result, solo, start.balances(), start.pot(), random);
          var next = ChipEvaluation.survivingTable(start, payment);
          var balances = new ArrayList<Integer>();
          for (Seat seat : SEATS) {
            int after = start.balances().get(seat) + payment.net(seat);
            balances.add(after);
            report.record(id, "current", seat, result, solo, after - table.balances().get(seat));
          }
          if (balances.stream().mapToInt(Integer::intValue).sum() + payment.potRemaining() != 200)
            throw new IllegalStateException("칩 보존 실패 " + id);
          ledger.write(id + "\t" + game + "\t" + opening.index() + "\t" + auction.misses()
              + "\t" + auction.soft() + "\t" + auction.hard() + "\t" + payment.potRemaining()
              + "\t" + (next == null) + "\t" + balances + "\n");
          ledger.flush();
          opening = ChipEvaluation.nextBidder(result);
          if (next == null) {
            opening = SEATS.get(game % 5);
            game++;
            table = newGame();
          } else {
            table = next;
          }
        }
      }
      report.finish();
    }
  }
}
