package mighty.ai.play;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import mighty.game.action.Action;

/** 정책 필터와 실제 반환 지점을 분리한 한 턴의 선택 기록입니다. */
public record TurnTrace(
    List<Action> legal, List<Elimination> eliminated, Action selected, String branch) {

  public record Elimination(Action action, String branch) {}

  private static final ThreadLocal<IdentityHashMap<PlayDecision, String>> SOURCES =
      new ThreadLocal<>();

  static void created(PlayDecision decision) {
    var sources = SOURCES.get();
    if (sources == null) return;
    String source =
        StackWalker.getInstance()
            .walk(
                frames ->
                    frames
                        .filter(
                            f ->
                                !f.getClassName().equals(TurnTrace.class.getName())
                                    && !f.getClassName().equals(PlayDecision.class.getName()))
                        .findFirst()
                        .map(
                            f ->
                                f.getFileName() + ":" + f.getLineNumber() + " " + f.getMethodName())
                        .orElseThrow());
    sources.put(decision, source);
  }

  static void inherit(PlayDecision from, PlayDecision annotated) {
    var sources = SOURCES.get();
    if (sources != null) sources.put(annotated, sources.get(from));
  }

  static PlayDecision collect(
      List<Action> legal,
      List<Action> policy,
      Supplier<PlayDecision> choose,
      Consumer<TurnTrace> observer) {
    var previous = SOURCES.get();
    var sources = new IdentityHashMap<PlayDecision, String>();
    SOURCES.set(sources);
    try {
      var decision = choose.get();
      String branch = sources.get(decision) + " · " + decision.reason().split(" 공개 추론:", 2)[0];
      var eliminated =
          legal.stream()
              .filter(action -> !action.equals(decision.action()))
              .map(
                  action ->
                      new Elimination(
                          action,
                          policy.contains(action) ? branch : "RulePlayPolicy.policyCandidates"))
              .toList();
      observer.accept(new TurnTrace(List.copyOf(legal), eliminated, decision.action(), branch));
      return decision;
    } finally {
      if (previous == null) SOURCES.remove();
      else SOURCES.set(previous);
    }
  }
}
