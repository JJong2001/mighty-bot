package mighty.ai.play;

import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.game.Role;
import mighty.game.action.*;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/**
 * D20 experimental alternative to a first-trick Mighty side invitation.
 * Admission is conservative: a long natural run, independent Joker and a cheap
 * final loser. It does not infer the friend's private hand or count the Joker
 * once as a sweep and again as recovery.
 */
public final class NoTrumpMainFirstMightyCall {
  public static final String OPTION = "mighty.experimental.noTrumpMainFirstMightyCall";

  private NoTrumpMainFirstMightyCall() {}

  public static Optional<PlayDecision> choose(View view, PlayFacts facts) {
    boolean revised = PersonalStrategyDefaults.enabled(NoTrumpMainControlMightyCall.OPTION);
    if (revised) {
      var continuation = NoTrumpMainControlMightyCall.afterCall(view, facts);
      if (continuation.isPresent()) return continuation;
    }
    if (!(revised || Boolean.getBoolean(OPTION)) || view.role() != Role.DECLARER
        || view.contract().trump() != Trump.NO_TRUMP || view.contract().points() >= 20
        || !view.trick().isEmpty()
        || !(view.friendSelection() instanceof CardFriend friend)
        || !friend.card().equals(Rules.mighty(Trump.NO_TRUMP))
        || !(view.context().friendStatus() instanceof UnrevealedFriend)
        || !facts.cards().outsideCards().contains(friend.card())) return Optional.empty();

    // Reconstruct only our own originally held cards. If the plan has already
    // been interrupted, let the ordinary policy replan rather than force it.
    var initial = new ArrayList<Card>(view.hand());
    for (var trick : view.context().history()) {
      if (!trick.leader().equals(view.self()) || !trick.winner().equals(view.self()))
        return Optional.empty();
      initial.add(trick.cards().get(0).action().card());
    }
    if (initial.size() != 10 || !initial.contains(Joker.INSTANCE)) return Optional.empty();
    var main = Arrays.stream(Suit.values()).max(Comparator.comparingLong(
        suit -> length(initial, suit))).orElseThrow();
    long mainLength = length(initial, main);
    if (mainLength < 6 || mainLength > 7) return Optional.empty();
    var side = initial.stream().filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast).filter(c -> c.suit() != main).toList();
    if (side.size() != 2 || side.get(0).suit() != side.get(1).suit()
        || side.stream().noneMatch(c -> c.points() == 0)) return Optional.empty();
    // Three opposition players can load three points on the final loser.
    // Do not assume that the friend can produce a promoted extra winner.
    if (20 - view.contract().points() < 3) return Optional.empty();

    // Earlier leads must have been in the main suit (including the single
    // Joker sweep); don't hijack a side-first or mixed route after the fact.
    for (var trick : view.context().history()) {
      var lead = trick.cards().get(0).action();
      if (Rules.conditionsFor(Trump.NO_TRUMP, trick.number(), lead).leadSuit() != main) {
        return Optional.empty();
      }
    }

    var legal = facts.legalActions();
    var ordinary = PlaySupport.ordinary(legal, view).stream()
        .filter(a -> a instanceof StandardPlay p && !p.call()).toList();
    var mainCards = ordinary.stream().filter(a -> ((StandardCard)a.card()).suit() == main).toList();
    var sideCards = ordinary.stream().filter(a -> ((StandardCard)a.card()).suit() != main).toList();
    // At opening, admit only a natural run of at least three top cards, with
    // no more than three missing ordinary upper cards before the next main card.
    // This rules out weak length-only mains and leaves the ordinary route intact.
    if (view.trickNumber().isFirst()) {
      var ordered = mainCards.stream().map(a -> (StandardCard)a.card())
          .sorted(Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed()).toList();
      var outside = facts.cards().outsideCards(main).stream()
          .filter(c -> !c.equals(friend.card())).toList();
      long topRun = ordered.stream().takeWhile(c -> outside.stream()
          .noneMatch(o -> o.rank().value() > c.rank().value())).count();
      if (topRun < 3) return Optional.empty();
      if (topRun < ordered.size() && outside.stream().filter(
          o -> o.rank().value() > ordered.get((int)topRun).rank().value()).count() > 3)
        return Optional.empty();
    }

    if (revised) {
      var earlier = NoTrumpMainControlMightyCall.beforeCall(view, facts, main, mainCards, sideCards);
      if (earlier.isPresent()) return earlier;
    }

    // Leave a distinct opportunity for the Mighty friend and final card;
    // never wait until the last trick to invoke a two-trick finish.
    if (view.hand().size() <= 2) return call(sideCards);
    var top = mainCards.stream().filter(a -> facts.isSuitTop(a.card()))
        .max(Comparator.comparingInt(a -> ((StandardCard)a.card()).rank().value()));
    if (top.isPresent()) return top.map(a -> new PlayDecision(a,
        "D20: cash the established main winner before the late Mighty handoff.", true));

    if (view.hand().contains(Joker.INSTANCE) && !view.trickNumber().isFirst()) {
      var sweep = legal.stream().filter(a -> a instanceof JokerLead j && j.declaredSuit() == main)
          .findFirst();
      if (sweep.isPresent()) {
        // The Joker is the only remaining sweep. With no natural winner,
        // use it only when a small residual blocker set remains; otherwise
        // let the ordinary/middle-call plan handle the loss of control.
        var outsiders = facts.cards().outsideCards(main).stream()
            .filter(c -> !c.equals(friend.card())).toList();
        if (mainCards.isEmpty() || outsiders.size() <= 2) {
          return sweep.map(a -> new PlayDecision(a,
              "D20: spend the Joker once on the main, then reassess public blockers.", true));
        }
      }
    }
    // No natural main winner after the sweep: reopen the middle-call/ordinary
    // recovery route instead of pretending we can run a blocked suit.
    return Optional.empty();
  }

  private static Optional<PlayDecision> call(List<Action> side) {
    if (side.size() != 2) return Optional.empty();
    return side.stream().max(Comparator.comparingInt(a -> ((StandardCard)a.card()).rank().value()))
        .map(a -> new PlayDecision(a,
            "D20: invite Mighty with the higher side card, retaining the cheaper last loser.", true));
  }

  private static long length(List<Card> cards, Suit suit) {
    return cards.stream().filter(c -> c instanceof StandardCard s && s.suit() == suit).count();
  }
}
