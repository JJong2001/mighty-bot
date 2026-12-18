package mighty.ai.play;

import java.util.Objects;
import mighty.game.action.Action;

/** 선택한 행동과 당시 관측에 대한 설명입니다. */
public record PlayDecision(Action action, String reason, boolean keepSelectedRank, Purpose purpose) {
  public enum Purpose { STANDARD, GENERIC_MAIN_SWEEP, MIGHTY_MAIN_DEVELOPMENT }

  public PlayDecision(Action action, String reason, boolean keepSelectedRank) {
    this(action, reason, keepSelectedRank, Purpose.STANDARD);
  }

  public PlayDecision(Action action, String reason) {
    this(action, reason, false);
  }

  public PlayDecision {
    Objects.requireNonNull(action);
    Objects.requireNonNull(reason);
    Objects.requireNonNull(purpose);
    TurnTrace.created(this);
  }
}
