package mighty.ai.preparation;

import mighty.ai.PersonalStrategyDefaults;

import java.util.List;
import java.util.Optional;
import mighty.game.GamePhase;
import mighty.game.bidding.Bid;
import mighty.game.bidding.ContractChangeRules;
import mighty.game.friend.CardFriend;
import mighty.game.friend.SpecialFriend;
import mighty.model.*;

/** D17 admits a long-main, named side entry to evaluation; it does not predict a sweep. */
final class LongMainFullReturn {
  static final String OPTION = PersonalStrategyDefaults.D17;
  static final String REASON = "LONG_MAIN_FULL_RETURN";
  private LongMainFullReturn() {}

  static boolean mainQualifies(DiscardLine main) {
    if (main.size() < 6 || main.high().rank().value() < Rank.QUEEN.value()) return false;
    // The two controls need a reachable ordinary lead after them. This is
    // only a continuity opportunity: two controls plus an ordinary sweep
    // need not actually remove the three highest outside cards.
    if (main.blockers() > 2) return false;
    var nextOutside = main.outside().size() > 3 ? main.outside().get(3) : null;
    long continuity = main.held().stream()
        .filter(c -> nextOutside == null || c.rank().value() > nextOutside.rank().value()).count();
    return continuity >= 2;
  }

  static Optional<PreparationPlan> trial(Bid awarded, Bid current, Bid full, List<Card> buried,
      List<DiscardLine> lines, DiscardLine main, DiscardLine entry) {
    if (!mainQualifies(main) || full.points() != Bid.MAX_POINTS || full.trump() != Trump.NO_TRUMP
        || entry.size() == 0 || entry.tops() != 0 || entry.outside().size() < 2
        || entry.outside().get(0).rank() != Rank.ACE || entry.low().points() != 0
        || !entry.held().stream().filter(c -> !c.equals(entry.low()))
            .allMatch(c -> c.rank().value() > entry.outside().get(1).rank().value())
        || lines.stream().anyMatch(l -> l != main && l != entry && l.loose() > 0)) return Optional.empty();
    var signal = new Bid(Bid.MAX_POINTS, Trump.valueOf(main.suit().name()));
    if (!(current.equals(signal) || ContractChangeRules.canChange(awarded,current,signal,GamePhase.DISCARD))
        || !ContractChangeRules.canChange(awarded,signal,full,GamePhase.DISCARD)) return Optional.empty();
    return Optional.of(new PreparationPlan(full,buried,new CardFriend(entry.outside().get(0)),REASON,
        Optional.of(entry.low()),Optional.empty(),Optional.of(main.suit())).withExactFriend());
  }
  /**
   * A side singleton can be resolved by the first-trick winner even if that
   * suit has no promotable holding. Reserve both own controls for the main.
   * Judge the anchored continuation, not the same length threshold as an
   * unanchored Q-top line. The actual first winner and return remain uncertain.
   */
  static Optional<PreparationPlan> firstTrickTrial(Bid awarded, Bid current, Bid full,
      List<Card> buried, List<DiscardLine> lines, DiscardLine main, DiscardLine entry) {
    boolean anchoredRun = main.size() > 1 && main.tops() > 0
        && (main.tops() == main.size() || main.developable() && main.runAfterSupport() >= 2);
    if (!(anchoredRun || mainQualifies(main))
        || full.points() != Bid.MAX_POINTS || full.trump() != Trump.NO_TRUMP
        || entry.size() != 1 || !entry.hasWater()
        || entry.outside().stream().noneMatch(card -> card.rank().value() > entry.low().rank().value())
        || lines.stream().anyMatch(l -> l != main && l != entry && l.loose() > 0))
      return Optional.empty();
    var signal = new Bid(Bid.MAX_POINTS, Trump.valueOf(main.suit().name()));
    if (!(current.equals(signal) || ContractChangeRules.canChange(awarded,current,signal,GamePhase.DISCARD))
        || !ContractChangeRules.canChange(awarded,signal,full,GamePhase.DISCARD)) return Optional.empty();
    return Optional.of(new PreparationPlan(full,buried,SpecialFriend.FIRST_TRICK,REASON,
        Optional.of(entry.low()),Optional.empty(),Optional.of(main.suit())).withExactFriend());
  }
}
