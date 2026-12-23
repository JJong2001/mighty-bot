package mighty.ai.preparation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.LinkedHashSet;
import mighty.ai.analysis.HoldingControl;
import mighty.game.GamePhase;
import mighty.game.bidding.Bid;
import mighty.game.bidding.ContractChangeRules;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.friend.CardFriend;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** D14-B: encode an already selected return plan, without changing its final contract or friend. */
public final class OrderedFullReturnDeclarations {
  public static final String PROPERTY = "mighty.experimental.declarerOrderedFullReturn";
  private static final Bid FULL = new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP);

  private OrderedFullReturnDeclarations() {}

  static Optional<List<Bid>> forPlan(List<Card> kept, List<Card> buried,
      Bid awarded, Bid current, List<Bid> history, GamePhase phase, PreparationPlan plan) {
    if (!mighty.ai.PersonalStrategyDefaults.enabled(PROPERTY) || !plan.contract().equals(FULL)) return Optional.empty();
    var committed = java.util.stream.Stream.concat(plan.openingLead().stream(), plan.secondLead().stream()).toList();
    var primary = plan.publicReturn();
    if (primary.isEmpty() && plan.friend() instanceof CardFriend named
        && named.card() instanceof StandardCard honor
        && !honor.equals(Rules.mighty(Trump.NO_TRUMP))
        && honor.rank().value() >= mighty.model.Rank.QUEEN.value()) {
      // Merely naming an honor does not mean we want that suit returned.
      // Require a planned entry in that suit and a retained operating holding.
      var entry = committed.stream().filter(c -> c.suit() == honor.suit()
          && c.rank().value() < honor.rank().value()).findFirst();
      if (entry.isPresent() && HoldingControl.analyze(kept, buried, Trump.NO_TRUMP, honor.suit()).length() >= 3) {
        primary = Optional.of(honor.suit());
      }
    }
    return primary.flatMap(suit -> forRoute(kept, buried, committed, awarded, current, history, phase, suit));
  }

  static Optional<List<Bid>> forRoute(List<Card> kept, List<Card> buried, List<StandardCard> committed,
      Bid awarded, Bid current, List<Bid> history, GamePhase phase, Suit primary) {
    if (!mighty.ai.PersonalStrategyDefaults.enabled(PROPERTY)) return Optional.empty();
    var remaining = new ArrayList<>(kept);
    var gone = new ArrayList<>(buried);
    for (var card : committed) {
      if (remaining.remove(card)) gone.add(card);
    }
    var fallback = java.util.Arrays.stream(Suit.values()).filter(s -> s != primary)
        .map(s -> java.util.Map.entry(s, HoldingControl.analyze(remaining, gone, Trump.NO_TRUMP, s)))
        .filter(e -> e.getValue().topRun() > 0)
        .filter(e -> java.util.stream.Stream.concat(remaining.stream(), gone.stream())
            .filter(c -> c instanceof StandardCard sc && sc.suit() == e.getKey()).count() < RankCount.PER_SUIT)
        .sorted(Comparator.<java.util.Map.Entry<Suit, HoldingControl>>comparingInt(e -> e.getValue().topRun())
            .thenComparingInt(e -> e.getValue().length()).reversed().thenComparing(java.util.Map.Entry::getKey))
        .limit(2).map(java.util.Map.Entry::getKey).toList();
    if (fallback.isEmpty()) return Optional.empty();  // Keep the established single-request path.

    var desired = new ArrayList<Suit>();
    desired.add(primary);
    desired.addAll(fallback);
    var sent = new LinkedHashSet<Suit>();
    for (var previous : history) {
      if (previous.points() == Bid.MAX_POINTS) PublicContractHistory.suitOf(previous.trump()).ifPresent(sent::add);
    }
    var prefix = List.copyOf(sent);
    if (prefix.size() > desired.size() || !desired.subList(0, prefix.size()).equals(prefix)) {
      return Optional.empty(); // A public first request cannot be undone by appending another suit.
    }

    var bids = new ArrayList<Bid>();
    var previous = current;
    for (var suit : desired.subList(prefix.size(), desired.size())) {
      var proposed = new Bid(Bid.MAX_POINTS, Trump.valueOf(suit.name()));
      if (previous.equals(proposed)) continue;
      if (!ContractChangeRules.canChange(awarded, previous, proposed, phase)) return Optional.empty();
      bids.add(proposed);
      previous = proposed;
    }
    if (!previous.equals(FULL)) {
      if (!ContractChangeRules.canChange(awarded, previous, FULL, phase)) return Optional.empty();
      bids.add(FULL);
    }
    return Optional.of(List.copyOf(bids));
  }

  private static final class RankCount {
    private static final int PER_SUIT = mighty.model.Rank.values().length;
  }
}
