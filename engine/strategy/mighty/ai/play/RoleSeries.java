package mighty.ai.play;

import java.nio.file.*;
import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.evaluation.StrategyReport;
import mighty.game.Role;
import mighty.game.friend.SpecialFriend;

/**
 * 공약을 고정하고 같은 배분에서 기존 정책을 한 역할씩 새 정책으로 교체한다.
 */
public final class RoleSeries {

  private record Pair(String id, boolean solo, PairedPlay.Outcome base,
                      PairedPlay.Outcome revised, Role role) {

  }

  private static List<Pair> compare(int seed, int index, ComparisonPolicy loader) {
    var scenario = PairedPlay.fixed(seed, index);
    var round = scenario.start().get();
    boolean solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
    try {
      var old = loader.trial();
      var current = new RulePlayPolicy();
      var base = PairedPlay.run(scenario, old);
      var rows = new ArrayList<Pair>();
      for (var role : List.of(Role.DECLARER, Role.FRIEND, Role.OPPOSITION)) {
        if (role == Role.FRIEND && base.result().friend().isEmpty()) {
          continue;
        }
        var revised = PairedPlay.run(scenario,
            v -> v.role() == role ? current.chooseForContractTrial(v) : old.choose(v));
        rows.add(new Pair(scenario.id(), solo, base, revised, role));
      }
      return rows;
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException(e);
    }
  }

  public static void main(String[] args) throws Exception {
    int seed = Integer.parseInt(args[1]), count = Integer.parseInt(args[2]);
    if (seed < 0 || count <= 0 || (long) seed + count > Integer.MAX_VALUE) {
      throw new IllegalArgumentException();
    }
    var dir = Path.of(args[0], seed + "-" + count);
    try (var loader = new ComparisonPolicy(args[3]); var report = new StrategyReport(dir);
        var out = Files.newBufferedWriter(dir.resolve("pairs.tsv"))) {
      out.write("case\trole\tseats\tbefore\tafter\tdelta\n");
      for (int i = 0; i < count; i += 100) {
        var rows = IntStream.range(i, Math.min(count, i + 100)).parallel()
            .mapToObj(n -> compare(seed, n, loader)).toList();
        for (var batch : rows) {
          for (var row : batch) {
            int before = 0, after = 0, seats = 0;
            for (int n = 0; n < 5; n++) {
              var seat = new mighty.game.Seat(n);
              if (StrategyReport.role(row.base.result(), seat) != row.role) {
                continue;
              }
              seats++;
              int a = row.base.payment().net(seat), b = row.revised.payment().net(seat);
              before += a;
              after += b;
              report.record(row.id, "previous", seat, row.base.result(), row.solo, a);
              report.record(row.id, "current", seat, row.revised.result(), row.solo, b);
            }
            out.write(
                String.join("\t", row.id, row.role.name(), "" + seats, "" + before, "" + after,
                    "" + (after - before)) + "\n");
          }
        }
        out.flush();
        System.out.println(Math.min(count, i + 100) + "/" + count);
      }
      report.finish();
    }
  }
}
