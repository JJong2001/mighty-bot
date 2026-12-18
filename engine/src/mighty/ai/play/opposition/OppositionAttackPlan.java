package mighty.ai.play.opposition;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import mighty.ai.play.CardLocationInference.CountRange;
import mighty.ai.play.CardLocationInference.VoidEvidence;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.ai.play.TrickContinuation;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Compares tactical lines using only the current observer's public inference. */
final class OppositionAttackPlan {
  private OppositionAttackPlan() {}

  private static final boolean TRIAL_HANDOFF =
      Boolean.getBoolean("mighty.experimental.oppositionGuardHandoff");

  enum Phase { SET_CONTRACT, INCREASE_MARGIN }

  record Target(int pointsNeeded, int captured, int tricksLeft, CountRange declarerTrumps,
                CountRange declarerNonTrumps) {
    Phase phase() {
      return pointsNeeded > 0 ? Phase.SET_CONTRACT : Phase.INCREASE_MARGIN;
    }

    static Target from(View view, PlayFacts facts) {
      var resources = facts.locations().remainingResources(view.context().declarer());
      int pointsNeeded = ContractFailurePressure.pointsToDefeat(view, facts);
      return new Target(pointsNeeded, 21 - view.contract().points() - pointsNeeded,
          TrickNumber.LAST - view.trickNumber().value() + 1,
          resources.trumps(), resources.nonTrumps());
    }
  }

  /** A known point that already makes the contract fail is not spent on speculation. */
  static Optional<PlayDecision> secureSet(View view, PlayFacts facts, List<Action> legal) {
    if (view.context().friendStatus() instanceof UnrevealedFriend) return Optional.empty();
    int needed = ContractFailurePressure.pointsToDefeat(view, facts);
    if (needed <= 0 || needed > facts.trickPoints() + 1) return Optional.empty();
    var before = facts.currentWinner();
    // If several honor leads can be spent, avoid turning a late point guard
    // into a one-trick calculation; let the established multi-turn choices compare them.
    if (before.isEmpty() && view.hand().size() <= 2
        && legal.stream().filter(a -> a.card().points() > 0).map(Action::card).distinct().count() > 1) {
      return Optional.empty();
    }
    return legal.stream().filter(a -> a instanceof StandardPlay p && !p.call())
        .filter(a -> facts.trickPoints() + a.card().points() >= needed)
        .filter(a -> {
          if (before.isEmpty()) return facts.isMasterLead(a);
          var winning = facts.winningActions().contains(a);
          return winning ? facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), a))
              : facts.isAllyTrickSecured();
        })
        .min(Comparator.comparing((Action a) -> a.card().equals(Rules.mighty(view.contract().trump())))
            .thenComparing(a -> !facts.allyWinning() || facts.winningActions().contains(a))
            .thenComparingInt(a -> PlaySupport.cost(a, view)))
        .map(a -> new PlayDecision(a, "확정 승구에서 필요한 점수를 확보해 공약 실패를 확정합니다.", true));
  }

  record SeatPressure(boolean allyCanLoadBehind, boolean friendMayTakeBefore,
                      boolean alliedWinnerIfPassed, boolean declarerCanRecoverWithSpecial) {}

  static SeatPressure seatPressure(View view, PlayFacts facts, StandardPlay lead,
                                   TrickContinuation continuation) {
    var declarer = view.context().declarer();
    var order = view.context().playOrder();
    var after = new ArrayList<Seat>();
    for (var seat = order.nextAfter(view.self()); !seat.equals(view.self());
        seat = order.nextAfter(seat)) after.add(seat);
    int actor = after.indexOf(declarer);
    var conditions = Rules.conditionsFor(view.contract().trump(), view.trickNumber(), lead);
    var friend = facts.teams().friendSeat();
    int strength = Rules.strength(lead.card(), conditions);
    boolean friendBefore = friend.filter(s -> after.indexOf(s) >= 0 && after.indexOf(s) < actor)
        .filter(s -> facts.cards().outsideCards(lead.card().suit()).stream()
            .filter(c -> Rules.strength(c, conditions) > strength && facts.isSuitTop(c))
            .anyMatch(c -> facts.locations().guaranteedInHand(s, c)))
        .isPresent();
    boolean alliedCover = facts.isMasterLead(lead)
        || continuation.alliedLeadAfter(lead).filter(p -> !p.counterRisk())
            .filter(p -> facts.locations().guaranteedInHand(p.ally(), p.control()) || p.ruff() && p.voidEvidence() != VoidEvidence.NONE)
            .isPresent();
    // A point behind matters if an ally can legally submit it, not just because the seat exists.
    boolean load = after.subList(actor + 1, after.size()).stream()
        .filter(facts.teams()::isAlly)
        .anyMatch(seat -> facts.cards().outsideCards().stream().anyMatch(card ->
            card.points() > 0 && !card.equals(Rules.mighty(view.contract().trump()))
            && !facts.cards().isDesignatedFriendCard(card)
            && facts.locations().mayPlay(seat, card, conditions)));
    boolean special = List.of(Rules.mighty(view.contract().trump()), Joker.INSTANCE).stream()
        .anyMatch(c -> Rules.strength(c, conditions) > strength
            && facts.locations().mayPlay(declarer, c, conditions));
    return new SeatPressure(load, friendBefore, alliedCover, special);
  }

  record SideLine(StandardPlay action, SeatPressure seats, boolean repeatedRuff, boolean guarded,
                  int heldLength, boolean cycled, boolean possibleFriendControl, boolean friendControl, boolean masterWithoutRuff) {
    boolean threatensRuff() {
      return !guarded && !friendControl && !seats.friendMayTakeBefore()
          && !seats.declarerCanRecoverWithSpecial()
          && (action.card().points() > 0 && masterWithoutRuff
              || seats.allyCanLoadBehind() && seats.alliedWinnerIfPassed());
    }
  }

  static Optional<PlayDecision> repeatVoid(View view, PlayFacts facts, List<Action> ordinary) {
    if (view.contract().trump() == Trump.NO_TRUMP
        || view.context().history().isEmpty()
        || view.context().friendStatus() instanceof UnrevealedFriend) return Optional.empty();
    var declarer = view.context().declarer();
    var trumps = facts.cards().trumps();
    var target = Target.from(view, facts);
    if (target.tricksLeft() < 2 || target.declarerTrumps().maximum() == 0
        || trumps.own().isEmpty()
        || target.declarerTrumps().minimum() == 0 && trumps.expectedCount(declarer, facts) < 0.5) {
      return Optional.empty();
    }
    var trump = view.contract().trump();
    var mighty = Rules.mighty(trump);
    var continuation = new TrickContinuation(view, facts);
    var defense = new DeclarerPressure(view, facts);
    var cycled = new EnumMap<Suit, Boolean>(Suit.class);
    for (var trick : view.context().history()) {
      var suit = Rules.conditionsFor(trump, trick.number(), trick.cards().get(0).action()).leadSuit();
      if (suit == null || trump.matches(suit)) continue;
      boolean ruffed = trick.cards().stream().anyMatch(p ->
          p.seat().equals(declarer) && p.action().card() instanceof StandardCard c
          && !c.equals(mighty) && trump.matches(c.suit()));
      cycled.merge(suit, ruffed, Boolean::logicalOr);
    }
    var lines = ordinary.stream().filter(a -> a instanceof StandardPlay p && !p.call())
        .map(StandardPlay.class::cast)
        .filter(p -> facts.locations().voidEvidence(declarer, p.card().suit()) != VoidEvidence.NONE)
        .map(p -> {
          Suit suit = p.card().suit();
          var next = continuation.opposingLeadAfter(p)
              .filter(l -> !l.ally().equals(declarer) && !l.counterRisk());
          boolean friendControl = next.filter(l -> facts.locations().guaranteedInHand(l.ally(), l.control())
              && (!l.ruff() || l.voidEvidence() != VoidEvidence.NONE)).isPresent();
          return new SideLine(p, seatPressure(view, facts, p, continuation),
              cycled.getOrDefault(suit, false), defense.defense(p.card()),
              facts.locations().countRange(view.self(), suit).maximum(),
              cycled.containsKey(suit), next.isPresent(), friendControl, facts.isSuitTop(p.card()));
        }).filter(line -> line.threatensRuff() || !line.guarded() && !line.friendControl()
            && !line.seats().friendMayTakeBefore() && !line.seats().declarerCanRecoverWithSpecial()
            && line.repeatedRuff() && line.seats().allyCanLoadBehind())
        .filter(line -> line.repeatedRuff() || line.cycled() || line.heldLength() == 1)
        .toList();

    // A low card preserves the top only when the seats can create pressure or retain control.
    return lines.stream().min(Comparator
        .comparing((SideLine line) -> !line.repeatedRuff())
        .thenComparing(line -> target.phase() == Phase.SET_CONTRACT
            && line.action().card().points() < target.pointsNeeded())
        .thenComparing(line -> line.possibleFriendControl() && !line.seats().alliedWinnerIfPassed())
        .thenComparing(line -> !(line.action().card().points() == 0
            && line.seats().allyCanLoadBehind() && line.repeatedRuff()))
        .thenComparing(line -> line.action().card().points() == 0
            && !line.seats().alliedWinnerIfPassed())
        .thenComparing(line -> !line.seats().alliedWinnerIfPassed()
            && !line.masterWithoutRuff())
        .thenComparing(line -> !line.cycled())
        .thenComparingInt(SideLine::heldLength)
        .thenComparingInt(line -> PlaySupport.cost(line.action(), view)))
        .map(line -> new PlayDecision(line.action(), line.repeatedRuff()
            ? "같은 무문양을 다시 공격해 주공에게 기루 사용을 요구합니다."
            : "주공의 무문양과 뒤 야당의 점수·회수 가능성을 함께 이용합니다.", true));
  }

  /** An ally's supported honor can supply today's point while our top remains a catcher. */
  static Optional<PlayDecision> handoffLead(View view, PlayFacts facts, List<Action> side,
                                            TrickContinuation continuation) {
    if (!TRIAL_HANDOFF || view.context().friendStatus() instanceof UnrevealedFriend || view.trickNumber().isLast())
      return Optional.empty();
    var target = Target.from(view, facts);
    if (target.phase() == Phase.SET_CONTRACT && target.pointsNeeded() == 1)
      return Optional.empty();
    var defense = new DeclarerPressure(view, facts);
    var declarer = view.context().declarer();
    return side.stream().filter(a -> a instanceof StandardPlay p && !p.call() && p.card().points() == 0)
        .map(StandardPlay.class::cast)
        .filter(low -> side.stream().anyMatch(a -> a instanceof StandardPlay top && !top.call()
            && top.card().suit() == low.card().suit() && top.card().points() > 0
            && facts.isSuitTop(top.card()) && defense.defense(top.card())))
        .filter(low -> continuation.alliedLeadAfter(low).filter(l -> !l.counterRisk() && !l.ruff())
            .filter(l -> l.control().points() > 0
                && convincingOwnHolder(facts, l.ally(), l.control()))
            .filter(l -> {
              var c = Rules.conditionsFor(view.contract().trump(), view.trickNumber(), low);
              return facts.cards().outsideCards().stream().noneMatch(card ->
                  Rules.strength(card, c) > Rules.strength(l.control(), c)
                      && view.context().playOrder().seats().stream().filter(s -> !facts.teams().isAlly(s))
                          .anyMatch(s -> facts.locations().mayPlay(s, card, c)));
            })
            .filter(l -> facts.locations().possiblePointCards(declarer, low.card().suit()).stream()
                .anyMatch(c -> !c.equals(l.control())))
            .isPresent())
        .min(Comparator.comparingInt(a -> PlaySupport.cost(a, view)))
        .map(a -> new PlayDecision(a,
            "동료의 상위로 점수와 선을 넘기고 주공의 후속 점수를 잡을 탑을 남깁니다.", true));
  }

  /** Duck an otherwise secured cover only to a publicly attributable ally and a live catcher. */
  static Optional<PlayDecision> yieldToAlly(View view, PlayFacts facts, List<Action> legal,
                                            Action cover) {
    if (!TRIAL_HANDOFF || view.context().friendStatus() instanceof UnrevealedFriend || view.trickNumber().isLast()
        || !(cover.card() instanceof StandardCard top)
        || top.suit() != facts.conditions().leadSuit()
        || view.contract().trump().matches(top.suit())
        || !facts.isSuitTop(top) || !new DeclarerPressure(view, facts).defense(top)
        || !facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), cover))) {
      return Optional.empty();
    }
    var relief = new TrickContinuation(view, facts).alliedFollowBehind()
        .filter(f -> facts.remainingSeats().stream().filter(seat -> !facts.teams().isAlly(seat))
            .noneMatch(seat -> facts.cards().outsideCards().stream().anyMatch(c ->
                Rules.strength(c, facts.conditions()) > Rules.strength(f.card(), facts.conditions())
                    && facts.locations().mayPlay(seat, c, facts.conditions()))))
                .filter(f -> convincingOwnHolder(facts, f.seat(), f.card()));
    if (relief.isEmpty()) return Optional.empty();
    var pick = relief.get();
    var target = Target.from(view, facts);
    if (target.phase() == Phase.SET_CONTRACT
        && facts.trickPoints() + top.points() >= target.pointsNeeded()) return Optional.empty();
    if (facts.locations().possiblePointCards(view.context().declarer(), top.suit()).stream()
        .noneMatch(c -> !c.equals(pick.card()))) return Optional.empty();
    return facts.passingActions(legal).stream()
        .filter(a -> a instanceof StandardPlay p && !p.call() && p.card().suit() == top.suit()
            && p.card().points() == 0)
        .min(Comparator.comparingInt(a -> PlaySupport.cost(a, view)))
        .map(a -> new PlayDecision(a, "동료의 확인 가능한 승구에 선을 넘기고 주공의 후속 점수를 잡을 상위를 보존합니다.", true));
  }

  private static boolean convincingOwnHolder(PlayFacts facts, Seat seat, Card control) {
    var location = facts.locations();
    if (location.guaranteedInHand(seat, control)) return true;
    double support = location.behavioralWeight(seat, control);
    double other = location.possibleHolders(control).stream().filter(s -> !s.equals(seat))
        .mapToDouble(s -> location.behavioralWeight(s, control)).sum();
    return support > other;
  }
}