package mighty.ai.play;

import mighty.ai.PersonalStrategyDefaults;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** D15: allow a publicly secured friend trick to stand without spending a master. */
final class NoTrumpFriendWinnerYield {
  static final String OPTION = "mighty.experimental.declarerFriendWinnerYield";
  static final String REFINED = PersonalStrategyDefaults.D15_R;
  private NoTrumpFriendWinnerYield() {}

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> legal) {
    return Boolean.getBoolean(OPTION) ? candidate(view, facts, legal, false) : Optional.empty();
  }

  static PlayDecision refine(View view, PlayFacts facts, List<Action> legal,
                             java.util.function.Supplier<PlayDecision> usual) {
    var proposed = candidate(view, facts, legal, true);
    var original = usual.get();
    if (proposed.isEmpty() || !facts.winningActions().contains(original.action())) return original;
    return TurnTrace.changed(view, "D15-R secured friend yield", original,
        proposed.orElseThrow());
  }

  private static boolean ordinary(Action action) {
    return action instanceof StandardPlay p && !p.call()
        && !p.card().equals(Rules.mighty(Trump.NO_TRUMP));
  }

  private static Optional<PlayDecision> candidate(View view, PlayFacts facts, List<Action> legal,
                                                  boolean preserveWinners) {
    if (view.role() != Role.DECLARER
        || view.contract().trump() != Trump.NO_TRUMP || view.trick().isEmpty())
      return Optional.empty();
    var friend = facts.teams().friendSeat();
    var winner = facts.currentWinner();
    if (friend.isEmpty() || winner.isEmpty() || !friend.get().equals(winner.get().seat())
        || !facts.isAllyTrickSecured()) return Optional.empty();

    // Leave an existing explicit toss/recovery plan to its own evaluator.
    if (NoTrumpMidTossPlay.choose(view,facts,legal).isPresent())
      return Optional.empty();

    var mighty=Rules.mighty(Trump.NO_TRUMP);
    // If Joker becomes inert next, preserve a proven last ordinary winner by
    // cashing Joker now. Leave the actual timing choice to the existing policy.
    if (view.hand().size()==2 && view.hand().contains(Joker.INSTANCE)
        && !facts.conditions().jokerCalled()
        && view.hand().stream().filter(c -> c instanceof StandardCard)
            .anyMatch(c -> c.equals(mighty) || facts.isSuitTop(c))
        && legal.stream().anyMatch(a -> a.card()==Joker.INSTANCE
            && facts.winningActions().contains(a) && facts.isSecured(new PublicPlay(view.self(),a))))
      return Optional.empty();

    // Keep established winners. Among ordinary non-winners, transfer points
    // safely; among equivalent zero-point cards prefer retaining the rank.
    return facts.passingActions(legal).stream()
        .filter(NoTrumpFriendWinnerYield::ordinary)
        .filter(a -> !preserveWinners || !facts.isSuitTop(a.card()))
        .min(Comparator.<Action>comparingInt(a -> facts.isSuitTop(a.card()) ? 1 : 0)
            .thenComparingInt(a -> -a.card().points())
            .thenComparingInt(a -> ((StandardCard)a.card()).rank().value()))
        .map(a -> new PlayDecision(a,
            "D15: 공개 정보로 확정된 프렌드의 승구를 유지하고 회수 카드를 남깁니다.", true));
  }
}
