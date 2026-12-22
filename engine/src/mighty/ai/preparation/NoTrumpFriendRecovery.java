package mighty.ai.preparation;

import java.util.*;
import mighty.game.TrickNumber;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.rule.*;
import mighty.model.*;

/** S06-R: price a low entry in a gapped own-top line without promising a return.
 * A structurally uncertain solo must not be the only complete preparation. */
final class NoTrumpFriendRecovery {
  static final String OPTION = mighty.ai.PersonalStrategyDefaults.S06_R;

  private NoTrumpFriendRecovery() {}

  static boolean isCandidate(DiscardPlanExplorer.Candidate c) {
    return c.purpose().route() == DiscardPlanExplorer.Route.FRIEND_RECOVERY;
  }

  static List<DiscardPlanExplorer.Candidate> candidates(DiscardView view,
      Collection<DiscardPlanExplorer.Candidate> existing) {
    var contract = view.contract();
    var seen = view.hand();
    if (!mighty.ai.PersonalStrategyDefaults.enabled(OPTION) || contract.trump() != Trump.NO_TRUMP
        || contract.points() < 15 || contract.points() == Bid.MAX_POINTS
        || !seen.contains(Rules.mighty(Trump.NO_TRUMP)) || !seen.contains(Joker.INSTANCE)
        || existing.stream().noneMatch(c -> c.plan().contract().equals(contract)
            && c.plan().friend() == SpecialFriend.NONE && c.estimatedLosses() >= 2)) {
      return List.of();
    }
    var lines = Arrays.stream(Suit.values()).map(s -> DiscardLine.analyze(s,
        Trump.NO_TRUMP, seen, List.of())).toList();
    var cash = new HashSet<Card>();
    for (var line : lines) cash.addAll(line.held().subList(0, line.tops()));
    var proposals = new ArrayList<DiscardPlanExplorer.Candidate>();
    for (var entry : lines) {
      // Protect the actual low invocation and its top; neither special is
      // available twice, and an independent cash line must remain.
      if (entry.tops() == 0 || entry.loose() < 2 || entry.size() < 3
          || !entry.hasWater() || entry.developable()
          || lines.stream().noneMatch(l -> l != entry && l.tops() > 0)) continue;
      var protectedCards = new HashSet<>(cash);
      protectedCards.addAll(entry.held());
      protectedCards.add(Rules.mighty(Trump.NO_TRUMP));
      protectedCards.add(Joker.INSTANCE);
      var burial = seen.stream().filter(c -> !protectedCards.contains(c))
          .sorted(Comparator.comparingInt(Card::points).reversed()
              .thenComparingInt(c -> ((StandardCard)c).rank().value())
              .thenComparing(Card::toCode)).limit(3)
          .sorted(Comparator.comparing(Card::toCode)).toList();
      if (burial.size() != 3) continue;
      var kept = new ArrayList<>(seen);
      kept.removeAll(burial);
      var retained = Arrays.stream(Suit.values()).map(s -> DiscardLine.analyze(s,
          Trump.NO_TRUMP, kept, burial)).toList();
      var line = retained.get(entry.suit().ordinal());
      if (line.loose() < 2 || line.outside().isEmpty() || !LegalActions.legalActions(
          new LegalActionContext(kept, Trump.NO_TRUMP, new TrickNumber(1), List.of()))
          .contains(new StandardPlay(line.low(), false))) continue;
      int loose = retained.stream().mapToInt(DiscardLine::loose).sum();
      int reserve = retained.stream().filter(l -> l != line).mapToInt(DiscardLine::tops).sum();
      // Two different legal friends: actual first winner or known external
      // top. Even a named friend may not gain the lead or have a return.
      for (var friend : List.<FriendSelection>of(SpecialFriend.FIRST_TRICK, new CardFriend(line.outside().get(0)))) {
        var purpose = new DiscardPlanExplorer.Purpose(contract, entry.suit(),
            DiscardPlanExplorer.Route.FRIEND_RECOVERY, entry.suit(), friend, Set.of());
        var plan = new PreparationPlan(contract, burial, friend,
            DiscardPlanExplorer.Route.FRIEND_RECOVERY.name(), Optional.of(line.low())).withExactFriend();
        proposals.add(new DiscardPlanExplorer.Candidate(purpose,plan,false,retained,0,loose,
            burial.stream().mapToInt(Card::points).sum(),reserve,line.outside().size(),true));
      }
    }
    // No Cartesian product: at most two complete plans on one meaningful
    // line, preserving ordinary alternate plans and the legacy fallback.
    return proposals.stream().sorted(Comparator.comparingInt(DiscardPlanExplorer.Candidate::estimatedLosses)
        .thenComparing(Comparator.comparingInt(DiscardPlanExplorer.Candidate::recoveryTops).reversed())
        .thenComparing(Comparator.comparingInt((DiscardPlanExplorer.Candidate c) ->
            c.lines().get(c.purpose().primary().ordinal()).size()).reversed())
        .thenComparing(Comparator.comparingInt(DiscardPlanExplorer.Candidate::buriedPoints).reversed()))
        .limit(2).toList();
  }
}
