package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mighty.ai.evaluation.StrategyReport;
import mighty.ai.bidding.PlaySample;
import mighty.ai.bidding.ChipSeries;
import mighty.ai.play.PlayPolicyCharacterizationTest.Scenario;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.round.RoundResult;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StrategyMetricsTest {
  @Test
  void onlyFinishedGamesRecordGainsAndNegativeDeclarerBalancesRemain() {
    assertTrue(ChipSeries.terminalGains(List.of(90, 10, 30, 30, 40)).isEmpty());
    assertEquals(List.of(30, -40, 0, 10, 0),
        ChipSeries.terminalGains(List.of(70, 0, 40, 50, 40)).orElseThrow());
    assertEquals(List.of(-22, -44, 24, -4, 46),
        ChipSeries.terminalGains(List.of(18, -4, 64, 36, 86)).orElseThrow());
    assertThrows(IllegalStateException.class,
        () -> ChipSeries.terminalGains(List.of(70, 0, 40, 45, 40)));
  }

  @Test
  void identicalPoliciesGiveIdenticalScoresAndTransfers() {
    var deal = new Scenario(Trump.HEART, 0, false, 3);
    var scenario = new PlaySample(deal.id(), deal.seed(), ChipSeries.newGame(), deal::preparedRound);
    var first = PairedPlay.run(scenario, new Seat(0), new RulePlayPolicy());
    var second = PairedPlay.run(scenario, new Seat(1), new RulePlayPolicy());
    assertEquals(first, second);
    assertEquals(0, first.result().captured().keySet().stream()
        .mapToInt(first.payment()::net).sum());
  }

  @Test
  void contractCountsOneRoundAndOppositionWinsWhenContractFails(@TempDir Path dir)
      throws IOException {
    var a = new Seat(0);
    var b = new Seat(1);
    var c = new Seat(2);
    var result = new RoundResult(a, new Bid(17, Trump.NO_TRUMP), Optional.of(b),
        Map.of(a, 12, b, 4, c, 4, new Seat(3), 0, new Seat(4), 0), 0);
    try (var report = new StrategyReport(dir)) {
      report.record("test", "p", a, result, false, -4);
      report.record("test", "p", b, result, false, -2);
      report.record("test", "p", c, result, false, 2);
      report.finish();
    }
    List<String> rows = Files.readAllLines(dir.resolve("summary.tsv"));
    assertTrue(rows.contains("p\tcontract=17-NO_TRUMP\t1\t0\t0.000\t-4\t-4.0000"));
    assertTrue(rows.contains("p\trole=FRIEND\t1\t0\t0.000\t-2\t-2.0000"));
    assertTrue(rows.contains("p\trole=OPPOSITION\t1\t1\t100.000\t2\t2.0000"));
  }
}
