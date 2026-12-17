package mighty.ai.play;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import mighty.ai.bidding.ChipSeries;
import mighty.ai.bidding.PlaySample;
import mighty.game.round.ChipEvaluation;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import mighty.ai.evaluation.PairedSettlementComparison;
import mighty.ai.evaluation.StrategyReport;
import mighty.ai.play.PlayPolicyCharacterizationTest.Scenario;
import mighty.game.Seat;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.RoundResult;
import mighty.game.round.RoundSettlement;
import mighty.model.Trump;
import mighty.simulation.RoundReplay;

/**
 * 같은 원본에서 다섯 자리를 한 번씩 교체한다. 좌석별 관측은 독립 표본이 아니다.
 */
public final class PairedPlay {

  private static final int FRIEND_MODES = 4;

  static PlaySample fixed(int seed, int index) {
    var trumps = Trump.values();
    int block = trumps.length * FRIEND_MODES;
    // 한 묶음에서 모든 조합을 한 번씩 다루고 다음 묶음에서는 주공 자리를 바꾼다.
    var trump = trumps[(index % block % trumps.length + index / block) % trumps.length];
    var scenario = new Scenario(trump, index % FRIEND_MODES, false, seed + index);
    return new PlaySample(scenario.id(), scenario.seed(), ChipSeries.newGame(),
        scenario::preparedRound);
  }

  record Outcome(RoundResult result, RoundSettlement.Actual payment) {

  }

  static Outcome run(PlaySample scenario, Seat focus, PlayPolicy policy) {
    var others = new RulePlayPolicy();
    return run(scenario, view -> (view.self().equals(focus) ? policy : others).choose(view));
  }

  static Outcome run(PlaySample scenario, PlayPolicy policy) {
    var round = scenario.start().get();
    RoundResult result;
    try (var scope = ChipEvaluation.bind(scenario.table(), round.declarer())) {
      result = RoundReplay.run(round,
          policy::choose, java.util.Map.of()).result();
    }
    var pay = RoundSettlement.settle(result,
        round.friendSelection().orElseThrow() == SpecialFriend.NONE,
        scenario.table().balances(), scenario.table().pot(), new Random(scenario.seed()));
    return new Outcome(result, pay);
  }

  public static void main(String[] args) throws Exception {
    Path directory = Path.of(args[0]);
    int seed = Integer.parseInt(args[1]);
    int count = Integer.parseInt(args[2]);
    if (seed < 0 || count < 1 || (long) seed + count > Integer.MAX_VALUE) {
      throw new IllegalArgumentException("시드는 0 이상, 배분 수는 1 이상이어야 합니다.");
    }
    List<Double> before = new ArrayList<>(), after = new ArrayList<>();
    String reference = args[3].isBlank() ? "basic" : "previous";
    Files.createDirectories(directory);
    Files.deleteIfExists(directory.resolve("gain.txt"));
    String source = args[3].isBlank() ? "BaselinePlayPolicy"
        : Path.of(args[3]).getFileName() + " SHA256=" + HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(args[3]))));
    try (var loader = new ComparisonPolicy(args[3]);
        var report = new StrategyReport(directory);
        var pairs = Files.newBufferedWriter(directory.resolve("pairs.tsv"))) {
      pairs.write("case\tseat\tbeforeRole\tafterRole\tbeforeChips\tafterChips\tdelta\n");
      for (int i = 0; i < count; i++) {
        var scenario =
            Boolean.parseBoolean(args[4]) ? PlaySample.auction(seed + i) : fixed(seed, i);
        var prepared = scenario.start().get();
        var seats = prepared.currentView().context().playOrder().seats();
        boolean solo = prepared.friendSelection().orElseThrow() == SpecialFriend.NONE;
        // 모든 자리가 현재 정책인 판은 한 번만 재생한다.
        var now = run(scenario, seats.get(0), new RulePlayPolicy());
        int oldSum = 0, newSum = 0;
        for (var seat : seats) {
          var old = run(scenario, seat, loader.create());
          int newNet = now.payment().net(seat);
          int oldNet = old.payment().net(seat);
          oldSum += oldNet;
          newSum += newNet;
          report.record(scenario.id(), reference, seat, old.result(), solo, oldNet);
          report.record(scenario.id(), "current", seat, now.result(), solo, newNet);
          pairs.write(String.join("\t", scenario.id(), "" + seat.index(),
              StrategyReport.role(old.result(), seat).name(),
              StrategyReport.role(now.result(), seat).name(), "" + oldNet,
              "" + newNet, "" + (newNet - oldNet)) + "\n");
        }
        before.add((double) oldSum / seats.size());
        after.add((double) newSum / seats.size());
        pairs.flush();
        System.out.printf("배분 %d/%d%n", i + 1, count);
      }
      double gain = after.stream().mapToDouble(x -> x).average().orElseThrow()
          - before.stream().mapToDouble(x -> x).average().orElseThrow();
      String lower = count < 2 ? "NA" : String.format(Locale.ROOT, "%.4f",
          PairedSettlementComparison.lowerGainBound(before, after));
      String summary = String.format(Locale.ROOT,
          "deals=%d reference=%s meanDelta=%.4f lower2SE=%s%n",
          count, reference, gain, lower);
      Files.writeString(directory.resolve("gain.txt"),
          summary + "seed=" + seed + " " + source + "\n");
      System.out.print(summary);
      report.finish();
    }
  }
}
