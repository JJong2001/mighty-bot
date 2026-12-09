package mighty.ai.play;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import mighty.game.action.Action;

/** 정책 필터와 실제 반환 지점을 분리한 한 턴의 선택 기록입니다. */
public record TurnTrace(
    List<Action> legal,
    List<Elimination> eliminated,
    Action selected,
    String branch,
    List<Revision> revisions,
    List<ResourceCandidate> resources) {

  public TurnTrace(
      List<Action> legal, List<Elimination> eliminated, Action selected, String branch) {
    this(legal, eliminated, selected, branch, List.of(), List.of());
  }

  public record Revision(String stage, Action before, Action after, String reason) {}

  public record ResourceCandidate(
      Action action,
      boolean winsNow,
      boolean secured,
      int controlLoss,
      int forcedPointExposure,
      BoardInference.LeadProspect leadAfter,
      java.util.Optional<BoardInference.ForcedTrumpRun> forcedRunAfter) {
    public ResourceCandidate(
        Action action, boolean winsNow, boolean secured, int controlLoss, int forcedPointExposure) {
      this(
          action,
          winsNow,
          secured,
          controlLoss,
          forcedPointExposure,
          BoardInference.LeadProspect.UNRESOLVED,
          java.util.Optional.empty());
    }
  }

  private static final ThreadLocal<mighty.game.observation.View> TARGET = new ThreadLocal<>();
  private static final ThreadLocal<List<Revision>> REVISIONS = new ThreadLocal<>();

  static PlayDecision changed(
      mighty.game.observation.View view, String stage, PlayDecision before, PlayDecision after) {
    if (TARGET.get() == view && !before.action().equals(after.action()))
      REVISIONS.get().add(new Revision(stage, before.action(), after.action(), after.reason()));
    return after;
  }

  static void compared(mighty.game.observation.View view, String stage, Action before, Action after, String reason) {
    if (TARGET.get() == view) REVISIONS.get().add(new Revision(stage, before, after, reason));
  }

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
      mighty.game.observation.View view,
      PlayFacts facts,
      List<Action> legal,
      List<Action> policy,
      Supplier<PlayDecision> choose,
      Consumer<TurnTrace> observer) {
    var previous = SOURCES.get();
    var previousView = TARGET.get();
    var previousRevisions = REVISIONS.get();
    TARGET.set(view);
    REVISIONS.set(new ArrayList<>());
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
                          policy.contains(action)
                              ? "검토 가능한 후보 중 미선택: " + branch
                              : "RulePlayPolicy.policyCandidates"))
              .toList();
      var resources = facts.resources();
      var compared =
          PlaySupport.ordinary(policy, view).stream()
              .map(
                  a ->
                      new ResourceCandidate(
                          a,
                          facts.winningActions().contains(a),
                          !view.trick().isEmpty()
                              && facts.winningActions().contains(a)
                              && facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), a)),
                          resources.controlLoss(a),
                          resources.forcedPointExposure(a),
                          facts.board().planAfter(view, a).leadProspect(),
                          facts.board().forcedTrumpRunAfter(view, a)))
              .toList();
      observer.accept(
          new TurnTrace(
              List.copyOf(legal),
              eliminated,
              decision.action(),
              branch,
              List.copyOf(REVISIONS.get()),
              compared));
      return decision;
    } finally {
      if (previous == null) SOURCES.remove();
      else SOURCES.set(previous);
      if (previousView == null) TARGET.remove();
      else TARGET.set(previousView);
      if (previousRevisions == null) REVISIONS.remove();
      else REVISIONS.set(previousRevisions);
    }
  }
}
