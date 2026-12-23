package mighty.ai.play.declarer;

/** 노기루 주공 수순 비교용. 실전 기본 정책과 다른 정책 인스턴스에는 전파하지 않는다. */
public record NoTrumpTrial(boolean crossSuit, boolean protectRun, boolean preferCertainSweep,
                           boolean cashBeforeUncertainSweep, boolean earlyLoss) {
  public NoTrumpTrial(boolean crossSuit, boolean protectRun, boolean preferCertainSweep,
                      boolean cashBeforeUncertainSweep) {
    this(crossSuit, protectRun, preferCertainSweep, cashBeforeUncertainSweep, false);
  }
  public NoTrumpTrial(boolean crossSuit, boolean protectRun, boolean preferCertainSweep) {
    this(crossSuit, protectRun, preferCertainSweep, false);
  }

  public static final NoTrumpTrial OFF = new NoTrumpTrial(false, false, false);
}
