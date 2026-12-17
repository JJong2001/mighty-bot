package mighty.ai.evaluation;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.round.RoundResult;

/** 역할은 프렌드 공개 전의 추정이 아니라 판 종료 후 실제 소속으로 집계한다. */
public final class StrategyReport implements AutoCloseable {
  private final Path directory;
  private final BufferedWriter rows;
  private final Map<String, Totals> totals = new TreeMap<>();

  private static final class Totals {
    long count, wins, net;

    void add(boolean won, int chips) {
      count++;
      if (won) wins++;
      net += chips;
    }
  }

  public StrategyReport(Path directory) throws IOException {
    this.directory = Files.createDirectories(directory);
    Files.deleteIfExists(directory.resolve("summary.tsv"));
    rows = Files.newBufferedWriter(directory.resolve("rounds.tsv"));
    rows.write("case\tpolicy\tseat\trole\tcontract\tdeclarer\tfriend\tteamPoints\twon\tchips\n");
  }

  public static Role role(RoundResult result, Seat seat) {
    if (result.declarer().equals(seat)) return Role.DECLARER;
    return result.friend().filter(seat::equals).isPresent() ? Role.FRIEND : Role.OPPOSITION;
  }

  public void record(String id, String policy, Seat seat, RoundResult result, boolean solo,
                     int chips) throws IOException {
    Role role = role(result, seat);
    boolean won = result.succeeded() != (role == Role.OPPOSITION);
    var bid = result.contract();
    String contract = bid.points() + "-" + bid.trump() + (solo ? "-SOLO" : "");
    rows.write(String.join("\t", id, policy, "" + seat.index(), role.name(), contract,
        "" + result.declarer().index(), "" + result.friend().map(Seat::index).orElse(-1),
        "" + result.teamPoints(), "" + won, "" + chips) + "\n");
    if (role == Role.DECLARER) {
      totals.computeIfAbsent(policy + "\tcontract=" + contract, k -> new Totals()).add(won, chips);
    }
    for (String group : new String[]{"ALL", "seat=" + seat.index(), "role=" + role,
        "role=" + role + "/" + contract}) {
      totals.computeIfAbsent(policy + "\t" + group, k -> new Totals()).add(won, chips);
    }
  }

  public void finish() throws IOException {
    rows.flush();
    try (var out = Files.newBufferedWriter(directory.resolve("summary.tsv"))) {
      out.write("policy\tgroup\tobservations\twins\twinPct\tnetChips\tchipsPerRound\n");
      for (var entry : totals.entrySet()) {
        Totals t = entry.getValue();
        out.write(String.format(Locale.ROOT, "%s\t%d\t%d\t%.3f\t%d\t%.4f%n",
            entry.getKey(), t.count, t.wins, 100.0 * t.wins / t.count, t.net, (double)t.net / t.count));
      }
    }
  }

  @Override public void close() throws IOException {
    rows.close();
  }
}
