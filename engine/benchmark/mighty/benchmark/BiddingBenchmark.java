package mighty.benchmark;

import java.util.Set;
import java.util.concurrent.TimeUnit;
import mighty.ai.bidding.BidAssessment;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.bidding.BiddingHandEvaluator;
import mighty.game.deal.DeckFactory;
import java.util.List;
import org.openjdk.jmh.annotations.*;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
public class BiddingBenchmark {
  private final BiddingHandEvaluator evaluator = new BiddingHandEvaluator();
  private BiddingHand hand;

  @Setup
  public void prepare() {
    var codes = Set.of("S3", "S8", "D3", "D4", "D6", "D9", "DQ", "DK", "H3", "JK");
    var cards = DeckFactory.create().stream().filter(c -> codes.contains(c.toCode())).toList();
    if (cards.size() != codes.size()) throw new IllegalStateException("벤치마크 손패 오류");
    hand = BiddingHand.from(cards);
  }

  @Benchmark
  public List<BidAssessment> assessCandidates() {
    return evaluator.assess(hand);
  }
}
