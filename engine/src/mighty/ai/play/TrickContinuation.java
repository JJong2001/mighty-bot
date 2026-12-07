package mighty.ai.play;

import java.util.*;
import mighty.game.Seat;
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
    if (view.trick().isEmpty()
        || view.contract().trump() == Trump.NO_TRUMP
        || view.contract().trump().matches(facts.conditions().leadSuit())) return Optional.empty();
    var winner = facts.currentWinner().orElseThrow();
    int strength = Rules.strength(winner.action().card(), facts.conditions());
    List<RuffOpportunity> opportunities = new ArrayList<>();
    for (var trump : facts.cards().trumps().outside()) {
      if (trump.equals(Rules.mighty(view.contract().trump()))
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
}
