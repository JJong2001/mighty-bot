package mighty.ai.preparation;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.PersonalStrategyDefaults;
import mighty.game.TrickNumber;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendSelection;
import mighty.game.friend.SpecialFriend;
import mighty.game.rule.LegalActionContext;
import mighty.game.rule.LegalActions;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** F02: no-trump Joker partnership must not budget the first lead to the opponents. */
public final class NoTrumpJokerOpening {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final StandardCard MIGHTY = Rules.mighty(NT);
  private static final TrickNumber FIRST = new TrickNumber(1);

  private NoTrumpJokerOpening() {}

  public static boolean requiresWinner(Bid bid, FriendSelection friend) {
    return PersonalStrategyDefaults.enabled(PersonalStrategyDefaults.F02) && bid.trump() == NT
        && friend instanceof CardFriend named && named.card() == Joker.INSTANCE;
  }

  // The first-trick Joker has no winning power. A still-external Mighty, unlike
  // an ordinary off-suit honor, can defeat any normal first lead.
  public static boolean wins(List<Card> kept, List<Card> buried, StandardCard first) {
    if (!kept.contains(first)) return false;
    if (first.equals(MIGHTY)) return true;
    if (!kept.contains(MIGHTY) && !buried.contains(MIGHTY)) return false;
    for (var rank : Rank.values()) {
      if (rank.value() <= first.rank().value()) continue;
      var higher = new StandardCard(first.suit(), rank);
      if (!kept.contains(higher) && !buried.contains(higher)) return false;
    }
    return true;
  }

  public static Optional<StandardCard> winner(List<Card> kept, List<Card> buried) {
    // All NT standard leads are legal, but use the same legal generator as play.
    return LegalActions.legalActions(new LegalActionContext(kept, NT, FIRST, List.of()))
        .stream().filter(StandardPlay.class::isInstance).map(StandardPlay.class::cast)
        .map(StandardPlay::card).filter(c -> wins(kept, buried, c))
        .min(Comparator.comparing((StandardCard c) -> c.equals(MIGHTY))
            .thenComparing(Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed())
            .thenComparing(Card::toCode));
  }

  public static boolean permits(PreparationPlan plan, List<Card> kept) {
    if (!requiresWinner(plan.contract(), plan.friend())) return true;
    return plan.openingLead().filter(c -> wins(kept, plan.discarded(), c)).isPresent();
  }

  /** Revalidate on the actually retained hand, including stateless friend selection. */
  public static PreparationPlan finish(PreparationPlan plan, List<Card> kept) {
    if (!requiresWinner(plan.contract(), plan.friend()) || permits(plan, kept)) return plan;
    if (plan.openingLead().isEmpty()) {
      var winner = winner(kept, plan.discarded());
      if (winner.isPresent()) {
        return new PreparationPlan(plan.contract(), plan.discarded(), plan.friend(), plan.reason(),
            winner, plan.secondLead(), plan.publicReturn(), plan.midTossRecovery(), plan.exactFriend());
      }
    }
    // Last line of defence only. Normal generation and comparisons admit
    // legal first-trick and named-friend alternatives before selection.
    return new PreparationPlan(plan.contract(), plan.discarded(), SpecialFriend.FIRST_TRICK,
        "F02: no independent opening winner for Joker friend.",
        plan.openingLead().filter(kept::contains), Optional.empty(), Optional.empty(),
        Optional.empty(), true);
  }
}
