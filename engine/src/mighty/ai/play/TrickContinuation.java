package mighty.ai.play;

import java.util.*;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 현재 선두 이후의 간 가능성과 지원 후 남는 통제를 구분합니다. 상대 실제 패는 읽지 않습니다. */
public final class TrickContinuation {
  public record RuffOpportunity(
      Seat seat, StandardCard card, boolean knownVoid, double ownershipWeight) {}

  private final View view;
  private final PlayFacts facts;
  private final Map<mighty.game.action.Action, Optional<LeadOpportunity>> leadOutlooks =
      new HashMap<>();

  public TrickContinuation(View view, PlayFacts facts) {
    this.view = view;
    this.facts = facts;
  }

  public Optional<RuffOpportunity> alliedRuffBehind() {
    return alliedRuffBehind(card -> true);
  }

  public Optional<RuffOpportunity> alliedRuffBehind(java.util.function.Predicate<StandardCard> eligible) {
    if (view.trick().isEmpty()
        || view.contract().trump() == Trump.NO_TRUMP
        || view.contract().trump().matches(facts.conditions().leadSuit())) return Optional.empty();
    var winner = facts.currentWinner().orElseThrow();
    int strength = Rules.strength(winner.action().card(), facts.conditions());
    List<RuffOpportunity> opportunities = new ArrayList<>();
    for (var trump : facts.cards().trumps().outside()) {
      if (!eligible.test(trump) || trump.equals(Rules.mighty(view.contract().trump()))
          || Rules.strength(trump, facts.conditions()) <= strength) continue;
      var weights = facts.cards().trumps().ownerProbabilities(trump, facts);
      for (var seat : facts.remainingSeats()) {
        if (!facts.teams().isAlly(seat) || !facts.locations().possibleHolders(trump).contains(seat))
          continue;
        boolean voidKnown =
            facts.locations().voidEvidence(seat, facts.conditions().leadSuit())
                != CardLocationInference.VoidEvidence.NONE;
        boolean shortSignal =
            facts.locations().cheapAlternativeUnlikely(seat, facts.conditions().leadSuit());
        double weight = weights.getOrDefault(seat, 0.0);
        // 무문양이면 가능한 간을 검토하고, 무문양도 모르면 기루 위치 근거가 우세할 때만 검토합니다.
        if ((!voidKnown && !shortSignal) || weight <= 0 || enemyCanOvertakeAfter(seat, trump))
          continue;
        opportunities.add(new RuffOpportunity(seat, trump, voidKnown, weight));
      }
    }
    return opportunities.stream()
        .max(
            Comparator.comparing(RuffOpportunity::knownVoid)
                .thenComparingDouble(RuffOpportunity::ownershipWeight));
  }

  /** 뒤 아군의 합법 승리 가능성입니다. 실제 보유나 확정 승리를 뜻하지 않습니다. */
  public record FollowOpportunity(
      Seat seat,
      StandardCard card,
      boolean onlyAlliedCandidates,
      boolean alliedEvidenceDominates) {}

  public Optional<FollowOpportunity> alliedTrumpFollowBehind() {
    if (!view.contract().trump().matches(facts.conditions().leadSuit())) return Optional.empty();
    return alliedFollowBehind();
  }

  public Optional<FollowOpportunity> alliedFollowBehind() {
    if (view.trick().isEmpty()) return Optional.empty();
    int strength =
        Rules.strength(facts.currentWinner().orElseThrow().action().card(), facts.conditions());
    return facts.cards().outsideCards(facts.conditions().leadSuit()).stream()
        .filter(card -> !card.equals(Rules.mighty(view.contract().trump())))
        .filter(card -> Rules.strength(card, facts.conditions()) > strength)
        .flatMap(
            card ->
                facts.remainingSeats().stream()
                    .filter(facts.teams()::isAlly)
                    .filter(seat -> facts.locations().possibleHolders(card).contains(seat))
                    .filter(seat -> !enemyCanOvertakeAfter(seat, card))
                    .map(
                        seat ->
                            new FollowOpportunity(
                                seat,
                                card,
                                facts.locations().possibleHolders(card).stream()
                                    .allMatch(facts.teams()::isAlly),
                                alliedFollowEvidence(card))))
        .max(
            Comparator.comparing(FollowOpportunity::onlyAlliedCandidates)
                .thenComparingInt(r -> r.card().rank().value()));
  }

  private boolean alliedFollowEvidence(StandardCard card) {
    Map<Seat, Double> weights;
    if (view.contract().trump().matches(card.suit()))
      weights = facts.cards().trumps().ownerProbabilities(card, facts);
    else {
      weights = new HashMap<>();
      for (var seat : facts.locations().possibleHolders(card))
        weights.put(seat, facts.locations().behavioralWeight(seat, card));
    }
    double behind =
        weights.entrySet().stream()
            .filter(
                e ->
                    facts.remainingSeats().contains(e.getKey()) && facts.teams().isAlly(e.getKey()))
            .mapToDouble(Map.Entry::getValue)
            .sum();
    double other =
        weights.entrySet().stream()
            .filter(
                e ->
                    !facts.remainingSeats().contains(e.getKey())
                        || !facts.teams().isAlly(e.getKey()))
            .mapToDouble(Map.Entry::getValue)
            .sum();
    return behind > other && behind > 0;
  }

  /** 현재 선출에서 간할 수 있는가와 기루를 가질 수 있는가를 분리합니다. */
  public boolean credibleRuff(Seat seat, Suit suit) {
    if (view.contract().trump() == Trump.NO_TRUMP || view.contract().trump().matches(suit))
      return false;
    Suit trump =
        mighty.game.bidding.PublicContractHistory.suitOf(view.contract().trump()).orElseThrow();
    if (facts.locations().countRange(seat, trump).maximum() == 0
        || facts.locations().countRange(seat, suit).minimum() > 0) return false;
    return facts.locations().voidEvidence(seat, suit) != CardLocationInference.VoidEvidence.NONE
        || facts.locations().cheapAlternativeUnlikely(seat, suit);
  }

  public boolean enemyRuffRisk(Suit suit) {
    return view.context().playOrder().seats().stream()
        .filter(seat -> !facts.teams().isAlly(seat))
        .anyMatch(seat -> credibleRuff(seat, suit));
  }

  public boolean enemyRuffPossible(Suit suit) {
    if (view.contract().trump() == Trump.NO_TRUMP || view.contract().trump().matches(suit))
      return false;
    Suit trump =
        mighty.game.bidding.PublicContractHistory.suitOf(view.contract().trump()).orElseThrow();
    return view.context().playOrder().seats().stream()
        .filter(seat -> !facts.teams().isAlly(seat))
        .anyMatch(
            seat ->
                facts.locations().countRange(seat, suit).minimum() == 0
                    && facts.locations().countRange(seat, trump).maximum() > 0);
  }

  public record LeadOpportunity(
      Seat ally,
      StandardCard control,
      boolean ruff,
      CardLocationInference.VoidEvidence voidEvidence,
      boolean strategicShort,
      boolean counterRisk) {}

  /** 선출 후보를 놓고 뒤 아군의 승리 수단과 그 이후 역전 수단을 같은 순서로 확인합니다. */
  public Optional<LeadOpportunity> alliedLeadAfter(mighty.game.action.Action lead) {
    return leadOutlooks.computeIfAbsent(lead, this::computeAlliedLeadAfter);
  }

  private Optional<LeadOpportunity> computeAlliedLeadAfter(mighty.game.action.Action lead) {
    return computeLeadAfter(lead, true);
  }

  /** 같은 공개 근거로 상대의 일반 승리·간 연결도 검토합니다. 실제 보유 확정은 아닙니다. */
  public Optional<LeadOpportunity> opposingLeadAfter(mighty.game.action.Action lead) {
    return computeLeadAfter(lead, false);
  }

  private Optional<LeadOpportunity> computeLeadAfter(
      mighty.game.action.Action lead, boolean allied) {
    if (!view.trick().isEmpty() || !(lead.card() instanceof StandardCard ordinary))
      return Optional.empty();
    var conditions = Rules.conditionsFor(view.contract().trump(), view.trickNumber(), lead);
    List<Seat> after = new ArrayList<>();
    for (Seat seat = view.context().playOrder().nextAfter(view.self());
        !seat.equals(view.self());
        seat = view.context().playOrder().nextAfter(seat)) after.add(seat);
    List<LeadOpportunity> options = new ArrayList<>();
    for (Seat ally : after) {
      if (facts.teams().isAlly(ally) != allied) continue;
      boolean signal = facts.locations().cheapAlternativeUnlikely(ally, ordinary.suit());
      var evidence = facts.locations().voidEvidence(ally, ordinary.suit());
      for (Card candidate : facts.cards().outsideCards()) {
        if (!(candidate instanceof StandardCard control)
            || candidate.equals(Rules.mighty(view.contract().trump()))
            || !facts.locations().possibleHolders(candidate).contains(ally)) continue;
        boolean ruff =
            !view.contract().trump().matches(ordinary.suit())
                && view.contract().trump().matches(control.suit());
        boolean follow = control.suit() == ordinary.suit() && facts.isSuitTop(control);
        if (!(ruff && credibleRuff(ally, ordinary.suit())
            || follow
                && (signal
                    || facts.locations().possibleHolders(control).equals(Set.of(ally))
                    || facts.locations().suggestedHolders(control).contains(ally)))) continue;
        if (Rules.strength(control, conditions) <= Rules.strength(lead.card(), conditions))
          continue;
        boolean counter = false;
        for (Seat enemy : after.subList(after.indexOf(ally) + 1, after.size())) {
          if (facts.teams().isAlly(enemy) == allied) continue;
          for (Card higher : facts.cards().outsideCards()) {
            if (Rules.strength(higher, conditions) <= Rules.strength(control, conditions)
                || !facts.locations().mayPlay(enemy, higher, conditions)) continue;
            counter = true;
          }
        }
        options.add(new LeadOpportunity(ally, control, ruff, evidence, signal, counter));
      }
    }
    return options.stream()
        .max(
            Comparator.comparing((LeadOpportunity o) -> !o.counterRisk())
                .thenComparing(o -> o.voidEvidence() != CardLocationInference.VoidEvidence.NONE));
  }

  private boolean canFollowOrRuff(Seat seat, Card card, Suit lead) {
    return facts.locations().mayPlay(seat, card, facts.conditions());
  }

  private boolean enemyCanOvertakeAfter(Seat actor, Card card) {
    var remaining = facts.remainingSeats();
    int strength = Rules.strength(card, facts.conditions());
    return remaining.subList(remaining.indexOf(actor) + 1, remaining.size()).stream()
        .filter(s -> !facts.teams().isAlly(s))
        .anyMatch(
            s ->
                facts.cards().outsideCards().stream()
                    .anyMatch(
                        c ->
                            Rules.strength(c, facts.conditions()) > strength
                                && facts.locations().possibleHolders(c).contains(s)
                                && canFollowOrRuff(s, c, facts.conditions().leadSuit())));
  }

  /** 이후 적 선출을 가정할 때 자기 결장·남은 기루와 뒤 오버간 가능성을 함께 봅니다. */
  public boolean canRetainOwnRuff(Suit suit, mighty.game.action.Action spent) {
    if (view.contract().trump() == Trump.NO_TRUMP
        || view.contract().trump().matches(suit)
        || facts.locations().countRange(view.self(), suit).maximum() > 0) return false;
    var conditions =
        new mighty.game.rule.TrickConditions(
            view.contract().trump(),
            suit,
            new mighty.game.TrickNumber(
                Math.min(mighty.game.TrickNumber.LAST, view.trickNumber().value() + 1)),
            false);
    for (var leader : view.context().playOrder().seats()) {
      if (facts.teams().isAlly(leader) || facts.locations().countRange(leader, suit).maximum() == 0)
        continue;
      // 앞자리의 선간과 뒷자리의 오버간을 모두 보되, 가능한 위협만으로 기회를 없다고 확정하지 않습니다.
      var after =
          view.context().playOrder().seats().stream()
              .filter(seat -> !seat.equals(leader) && !seat.equals(view.self()))
              .toList();
      for (var c : view.hand()) {
        if (!(c instanceof StandardCard trump)
            || !view.contract().trump().matches(trump.suit())
            || spent != null && spent.card().equals(c)) continue;
        boolean counter =
            after.stream()
                .filter(seat -> !facts.teams().isAlly(seat))
                .anyMatch(
                    seat ->
                        facts.cards().outsideCards().stream()
                            .anyMatch(
                                higher ->
                                    Rules.strength(higher, conditions)
                                            > Rules.strength(c, conditions)
                                        && facts.locations().mayPlay(seat, higher, conditions)
                                        && facts
                                            .locations()
                                            .possibleHolders(higher)
                                            .equals(Set.of(seat))
                                        && facts.locations().countRange(seat, suit).maximum()
                                            == 0));
        if (!counter) return true;
      }
    }
    return false;
  }

  /** 이미 두 점 이상 걸린 동료 승리에 마지막 일반 탑까지 실어 주공의 다음 점수 탑을 만들지 않습니다. */
  public boolean spendsLastPointGuard(StandardCard card) {
    if (view.trick().isEmpty()
        || !facts.allyWinning()
        || facts.trickPoints() < 2
        || card.equals(Rules.mighty(view.contract().trump()))
        || card.suit() != facts.conditions().leadSuit()
        || !facts.isSuitTop(card)) return false;
    boolean hasOtherControl =
        view.hand().stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .anyMatch(c -> !c.equals(card) && c.suit() == card.suit() && facts.isSuitTop(c));
    return !hasOtherControl
        && !facts.locations().possiblePointCards(view.context().declarer(), card.suit()).isEmpty();
  }

  /** 7·8구에는 누가 선을 잡아도 이후 모든 구를 야당이 이기는 경우만 비교합니다. */
  PlayDecision cashTrumpBeforeOpponentSweep(PlayDecision selected, List<Action> legal) {
    int remainingTricks = TrickNumber.LAST - view.trickNumber().value();
    if (remainingTricks < 2
        || remainingTricks > 3
        || !facts.remainingSeats().isEmpty()
        || !(view.context().friendStatus() instanceof RevealedFriend friend)) return selected;
    var trump = view.contract().trump();
    var mighty = Rules.mighty(trump);
    if (view.hand().contains(mighty) || view.hand().contains(Joker.INSTANCE)
        || facts.cards().outsideCards().contains(mighty)
        || facts.cards().outsideCards().contains(Joker.INSTANCE)) return selected;
    var outside = facts.cards().trumps().outside();
    int alliedTop =
        java.util.stream.Stream.concat(
                facts.cards().trumps().own().stream(),
                outside.stream().filter(c -> facts.locations().possibleHolders(c).contains(friend.seat())))
            .mapToInt(c -> c.rank().value())
            .max().orElse(0);
    boolean enemySweep = view.context().playOrder().seats().stream()
        .filter(seat -> !facts.teams().isAlly(seat))
        .anyMatch(seat -> outside.stream()
            .filter(c -> c.rank().value() > alliedTop)
            .filter(c -> facts.locations().possibleHolders(c).equals(Set.of(seat)))
            .count() == remainingTricks);
    if (!enemySweep) return selected;
    return legal.stream()
        .filter(a -> a.card() instanceof StandardCard c && trump.matches(c.suit()))
        .filter(a -> a.card().points() > selected.action().card().points())
        .filter(facts.winningActions()::contains)
        .min(Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()))
        .map(a -> new PlayDecision(a,
            "야당의 상위 기루가 이후 모든 구를 이기므로 프렌드가 확보한 구에서 점수 기루를 건집니다.",
            true))
        .orElse(selected);
  }

  /** 마지막 두 번의 강제 제출은 가능한 위치를 유지한 채 같은 배분끼리 비교합니다. */
  public PlayDecision compareForcedFinish(
      PlayDecision selected, java.util.List<mighty.game.action.Action> legal) {
    if (view.hand().size() != 2
        || view.trick().size() != view.context().playOrder().seats().size() - 1
        || view.trickNumber().isLast()
        || view.role() == mighty.game.Role.UNDETERMINED
        || view.context().friendStatus() instanceof mighty.game.friend.UnrevealedFriend
            && view.role() != mighty.game.Role.FRIEND) return selected;
    var candidates =
        PlaySupport.ordinary(legal, view).stream()
            .filter(facts.winningActions()::contains)
            .filter(a -> a.card().points() > selected.action().card().points())
            .toList();
    return preferForcedFinish(selected, candidates,
        "가능한 잔여 위치마다 이번 점수 확보가 최종 팀 득점을 줄이지 않아 승리를 확보합니다.");
  }

  PlayDecision compareJokerTiming(PlayDecision selected, List<Action> legal) {
    if (view.role() != mighty.game.Role.DECLARER || view.hand().size() != 2
        || view.trick().size() != view.context().playOrder().seats().size() - 1
        || view.context().friendStatus() instanceof mighty.game.friend.UnrevealedFriend
        || !view.hand().contains(Joker.INSTANCE)
        || facts.allyWinning() && facts.isSecured(facts.currentWinner().orElseThrow())) return selected;
    var alternative = legal.stream().filter(action -> !action.equals(selected.action()))
        .filter(action -> (action.card() instanceof Joker) != (selected.action().card() instanceof Joker))
        .toList();
    return preferForcedFinish(selected, alternative,
        "가능한 두 구의 배치를 비교해 팀 점수를 더 확보하는 조커 사용 순서를 택합니다.");
  }

  /** 9구 막자리에서는 버림, 동점 카드, 특수카드도 동일한 잔여 배분마다 비교한다. */
  PlayDecision compareAllFinishes(PlayDecision selected, List<Action> legal) {
    if (view.trickNumber().value() != 9 || view.hand().size() != 2
        || view.trick().size() != view.context().playOrder().seats().size() - 1
        || view.context().friendStatus() instanceof mighty.game.friend.UnrevealedFriend
        || view.role() == mighty.game.Role.UNDETERMINED || !legal.contains(selected.action()))
      return selected;
    return preferForcedFinish(selected, legal.stream().filter(a -> !a.equals(selected.action())).toList(),
        "C30 가능한 모든 잔여 배분에서 팀 득점을 유지하고 일부에서 더 얻습니다.");
  }

  private PlayDecision preferForcedFinish(PlayDecision selected, List<Action> candidates, String reason) {
    for (var candidate : candidates) {
      var evidence = new FinishEvidence();
      var seats =
          view.context().playOrder().seats().stream().filter(s -> !s.equals(view.self())).toList();
      compareFinalAssignments(
          seats,
          0,
          new java.util.HashMap<>(),
          new java.util.HashSet<>(),
          selected.action(),
          candidate,
          evidence);
      if (evidence.compared > 0 && !evidence.worse && evidence.better)
        return new PlayDecision(
            candidate,
            selected.reason() + " " + reason,
            true);
    }
    return selected;
  }

  private static final class FinishEvidence {
    int compared;
    boolean worse;
    boolean better;
  }

  private void compareFinalAssignments(
      java.util.List<mighty.game.Seat> seats,
      int index,
      java.util.Map<mighty.game.Seat, mighty.model.Card> assignment,
      java.util.Set<mighty.model.Card> used,
      mighty.game.action.Action baseline,
      mighty.game.action.Action candidate,
      FinishEvidence evidence) {
    if (evidence.worse) return;
    if (index == seats.size()) {
      // 개별 위치가 가능해도 나머지 카드 전부가 묻힐 수 없으면 불가능한 배분이다.
      var owners = new java.util.HashMap<mighty.model.Card, mighty.game.Seat>();
      assignment.forEach((seat, card) -> owners.put(card, seat));
      if (facts.locations().jointOwnership(owners).orElse(0) <= 0) return;
      evidence.compared++;
      int old = finalTeamPoints(baseline, assignment, false),
          next = finalTeamPoints(candidate, assignment, true);
      if (next < old) evidence.worse = true;
      if (next > old) evidence.better = true;
      return;
    }
    var seat = seats.get(index);
    for (var card : facts.cards().outsideCards()) {
      if (used.contains(card) || !facts.locations().possibleHolders(card).contains(seat)) continue;
      boolean fits = true;
      for (Suit suit : Suit.values()) {
        int n =
            card instanceof StandardCard ordinary
                    && !card.equals(Rules.mighty(view.contract().trump()))
                    && ordinary.suit() == suit
                ? 1
                : 0;
        var range = facts.locations().countRange(seat, suit);
        if (n < range.minimum() || n > range.maximum()) {
          fits = false;
          break;
        }
      }
      if (!fits) continue;
      used.add(card);
      assignment.put(seat, card);
      compareFinalAssignments(seats, index + 1, assignment, used, baseline, candidate, evidence);
      assignment.remove(seat);
      used.remove(card);
      if (evidence.worse) return;
    }
  }

  private int finalTeamPoints(
      mighty.game.action.Action action,
      java.util.Map<mighty.game.Seat, mighty.model.Card> others,
      boolean minimize) {
    var current = new java.util.ArrayList<>(view.trick());
    current.add(new mighty.game.trick.PublicPlay(view.self(), action));
    var winner =
        Rules.currentWinner(view.contract().trump(), view.trickNumber(), current)
            .orElseThrow()
            .seat();
    int now =
        facts.teams().isAlly(winner)
            ? current.stream().mapToInt(p -> p.action().card().points()).sum()
            : 0;
    var own = view.hand().stream().filter(c -> !c.equals(action.card())).findFirst().orElseThrow();
    // 남은 조커의 선언도 숨은 배분을 보고 최적 선택한다고 가정하지 않습니다.
    int worst = minimize ? Integer.MAX_VALUE : Integer.MIN_VALUE;
    var opening = winner.equals(view.self()) ? own : others.get(winner);
    var declarations =
        opening instanceof Joker ? java.util.Arrays.asList(Suit.values()) : List.of(Suit.SPADE);
    for (var declaration : declarations) {
      var finalPlays = new java.util.ArrayList<mighty.game.trick.PublicPlay>();
      var seat = winner;
      for (int i = 0; i < view.context().playOrder().seats().size(); i++) {
        var card = seat.equals(view.self()) ? own : others.get(seat);
        mighty.game.action.Action forced =
            card instanceof mighty.model.Joker
                ? i == 0
                    ? new mighty.game.action.JokerLead(declaration)
                    : new mighty.game.action.JokerFollow()
                : new mighty.game.action.StandardPlay((mighty.model.StandardCard) card, false);
        finalPlays.add(new mighty.game.trick.PublicPlay(seat, forced));
        seat = view.context().playOrder().nextAfter(seat);
      }
      var last =
          Rules.currentWinner(
                  view.contract().trump(),
                  new mighty.game.TrickNumber(mighty.game.TrickNumber.LAST),
                  finalPlays)
              .orElseThrow()
              .seat();
      int captured =
          facts.teams().isAlly(last)
              ? finalPlays.stream().mapToInt(p -> p.action().card().points()).sum()
              : 0;
      worst = minimize ? Math.min(worst, now + captured) : Math.max(worst, now + captured);
    }
    return worst;
  }
}
