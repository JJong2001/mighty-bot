package mighty.ai.play.declarer;

import java.util.List;
import java.util.Optional;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.RoleStrategy;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.observation.View;

/** 주공 전용 진입점. 관측마다 공개된 진행을 다시 읽어 운영을 조정합니다. */
public final class DeclarerStrategy implements RoleStrategy {
  private final NoTrumpTrial trial;

  public DeclarerStrategy() {
    this(NoTrumpTrial.OFF);
  }

  public DeclarerStrategy(NoTrumpTrial trial) {
    this.trial = java.util.Objects.requireNonNull(trial);
  }

  public Optional<PlayDecision> spreadTopLead(View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != Role.DECLARER
        || !view.trick().isEmpty()
        || view.contract().points() < 16
        || view.contract().trump() != mighty.model.Trump.NO_TRUMP) {
      return Optional.empty();
    }
    var position = new DeclarerPosition(view, facts, legal);
    if (HighNoTrumpPlay.leadToBidder(position).isPresent()) {
      return Optional.empty();
    }
    var support = HighNoTrumpPlay.prepareExtraWinner(position);
    if (support.isPresent()) {
      return support;
    }
    if (NoTrumpOperations.jokerFriendLongSuitLead(position).isPresent()) {
      return Optional.empty();
    }
    var designated = HighNoTrumpPlay.prepareDesignatedWinner(position);
    if (designated.isPresent() || view.contract().points() > 17) {
      return designated;
    }
    return SpreadNoTrumpPlay.cashSideTopsBeforeFriend(position);
  }

  public Optional<PlayDecision> plannedSideReturn(View view, PlayFacts facts, List<Action> legal) {
    return DeclarerFollowStrategy.plannedSideReturn(new DeclarerPosition(view, facts, legal));
  }
  @Override
  public PlayDecision choose(View view, PlayFacts facts, List<Action> legal) {
    if (view.role() != Role.DECLARER) {
      throw new IllegalArgumentException("주공 전략에는 주공 관측이 필요합니다.");
    }
    DeclarerPosition position = new DeclarerPosition(view, facts, legal, trial);
    PlayDecision planned = view.trick().isEmpty()
        ? DeclarerLeadStrategy.choose(position)
        : DeclarerFollowStrategy.choose(position);
    var safe = NoTrumpJokerExposure.avoidCall(position, planned);
    return NoTrumpLossTiming.cashBeforeLastWater(position, safe).orElse(safe);
  }
}
