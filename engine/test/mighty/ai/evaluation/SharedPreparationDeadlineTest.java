package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import mighty.ai.preparation.PreparationPlan;
import mighty.game.bidding.Bid;
import mighty.game.friend.SpecialFriend;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class SharedPreparationDeadlineTest {
  @Test void partialProofCannotGrantAnUpgradeAndClockBoundaryIsInclusive() {
    var memo=new PreparationReplayMemo();
    var time=new AtomicLong(100);
    memo.shareRiskDeadline(time::get,200);
    assertFalse(memo.riskExpired());
    time.set(200);
    assertTrue(memo.riskExpired());
    var stay=new PreparationPlan(new Bid(16,Trump.NO_TRUMP),List.of(),SpecialFriend.NONE,"base");
    var next=new PreparationPlan(new Bid(20,Trump.NO_TRUMP),List.of(),SpecialFriend.NONE,"raise");
    var proof=memo.proofKey(List.of(),List.of(stay.contract()),List.of(),stay,next,"uniform");
    memo.completeRisk(proof,new PreparedRoundEvaluator.RebidConfirmation(false,7,Double.NEGATIVE_INFINITY),
        stay,next);
    assertNull(memo.riskProof(proof));
    assertFalse(memo.verifiedRisk(next,stay));
  }

  @Test void approvalIsPairedToTheSameFallbackAndExactProof() {
    var memo=new PreparationReplayMemo();
    var stay=new PreparationPlan(new Bid(16,Trump.NO_TRUMP),List.of(),SpecialFriend.NONE,"base");
    var other=new PreparationPlan(stay.contract(),List.of(),SpecialFriend.FIRST_TRICK,"other");
    var next=new PreparationPlan(new Bid(20,Trump.NO_TRUMP),List.of(),SpecialFriend.NONE,"raise");
    var proof=memo.proofKey(List.of(),List.of(stay.contract()),List.of(),stay,next,"uniform");
    var completed=new PreparedRoundEvaluator.RebidConfirmation(true,24,1);
    memo.completeRisk(proof,completed,stay,next);
    assertSame(completed,memo.riskProof(proof));
    assertTrue(memo.verifiedRisk(next,stay));
    assertFalse(memo.verifiedRisk(next,other));
    assertNull(memo.riskProof(memo.proofKey(List.of(),List.of(stay.contract()),List.of(),other,next,"uniform")));
  }
}