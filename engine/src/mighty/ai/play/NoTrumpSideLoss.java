package mighty.ai.play;

import mighty.ai.PersonalStrategyDefaults;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.action.JokerLead;
import mighty.game.bidding.BidOffer;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.round.RoundResult;
import mighty.game.rule.Rules;
import mighty.game.rule.TrickConditions;
import mighty.game.trick.PublicTrick;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** D16: a bounded no-trump concession can preserve two distinct controls. */
final class NoTrumpSideLoss {
  static final String OPTION = PersonalStrategyDefaults.D16;

  private NoTrumpSideLoss() {}

  static PlayDecision prefer(View view, PlayFacts facts, List<Action> legal, PlayDecision baseline) {
    if (!PersonalStrategyDefaults.enabled(OPTION) || view.role() != Role.DECLARER
        || view.contract().trump() != Trump.NO_TRUMP || view.contract().points() >= 20
        || view.hand().size() < 4 || facts.teams().friendSeat().isEmpty()
        || !(view.privateInfo() instanceof DeclarerInfo own)
        || own.lateTossMain().isPresent()
        || !view.hand().contains(Joker.INSTANCE)
        || !view.hand().contains(Rules.mighty(Trump.NO_TRUMP))
        || !(baseline.action().card() == Joker.INSTANCE
            || baseline.action().card().equals(Rules.mighty(Trump.NO_TRUMP)))) return baseline;

    var history = view.context().history();
    int opposition = history.stream().filter(t -> !facts.teams().isAlly(t.winner()))
        .mapToInt(PublicTrick::points).sum();
    int budget = RoundResult.TOTAL_CARD_POINTS - view.contract().points() - opposition;
    if (!view.trick().isEmpty() && baseline.action().card() == Joker.INSTANCE) {
      var cover = conserveJokerOnFriendRun(view, facts, legal);
      if (cover.isPresent()) return cover.orElseThrow();
    }
    if (budget <= 0) return baseline;

    if (!view.trick().isEmpty()) return onBuriedVoid(view, facts, legal, baseline, own, budget);
    // No speculative first lead, no replacement of preparation directions, and
    // no concession until our named/first-trick friend has actually taken lead.
    if (view.trickNumber().value() <= 2
        || history.stream().noneMatch(t -> facts.teams().friendSeat().orElseThrow().equals(t.winner())))
      return baseline;
    if (baseline.action() instanceof JokerLead joker && readyJokerRun(view, facts, joker.declaredSuit()))
      return baseline;
    // A prior voluntary low lead lost control. Do not reapply the initial probe.
    if (history.stream().anyMatch(t -> t.leader().equals(view.self())
        && !facts.teams().isAlly(t.winner()) && ordinaryLow(t.cards().get(0).action()))) return baseline;
    Optional<Action> alternative = legal.stream().filter(NoTrumpSideLoss::ordinaryLow)
        .filter(a -> {
          var c = (StandardCard) a.card();
          return !facts.isSuitTop(c) && priorTop(view, history, c.suit())
              && view.hand().stream().anyMatch(other -> !other.equals(c)
                   && other instanceof StandardCard same && same.suit() == c.suit()
                   && same.points() == 0)
              && pointUpperBound(facts, view.context().playOrder().seats().stream()
                   .filter(s -> !s.equals(view.self())).toList(),
                   Rules.conditionsFor(Trump.NO_TRUMP, view.trickNumber(), a)) <= budget;
        })
        .min(Comparator.comparing((Action a) -> !rivalSignal(view, ((StandardCard)a.card()).suit()))
            .thenComparingInt(a -> ((StandardCard) a.card()).rank().value()).thenComparing(a -> a.card().toCode()));
    return alternative.map(a -> new PlayDecision(a,
        "D16: budgeted low lead; reserve both controls for lawful recovery", true)).orElse(baseline);
  }

  private static Optional<PlayDecision> conserveJokerOnFriendRun(
      View view, PlayFacts facts, List<Action> legal) {
    var conditions = facts.conditions();
    if (conditions.jokerCalled() || conditions.leadSuit() == null || !facts.allyWinning()) return Optional.empty();
    var leader = view.trick().get(0);
    var friend = facts.teams().friendSeat().orElseThrow();
    if (!leader.seat().equals(friend) || !(leader.action() instanceof StandardPlay lead)
        || lead.call()) return Optional.empty();
    var history = view.context().history();
    if (history.isEmpty()) return Optional.empty();
    var previous = history.get(history.size()-1);
    if (!previous.winner().equals(friend) || !previous.leader().equals(friend)
        || !(previous.cards().get(0).action() instanceof StandardPlay prev)
        || prev.call() || prev.card().suit() != conditions.leadSuit()) return Optional.empty();

    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var following = view.hand().stream().filter(c -> c instanceof StandardCard s
        && !s.equals(mighty) && s.suit() == conditions.leadSuit()).toList();
    // Taking with the only ordinary follower exhausts the established suit.
    // Keep both specials for the remaining loose cards in other directions.
    if (following.size() != 1 || view.hand().stream().filter(c -> c instanceof StandardCard s
        && !s.equals(mighty) && s.suit() != conditions.leadSuit() && !facts.isSuitTop(s))
        .map(c -> ((StandardCard)c).suit()).distinct().count() < 2) return Optional.empty();
    return legal.stream().filter(a -> a instanceof StandardPlay s && !s.call()
        && s.card().equals(following.get(0)) && facts.isSuitTop(s.card()))
        .filter(facts.winningActions()::contains)
        .filter(a -> facts.isSecured(new PublicPlay(view.self(),a)))
        .findFirst().map(a -> new PlayDecision(a,
            "D16: secured ordinary cover exhausts friend suit while preserving Joker", true));
  }
  private static boolean readyJokerRun(View view, PlayFacts facts, Suit suit) {
    var own = view.hand().stream().filter(c -> c instanceof StandardCard s
        && s.suit() == suit && !s.equals(Rules.mighty(Trump.NO_TRUMP)))
        .map(StandardCard.class::cast)
        .sorted(Comparator.comparingInt((StandardCard s) -> s.rank().value()).reversed())
        .limit(2).toList();
    if (own.size() != 2) return false;
    var higher = facts.cards().outsideCards(suit).stream()
        .filter(c -> c.rank().value() > own.get(1).rank().value()).toList();
    return higher.size() <= 2 && higher.stream()
        .filter(c -> c.rank().value() > own.get(0).rank().value()).count() == 1;
  }
  private static PlayDecision onBuriedVoid(View view, PlayFacts facts, List<Action> legal,
      PlayDecision baseline, DeclarerInfo own, int budget) {
    var conditions = facts.conditions();
    if (conditions.jokerCalled() || facts.allyWinning() || facts.trickPoints() > 0
        || conditions.leadSuit() == null
        || own.discardedCards().stream().noneMatch(c -> c instanceof StandardCard s
            && s.suit() == conditions.leadSuit())
        || view.hand().stream().anyMatch(c -> c instanceof StandardCard s
            && !c.equals(Rules.mighty(Trump.NO_TRUMP)) && s.suit() == conditions.leadSuit())) return baseline;
    // When already off lead, require a full point of spare headroom; unlike a
    // voluntary lead, taking the trick now secures even the points yet to arrive.
    if (pointUpperBound(facts, facts.remainingSeats(), conditions) >= budget) return baseline;
    return legal.stream().filter(NoTrumpSideLoss::ordinaryLow)
        .filter(a -> !facts.isSuitTop(a.card()) && !facts.winningActions().contains(a))
        .min(Comparator.comparingInt((Action a) -> ((StandardCard) a.card()).rank().value())
            .thenComparing(a -> a.card().toCode()))
        .map(a -> new PlayDecision(a, "D16: shed a loser on a cheap buried-void return", true))
        .orElse(baseline);
  }

  private static boolean ordinaryLow(Action a) {
    return a instanceof StandardPlay s && !s.call() && s.card().points() == 0;
  }

  private static boolean rivalSignal(View view, Suit suit) {
    // A bidding signal only breaks a tie among already legal bounded arms.
    return view.context().auction().stream().anyMatch(b -> !b.seat().equals(view.self())
        && b.action() instanceof BidOffer o && o.bid().points() >= 16 && o.bid().trump().matches(suit));
  }

  private static boolean priorTop(View view, List<PublicTrick> h, Suit suit) {
    return h.stream().anyMatch(t -> t.leader().equals(view.self()) && t.winner().equals(view.self())
        && t.cards().get(0).action() instanceof StandardPlay s && !s.call()
        && s.card().suit() == suit && s.card().points() > 0
        && !s.card().equals(Rules.mighty(Trump.NO_TRUMP)));
  }

  // Each remaining seat can play at most one point card; each such card can
  // only be used once. This is a conservative upper bound, not a point EV.
  private static int pointUpperBound(PlayFacts facts, List<Seat> seats, TrickConditions conditions) {
    var possible = new HashSet<Card>();
    int seatsWithPoints = 0;
    for (var seat : seats) {
      boolean hasPoint = false;
      for (var c : facts.cards().outsideCards()) {
        if (c.points() > 0 && facts.locations().mayPlay(seat,c,conditions)) {
          possible.add(c);
          hasPoint = true;
        }
      }
      if (hasPoint) seatsWithPoints++;
    }
    return Math.min(seatsWithPoints, possible.size());
  }
}
