package mighty.diagnostics;

import jdk.jfr.Category;
import jdk.jfr.Event;
import jdk.jfr.Name;

/** 호출 스택과 소요 시간만 수집한다. 중단된 계산은 완료 표본과 구분한다. */
@Name("mighty.RoundEvaluation")
@Category("Mighty")
public final class RoundEvaluation extends Event implements AutoCloseable {
  public String source;
  public boolean completed;

  public RoundEvaluation(String source) {
    this.source = source;
    begin();
  }

  @Override
  public void close() {
    commit();
  }
}
