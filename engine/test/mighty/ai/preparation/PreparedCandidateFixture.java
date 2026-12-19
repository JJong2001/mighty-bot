package mighty.ai.preparation;

import java.util.List;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;

/** Test-only route inventory, for assertions independent of timed live ranking. */
public final class PreparedCandidateFixture {
  private PreparedCandidateFixture() {}

  public static List<PreparationPlan> plans(DiscardView view, Bid award) {
    return new DiscardPlanExplorer().explore(view,award).stream()
        .map(DiscardPlanExplorer.Candidate::plan).toList();
  }
}