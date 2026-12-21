package mighty.ai.play.opposition;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.NoFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Optional no-trump discard comparison. A stopper is a resource, not a predicted trick. */
public final class OppositionSuitSharing {
  public static final String EXPERIMENT = "mighty.experimental.oppositionSuitSharing";

  private OppositionSuitSharing() {}

  public static boolean applies(View view) {
    return Boolean.getBoolean(EXPERIMENT) && view.role() == Role.OPPOSITION
        && view.contract().trump() == Trump.NO_TRUMP && !view.trick().isEmpty()
        && !view.trickNumber().isLast();
  }

  public static PlayDecision prefer(View view, PlayFacts facts, PlayDecision baseline) {
    if (!applies(view) || facts.allyWinning() || !ordinaryDiscard(facts, baseline.action())
        || facts.winningActions().contains(baseline.action())) return baseline;
    // A named but unrevealed friend is not an opposition signal source.
    if (!(view.context().friendStatus() instanceof RevealedFriend)
        && !(view.context().friendStatus() instanceof NoFriend)) return baseline;
    var choices = facts.legalActions().stream().filter(a -> ordinaryDiscard(facts, a)).toList();
    if (choices.size() < 2) return baseline;
    var before = (StandardCard) baseline.action().card();
    var holders = new EnumMap<Suit, Set<Seat>>(Suit.class);
    for (Suit suit : Suit.values()) holders.put(suit, releasedBy(view, facts, suit));
    var guarded = EnumSet.noneOf(Suit.class);
    boolean joker = futureThreat(view, facts, Joker.INSTANCE);
    boolean mighty = futureThreat(view, facts, Rules.mighty(Trump.NO_TRUMP));
    for (Suit suit : Suit.values()) {
      if (holdsGuard(view, facts, suit, null, joker, mighty)) guarded.add(suit);
    }
    if (!guarded.contains(before.suit())
        || holdsGuard(view, facts, before.suit(), before, joker, mighty)) return baseline;

    // After the set (or below 20), this experiment does not override score-card exposure.
    boolean setAtStake = view.contract().points() == 20
        && view.context().history().stream().filter(t -> facts.teams().isAlly(t.winner()))
            .mapToInt(t -> t.points()).sum() == 0;
    boolean deadline = Boolean.getBoolean(OppositionDefenseOpportunity.DEADLINE);
    boolean inferAccess = Boolean.getBoolean(OppositionDefenseOpportunity.RESIDUAL);
    // O05 only reorders O04's guard tradeoffs; neither flag creates another
    // intervention at an untouched turn or changes already secured tricks.
    var windows = new EnumMap<Suit, OppositionDefenseOpportunity.Window>(Suit.class);
    if (deadline || inferAccess) {
      for (Suit suit : guarded) windows.put(suit,
          OppositionDefenseOpportunity.assess(view, facts, suit, joker, mighty));
    }
    int beforeReleases = holders.get(before.suit()).size();
    int bestAccessLost = accessLost(windows, before.suit(), true, deadline, inferAccess);
    Action best = baseline.action();
    boolean bestBreaks = true;
    int bestReleases = beforeReleases;
    for (var choice : choices) {
      var card = (StandardCard) choice.card();
      if (card.equals(before) || (card.points() > before.points() && !setAtStake)) continue;
      boolean breaks = guarded.contains(card.suit())
          && !holdsGuard(view, facts, card.suit(), card, joker, mighty);
      int releases = holders.get(card.suit()).size();
      int lost = accessLost(windows, card.suit(), breaks, deadline, inferAccess);
      // Compare actual surviving guards first. When both give up a guard, only distinct
      // public teammates matter. Equal signals do not replace the existing policy.
      if (lost < bestAccessLost || (lost == bestAccessLost && (
          (!breaks && bestBreaks) || (breaks && bestBreaks && releases < bestReleases)
          || (!breaks && !bestBreaks && card.points() < best.card().points())
          || (!best.equals(baseline.action()) && breaks == bestBreaks && releases == bestReleases
              && card.suit() == ((StandardCard) best.card()).suit()
              && card.points() <= best.card().points()
              && card.rank().value() < ((StandardCard) best.card()).rank().value())))) {
        best = choice;
        bestAccessLost = lost;
        bestBreaks = breaks;
        bestReleases = releases;
      }
    }
    return best.equals(baseline.action()) ? baseline : new PlayDecision(best,
        "노기루: 공개된 동료의 버림과 특수카드에 버틸 수 있는 수비 탑을 비교합니다. guard="+before.suit()+ (windows.isEmpty() ? "" : " " + windows), true);
  }

  private static int accessLost(EnumMap<Suit, OppositionDefenseOpportunity.Window> windows,
                                Suit suit, boolean breaks, boolean deadline, boolean inferAccess) {
    if (!breaks || !windows.containsKey(suit)) return 0;
    var window = windows.get(suit);
    if (deadline && !window.scoringRoundSurvives()) return 0;
    return inferAccess ? window.access().ordinal() + 1 : 1;
  }

  static int minimumGuard(Suit suit, boolean joker, boolean mighty) {
    return 1 + (joker ? 1 : 0) + (mighty && suit == Suit.SPADE ? 1 : 0);
  }

  private static boolean ordinaryDiscard(PlayFacts facts, Action action) {
    return action instanceof StandardPlay play && !play.call()
        && play.card().suit() != facts.conditions().leadSuit()
        && !play.card().equals(Rules.mighty(Trump.NO_TRUMP))
        && !play.card().equals(Rules.gun(Trump.NO_TRUMP));
  }

  static boolean futureThreat(View view, PlayFacts facts, Card card) {
    if (!facts.cards().outsideCards().contains(card)) return false;
    var window = view.trickNumber().value();
    if (card instanceof Joker && window >= 9) return false;
    return facts.locations().possibleHolders(card).stream().anyMatch(s -> !facts.teams().isAlly(s));
  }

  private static boolean holdsGuard(View view, PlayFacts facts, Suit suit, Card spent,
                                    boolean joker, boolean mighty) {
    var declarer = view.context().declarer();
    if (facts.cards().isVoid(declarer, suit)
        && facts.teams().friendSeat().map(seat -> facts.cards().isVoid(seat, suit)).orElse(true)) {
      return false;
    }
    var held = view.hand().stream().filter(c -> !c.equals(spent)
        && !c.equals(Rules.mighty(Trump.NO_TRUMP)) && c instanceof StandardCard s
        && s.suit() == suit).map(StandardCard.class::cast).toList();
    if (held.size() < minimumGuard(suit, joker, mighty)) return false;
    int rank = held.stream().mapToInt(c -> c.rank().value()).max().orElseThrow();
    return facts.cards().outsideCards(suit).stream().noneMatch(c ->
        !c.equals(Rules.mighty(Trump.NO_TRUMP)) && c.rank().value() > rank);
  }

  static Set<Seat> releasedBy(View view, PlayFacts facts, Suit suit) {
    Set<Seat> seats = new HashSet<>();
    for (var trick : view.context().history()) {
      if (trick.number().isLast()) continue;
      var conditions = Rules.conditionsFor(Trump.NO_TRUMP, trick.number(), trick.cards().get(0).action());
      if (conditions.leadSuit() == suit || conditions.jokerCalled()) continue;
      for (var play : trick.cards().subList(1, trick.cards().size())) {
        if (!play.seat().equals(view.self()) && facts.teams().isAlly(play.seat())
            && ordinarySignal(play.action(), suit)) seats.add(play.seat());
      }
    }
    // The same observable discard is evidence even before the current trick closes.
    var conditions = facts.conditions();
    if (!view.trickNumber().isLast() && conditions.leadSuit() != suit && !conditions.jokerCalled()) {
      for (var play : view.trick().subList(1, view.trick().size())) {
        if (facts.teams().isAlly(play.seat()) && ordinarySignal(play.action(), suit)) {
          seats.add(play.seat());
        }
      }
    }
    return Set.copyOf(seats);
  }

  private static boolean ordinarySignal(Action action, Suit suit) {
    return action instanceof StandardPlay p && p.card().suit() == suit
        && !p.card().equals(Rules.mighty(Trump.NO_TRUMP));
  }
}
