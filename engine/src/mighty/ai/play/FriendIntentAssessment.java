package mighty.ai.play;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Read-only evidence about three different decisions. Never picks a card for the policy. */
public final class FriendIntentAssessment {
  private FriendIntentAssessment() {}

  public enum Handoff { TAKE, KEEP, UNCERTAIN, NOT_ON_THIS_TRICK }
  public enum Hypothesis { NAMED_CALL, REMOVE_HIGHER, PROMOTE_MAIN, KEEP_LEAD, CONCEDE,
    EXTRA_WIN, SPEND_SPECIAL }
  public enum Source { TRUMP_CONTRACT, NAMED_CARD, PUBLIC_RETURN_SIGNAL, AWARDED_FULL,
    COMPLETED_SUPPORT, LAST_DECLARER_LEAD }
  public enum Timing { NOT_LEADING, RETURN_AVAILABLE, CASH_OR_RETURN, WAIT_FOR_EVIDENCE }
  public enum Comparison { AGREES, CONFLICT, ABSTAINS, CANDIDATE_BLOCKED }

  public record ReturnTarget(Suit suit, List<Source> evidence, boolean ordinaryReturnAvailable,
      boolean publicTopRunSpent, boolean possibleEnemyRuff, boolean declarerPubliclyVoid) {
    public ReturnTarget { evidence = List.copyOf(evidence); }
  }

  public record Tempo(Timing timing, List<Action> independentWins,
      List<Suit> possibleSideShedding, boolean jokerCallExposure,
      boolean keepsMighty, boolean keepsJoker, boolean declarerMightyPossible,
      boolean declarerJokerPossible) {
    public Tempo {
      independentWins = List.copyOf(independentWins);
      possibleSideShedding = List.copyOf(possibleSideShedding);
    }
  }

  public record Frame(Handoff handoff, List<Hypothesis> hypotheses,
      List<ReturnTarget> targets, Tempo tempo, List<Action> supported) {
    public Frame {
      hypotheses = List.copyOf(hypotheses);
      targets = List.copyOf(targets);
      supported = List.copyOf(supported);
    }
  }

  public static Frame inspect(View v, PlayFacts facts, List<Action> legal) {
    if (v.role() != Role.FRIEND) throw new IllegalArgumentException("Friend observation required");
    var trump = v.contract().trump();
    var mighty = Rules.mighty(trump);
    var named = v.friendSelection() instanceof CardFriend f ? f.card() : null;
    var declarer = v.context().declarer();
    var history = v.context().history();
    var hypotheses = EnumSet.noneOf(Hypothesis.class);
    var supported = new ArrayList<Action>();
    var handoff = Handoff.NOT_ON_THIS_TRICK;
    if (!v.trick().isEmpty()) {
      handoff = Handoff.UNCERTAIN;
      var lead = v.trick().get(0);
      var winner = facts.currentWinner().orElseThrow();
      var winning = facts.winningActions();
      var holdingTurn = winner.seat().equals(declarer);
      if (lead.seat().equals(declarer) && lead.action() instanceof StandardPlay p && !p.call()) {
        var c = p.card();
        var namedWin = legal.stream().filter(a -> a.card().equals(named))
            .filter(winning::contains).findFirst();
        boolean low = c.points() == 0;
        boolean ordinaryNamedSuit = named instanceof StandardCard n
            && !n.equals(mighty) && n.suit() == c.suit();
        if (low && ordinaryNamedSuit && namedWin.isPresent()) {
          hypotheses.add(Hypothesis.NAMED_CALL);
          hypotheses.add(Hypothesis.PROMOTE_MAIN);
          handoff = Handoff.TAKE;
          supported.add(namedWin.get());
        } else if (low) {
          hypotheses.add(Hypothesis.CONCEDE);
          if (Joker.INSTANCE.equals(named) || mighty.equals(named)) {
            hypotheses.add(Hypothesis.NAMED_CALL);
            hypotheses.add(Hypothesis.SPEND_SPECIAL);
          }
        }
        // An honor lead can probe the rank above it even when a cheap lead was possible.
        // The location check is possibility, never the declarer's actual hand.
        if (c.rank().value() >= Rank.JACK.value()
            && c.rank() != Rank.ACE && !c.equals(mighty)) {
          boolean higher = facts.cards().outsideCards().stream()
              .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
              .anyMatch(h -> h.suit() == c.suit() && !h.equals(mighty)
                  && h.rank().value() > c.rank().value()
                  && facts.locations().possibleHolders(h).stream()
                      .anyMatch(s -> !facts.teams().isAlly(s)));
          boolean cheaperPossible = facts.cards().outsideCards().stream()
              .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
              .anyMatch(h -> h.suit() == c.suit() && h.points() == 0
                  && facts.locations().possibleHolders(h).contains(declarer));
          if (higher) {
            hypotheses.add(Hypothesis.REMOVE_HIGHER);
            hypotheses.add(Hypothesis.PROMOTE_MAIN);
            if (holdingTurn && cheaperPossible && !ordinaryNamedSuit) handoff = Handoff.KEEP;
          }
        }
        if (holdingTurn && !low && handoff != Handoff.TAKE) {
          hypotheses.add(Hypothesis.KEEP_LEAD);
          if (c.rank() == Rank.ACE || facts.isSecured(winner)) handoff = Handoff.KEEP;
        }
      }
      if (handoff == Handoff.KEEP)
        legal.stream().filter(a -> !winning.contains(a)).forEach(supported::add);
    }

    var sources = new LinkedHashMap<Suit, EnumSet<Source>>();
    PublicContractHistory.suitOf(trump).ifPresent(s -> add(sources, s, Source.TRUMP_CONTRACT));
    FriendSupportIntent.returnSuit(v).ifPresent(s -> add(sources, s, Source.PUBLIC_RETURN_SIGNAL));
    FriendSupportIntent.supportedSuit(v).ifPresent(s -> add(sources, s, Source.COMPLETED_SUPPORT));
    PublicContractHistory.awardedFullNoTrumpSuit(
        v.context().contractHistory(), v.context().auction(), declarer)
        .ifPresent(s -> add(sources, s, Source.AWARDED_FULL));
    if (trump == Trump.NO_TRUMP) {
      PublicContractHistory.suitsMostRecentFirst(v.context().contractHistory())
          .forEach(s -> add(sources, s, Source.PUBLIC_RETURN_SIGNAL));
    }
    if (named instanceof StandardCard n && !n.equals(mighty))
      add(sources, n.suit(), Source.NAMED_CARD);
    for (int i = history.size() - 1; i >= 0; i--) {
      var lead = history.get(i).cards().get(0);
      if (lead.seat().equals(declarer) && lead.action() instanceof StandardPlay p && !p.call()) {
        add(sources, p.card().suit(), Source.LAST_DECLARER_LEAD);
        break;
      }
    }

    var targets = new ArrayList<ReturnTarget>();
    for (var e : sources.entrySet()) {
      var suit = e.getKey();
      boolean returnable = v.hand().stream().anyMatch(c -> c instanceof StandardCard sc
          && sc.suit() == suit && !sc.equals(mighty));
      boolean spent = trump == Trump.NO_TRUMP
          && NoTrumpExtraSupport.cashedBefore(v, history.size(), suit);
      boolean ruff = trump != Trump.NO_TRUMP && !trump.matches(suit)
          && v.context().playOrder().seats().stream()
              .filter(s -> !facts.teams().isAlly(s))
              .anyMatch(s -> facts.cards().isVoid(s, suit)
                  && PublicContractHistory.suitOf(trump)
                      .map(t -> facts.locations().countRange(s, t).maximum() > 0).orElse(false));
      targets.add(new ReturnTarget(suit, List.copyOf(e.getValue()), returnable, spent, ruff,
          facts.cards().isVoid(declarer, suit)));
    }
    var independent = v.trick().isEmpty()
        ? legal.stream().filter(a -> a instanceof StandardPlay p && !p.call())
            .filter(a -> !a.card().equals(mighty))
            .filter(facts::isMasterLead).toList()
        : List.<Action>of();
    if (!independent.isEmpty()) hypotheses.add(Hypothesis.EXTRA_WIN);
    var shedding = independent.stream().map(a -> ((StandardCard) a.card()).suit()).distinct()
        .filter(s -> facts.cards().isVoid(declarer, s)).toList();
    boolean joker = v.hand().contains(Joker.INSTANCE);
    var gun = Rules.gun(trump);
    boolean callExposure = joker && facts.cards().outsideCards().contains(gun)
        && facts.locations().possibleHolders(gun).stream().anyMatch(s -> !facts.teams().isAlly(s));
    boolean declarerMighty = facts.cards().outsideCards().contains(mighty)
        && facts.locations().possibleHolders(mighty).contains(declarer);
    boolean declarerJoker = facts.cards().outsideCards().contains(Joker.INSTANCE)
        && facts.locations().possibleHolders(Joker.INSTANCE).contains(declarer);
    var feasible = targets.stream().filter(ReturnTarget::ordinaryReturnAvailable)
        .filter(t -> !t.publicTopRunSpent() && !t.possibleEnemyRuff()
            && (!t.declarerPubliclyVoid() || declarerMighty || declarerJoker)).toList();
    // A master of the requested suit can cash and return in the very same action.
    boolean canCashInstead = independent.stream().anyMatch(a -> feasible.stream()
        .anyMatch(t -> ((StandardCard) a.card()).suit() != t.suit()));
    var timing = !v.trick().isEmpty() ? Timing.NOT_LEADING :
        canCashInstead ? Timing.CASH_OR_RETURN :
        feasible.size() == 1 && !callExposure ? Timing.RETURN_AVAILABLE : Timing.WAIT_FOR_EVIDENCE;
    if (timing == Timing.RETURN_AVAILABLE) {
      var target = feasible.get(0);
      // A historical bid alone or the last led suit alone is not an action recommendation.
      if (target.evidence().contains(Source.COMPLETED_SUPPORT)) {
        legal.stream().filter(a -> a instanceof StandardPlay p && !p.call()
            && p.card().suit() == target.suit() && !p.card().equals(mighty)).forEach(supported::add);
      }
    }
    return new Frame(handoff, List.copyOf(hypotheses), targets,
        new Tempo(timing, independent, shedding, callExposure, v.hand().contains(mighty), joker,
            declarerMighty, declarerJoker), supported);
  }

  public static Comparison compare(Frame frame, List<Action> policyCandidates, Action selected) {
    if (frame.supported().isEmpty()) return Comparison.ABSTAINS;
    if (frame.supported().stream().noneMatch(policyCandidates::contains))
      return Comparison.CANDIDATE_BLOCKED;
    return frame.supported().contains(selected) ? Comparison.AGREES : Comparison.CONFLICT;
  }

  private static void add(Map<Suit, EnumSet<Source>> targets, Suit suit, Source source) {
    targets.computeIfAbsent(suit, ignored -> EnumSet.noneOf(Source.class)).add(source);
  }
}
