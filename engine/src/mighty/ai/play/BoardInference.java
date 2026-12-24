package mighty.ai.play;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import mighty.ai.play.PublicBehaviorInference.HoldingEvidence;
import mighty.ai.play.PublicBehaviorInference.HoldingHint;
import mighty.game.GameMode;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.friend.NoFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Suit;

/** 한 자리의 관측으로 만든 추론을 해당 턴의 모든 판단에서 재사용합니다. */
public final class BoardInference {

  /** 관측자가 공개 행동에서 읽는 보유 신호의 강도입니다. */
  public enum HoldingAssessment {
    HINT,
    CONFIRMED
  }

  static void observeLead(
      View view, List<PublicPlay> plays, TrickNumber number, List<HoldingHint> hints) {
    if (plays.isEmpty()) return;
    var lead = plays.get(0);
    if (!lead.seat().equals(view.context().declarer())
        || !(lead.action().card() instanceof StandardCard card)) return;
    if (number.isFirst()) {
      DeclarerOpeningSignal.retainedHonors(view, lead)
          .forEach(
              higher ->
                  hints.add(
                      new HoldingHint(
                          lead.seat(),
                          higher,
                          HoldingEvidence.INDEPENDENT_FRIEND_OPENING_HONOR,
                          HoldingAssessment.HINT)));
    }
    if (card.equals(Rules.gun(view.contract().trump()))
        && !Rules.conditionsFor(view.contract().trump(), number, lead.action()).jokerCalled()) {
      // 초구도 보유 신호다. 마지막 카드를 제출한 자리에는 남은 조커가 없다.
      hints.add(
          new HoldingHint(
              lead.seat(),
              Joker.INSTANCE,
              HoldingEvidence.DECLARER_GUN_LEAD,
              number.value() == 10 ? HoldingAssessment.HINT : HoldingAssessment.CONFIRMED));
    }
  }

  /** 낮은 연결 탑으로 선을 잡는 공개 행동은 상위 보유의 신호이며 확정 소유는 아닙니다. */
  static void observeConnectedSupport(
      View view,
      List<PublicPlay> plays,
      mighty.game.TrickNumber number,
      List<HoldingHint> hints,
      Set<Card> spent) {
    if (plays.isEmpty() || !(view.context().friendStatus() instanceof RevealedFriend friend))
      return;
    var mighty = Rules.mighty(view.contract().trump());
    for (int index = 1; index < plays.size(); index++) {
      var actor = plays.get(index);
      if (!actor.seat().equals(friend.seat())
          || !(actor.action() instanceof StandardPlay action)
          || action.call()
          || action.card().points() == 0
          || action.card().equals(mighty)
          || action.card().equals(Rules.gun(view.contract().trump()))) continue;
      var prefix = plays.subList(0, index);
      var conditions = Rules.conditionsFor(view.contract().trump(), number, plays.get(0).action());
      var previous = Rules.currentWinner(view.contract().trump(), number, prefix).orElseThrow();
      if (action.card().suit() != conditions.leadSuit()
          || Rules.strength(action.card(), conditions)
              <= Rules.strength(previous.action().card(), conditions)) continue;
      int through = index + 1;
      var upper =
          java.util.Arrays.stream(Rank.values())
              .filter(rank -> rank.value() > action.card().rank().value())
              .map(rank -> new StandardCard(action.card().suit(), rank))
              .filter(
                  card ->
                      !spent.contains(card)
                          && plays.subList(0, through).stream()
                              .noneMatch(p -> p.action().card().equals(card)))
              .min(Comparator.comparingInt(card -> card.rank().value()));
      if (upper.isPresent() && !upper.get().equals(mighty))
        hints.add(
            new HoldingHint(
                actor.seat(),
                upper.get(),
                HoldingEvidence.CONNECTED_SUPPORT_HONOR,
                HoldingAssessment.HINT));
    }
  }

  private final View observation;
  private final java.util.Map<Action, Optional<ForcedTrumpRun>> forcedRuns =
      new java.util.HashMap<>();
  private final java.util.Map<Action, Boolean> reserveThreats = new java.util.HashMap<>();
  private final CardKnowledge cards;
  private final PublicBehaviorInference behavior;
  private final CardLocationInference locations;
  private final TeamKnowledge teams;
  private final JokerBelief joker;
  private final DeclarerSuitInference declarerSuits;

  BoardInference(View view) {
    observation = view;
    cards = new CardKnowledge(view);
    behavior = new PublicBehaviorInference(view, cards);
    locations = new CardLocationInference(view, cards, behavior);
    teams = new TeamKnowledge(view, behavior);
    joker = new JokerBelief(view, teams, behavior, locations);
    declarerSuits = new DeclarerSuitInference(view, cards);
  }

  public enum LeadProspect {
    OWN_SIDE,
    OTHER_SIDE,
    UNRESOLVED
  }

  /** 기존 확정 점수 하한과 다음 구에 쓸 공개 증거입니다. 실패선까지 필요한 점수와 부기루 수비 평가는 야당 관측에서만 채웁니다. */
  public record PlanAfter(
      int captured,
      int securedNow,
      int securedLater,
      boolean keepsLeadWithDeclarer,
      List<Card> possibleFutureCaptures,
      LeadProspect leadProspect,
      OptionalInt pointsNeededToSet,
      Set<StandardCard> sideGuards,
      Set<StandardCard> unsupportedPromotions,
      Optional<DeclarerRuffOutlook> declarerRuffOutlook,
      Optional<MainSuitMightyOutlook> mainSuitMightyOutlook,
      Optional<ForcedTrumpRun> forcedTrumpRun) {

    public int floor() {
      return captured + securedNow + securedLater;
    }
  }

  /** 흘림과 간을 비교할 때 쓰는 공개 근거입니다. 실점은 여당 카드가 추가로 실리는 경우를 제외한 추정이며, 역전 경로를 좁힐 수 없으면 비워 둡니다. */
  public record DeclarerRuffOutlook(
      OptionalInt pointExposure, int trumpReserve, Set<StandardCard> promotableSidePoints) {}

  public record MainSuitMightyOutlook(
      StandardCard recovery,
      double opposingBlockerShare,
      double clearsOnExtraRound,
      double survivesExtraRound,
      List<StandardCard> promotable) {

    public double expectedPromotionTricks() {
      return (clearsOnExtraRound - survivesExtraRound) * promotable.size();
    }

    public double expectedPromotionPoints() {
      return (clearsOnExtraRound - survivesExtraRound)
          * promotable.stream().mapToInt(StandardCard::points).sum();
    }
  }

  public PlanAfter planAfter(View view, Action action) {
    return planAfter(view, action, Optional.empty());
  }

  public PlanAfter planAfter(View view, Action action, Suit primary) {
    return planAfter(view, action, Optional.of(primary));
  }

  private PlanAfter planAfter(View view, Action action, Optional<Suit> primary) {
    var table = new ArrayList<>(view.trick());
    table.add(new PublicPlay(view.self(), action));
    var winner =
        Rules.currentWinner(view.contract().trump(), view.trickNumber(), table).orElseThrow();
    // 이 단계에서는 닫힌 구만 확정한다. 추정 보유자는 확정 점수에 포함하지 않는다.
    boolean closed = table.size() == GameMode.PLAYING_PLAYER_COUNT;
    int current =
        closed && knownAlly(view, winner.seat())
            ? table.stream().mapToInt(p -> p.action().card().points()).sum()
            : 0;
    int captured =
        view.context().history().stream()
            .filter(t -> knownAlly(view, t.winner()))
            .mapToInt(t -> t.points())
            .sum();
    var trump = view.contract().trump();
    var external = cards.outsideCards();
    var remaining =
        view.hand().stream()
            .filter(c -> !c.equals(action.card()))
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(c -> trump.matches(c.suit()) && c.points() > 0)
            .toList();
    int later = 0;
    var opportunities = new ArrayList<Card>();
    if (closed) {
      for (var guard : remaining) {
        if (guaranteedPointTrump(view, guard)) {
          later++;
          external.stream()
              .filter(StandardCard.class::isInstance)
              .map(StandardCard.class::cast)
              .filter(c -> c.suit() == guard.suit() && c.points() > 0)
              .filter(c -> !opportunities.contains(c))
              .forEach(opportunities::add);
        }
      }
    }
    var lead = leadProspect(view, table, winner, closed);
    int assuredNow =
        lead == LeadProspect.OWN_SIDE
            ? table.stream().mapToInt(p -> p.action().card().points()).sum()
            : 0;
    var needed =
        view.role() == Role.OPPOSITION
            ? OptionalInt.of(
                Math.max(0, 21 - view.contract().points() - captured - assuredNow - later))
            : OptionalInt.empty();
    Set<StandardCard> guards = new HashSet<>();
    Set<StandardCard> unsupported = new HashSet<>();
    if (view.role() == Role.OPPOSITION && !view.trickNumber().isLast()) {
      assessRemainingPoints(view, action, guards, unsupported);
    }
    return new PlanAfter(
        captured,
        current,
        later,
        closed && winner.seat().equals(view.context().declarer()),
        List.copyOf(opportunities),
        lead,
        needed,
        Set.copyOf(guards),
        Set.copyOf(unsupported),
        declarerRuffOutlook(view, action, table, winner, lead),
        primary
            .filter(suit -> lead == LeadProspect.OWN_SIDE && winner.seat().equals(view.self()))
            .flatMap(suit -> MainSuitMightyProjection.assess(this, view, action, suit)),
        forcedTrumpRunAfter(view, action));
  }

  /** 구 번호가 아니라, 이번 제출 이후 모든 선을 간으로 회수해 끝낼 수 있는 확정 자원을 봅니다. */
  public record ForcedTrumpRun(Seat owner, int tricks) {}

  public Optional<ForcedTrumpRun> forcedTrumpRunAfter(View view, Action action) {
    if (view != observation) return computeForcedTrumpRun(view, action);
    return forcedRuns.computeIfAbsent(action, a -> computeForcedTrumpRun(view, a));
  }

  public boolean opponentsControlRemainder(View view, Action action) {
    return forcedTrumpRunAfter(view, action)
        .filter(run -> knownOpponent(view, run.owner()))
        .isPresent();
  }

  private boolean knownOpponent(View view, Seat seat) {
    if (knownAlly(view, seat)) return false;
    return switch (view.role()) {
      case FRIEND -> true;
      case DECLARER ->
          view.context().friendStatus() instanceof RevealedFriend
              || view.context().friendStatus() instanceof NoFriend;
      case OPPOSITION ->
          seat.equals(view.context().declarer())
              || view.context().friendStatus() instanceof RevealedFriend f && seat.equals(f.seat());
      default -> false;
    };
  }

  /** 상대가 사이드에 먼저 간을 쓰지 않고 기루를 보존하는 대응까지 평가합니다. */
  public boolean opponentsCanReserveRemainder(View view, Action action) {
    if (view != observation) return computeReserveThreat(view, action);
    return reserveThreats.computeIfAbsent(action, a -> computeReserveThreat(view, a));
  }

  private boolean computeReserveThreat(View view, Action action) {
    return computeForcedTrumpRun(view, action, true)
        .filter(run -> knownOpponent(view, run.owner())).isPresent();
  }

  private Optional<ForcedTrumpRun> computeForcedTrumpRun(View view, Action action) {
    return computeForcedTrumpRun(view, action, false);
  }

  private Optional<ForcedTrumpRun> computeForcedTrumpRun(View view, Action action, boolean preserve) {
    int future = view.hand().size() - 1;
    if (future <= 0 || view.contract().trump() == mighty.model.Trump.NO_TRUMP)
      return Optional.empty();
    Card mighty = Rules.mighty(view.contract().trump());
    // 미소모 특수 카드가 뒤에서 선을 끊을 수 있으면 확정 셋팅으로 승격하지 않습니다.
    if (cards.outsideCards().contains(mighty)
        || cards.outsideCards().contains(Joker.INSTANCE)
        || view.hand().stream()
            .anyMatch(c -> !c.equals(action.card()) && (c.equals(mighty) || c instanceof Joker)))
      return Optional.empty();
    var suit = PublicContractHistory.suitOf(view.contract().trump()).orElseThrow();
    var universe = new ArrayList<Card>(cards.trumps().outside());
    cards.trumps().own().stream().filter(c -> !c.equals(action.card())).forEach(universe::add);
    if (universe.isEmpty()) return Optional.empty();
    var lead = view.trick().isEmpty() ? action : view.trick().get(0).action();
    var conditions = Rules.conditionsFor(view.contract().trump(), view.trickNumber(), lead);
    for (Seat seat : view.context().playOrder().seats()) {
      boolean exclusive =
          universe.stream()
              .allMatch(c -> locations.possibleHolders(c).stream().allMatch(seat::equals));
      if (!exclusive) continue;
      int after;
      if (seat.equals(view.self())) {
        after =
            locations
                .afterPlay(seat, action.card(), conditions)
                .map(r -> r.get(suit).minimum())
                .orElse(-1);
      } else if (view.trick().stream().anyMatch(p -> p.seat().equals(seat))) {
        after = locations.countRange(seat, suit).minimum();
      } else {
        if (!preserve) {
          var possibilities = cards.outsideCards().stream()
              .filter(c -> locations.mayPlay(seat, c, conditions))
              .map(c -> locations.afterPlay(seat, c, conditions))
              .flatMap(Optional::stream).toList();
          after = possibilities.stream().mapToInt(r -> r.get(suit).minimum()).min().orElse(-1);
        } else {
          int before = locations.countRange(seat, suit).minimum();
          int slotsAfter = TrickNumber.LAST - 1 - (int) cards.publicHistory().completedPlays().stream()
              .filter(p -> p.seat().equals(seat)).count();
          // 사이드에는 간을 강제하지 않습니다. 사이드가 있으면 그것을 내고,
          // 전부 기루라면 한 장만 써도 남길 수 있는 하한을 계산합니다.
          // 임의로 먼저 간을 쓰는 응답까지 최소화하면 상대의 보존 플랜을 놓칩니다.
          after = conditions.leadSuit() == suit
              ? Math.max(0, before - 1) : Math.min(before, slotsAfter);
        }
      }
      if (after >= future) return Optional.of(new ForcedTrumpRun(seat, future));
    }
    return Optional.empty();
  }

  private Optional<DeclarerRuffOutlook> declarerRuffOutlook(
      View view, Action action, List<PublicPlay> table, PublicPlay winner, LeadProspect lead) {
    if (view.role() != Role.DECLARER
        || view.trick().size() != 1
        || !(view.context().friendStatus() instanceof RevealedFriend
            || view.context().friendStatus() instanceof NoFriend)
        || !(action.card() instanceof StandardCard card)) {
      return Optional.empty();
    }
    var trump = view.contract().trump();
    var conditions = Rules.conditionsFor(trump, view.trickNumber(), table.get(0).action());
    var trumps = cards.trumps();
    if (conditions.leadSuit() == null || trump.matches(conditions.leadSuit())) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(trump);
    var opponentsBehind = new ArrayList<Seat>();
    var order = view.context().playOrder();
    for (Seat seat = order.nextAfter(view.self());
        !seat.equals(table.get(0).seat());
        seat = order.nextAfter(seat)) {
      if (!knownAlly(view, seat)) {
        opponentsBehind.add(seat);
      }
    }
    int onTable = table.stream().mapToInt(play -> play.action().card().points()).sum();
    boolean ruffed = trump.matches(card.suit());
    OptionalInt exposure = OptionalInt.empty();
    if (lead == LeadProspect.OWN_SIDE) {
      exposure = OptionalInt.of(0);
    } else if (!ruffed && winner.seat().equals(table.get(0).seat())) {
      long supportedPoints =
          cards.outsideCards().stream()
              .filter(other -> other.points() > 0)
              .filter(
                  other ->
                      opponentsBehind.stream()
                          .anyMatch(
                              seat ->
                                  locations.possibleHolders(other).contains(seat)
                                      && (other.equals(mighty)
                                          || other instanceof StandardCard point
                                              && point.suit() == conditions.leadSuit()
                                          || cards.isVoid(seat, conditions.leadSuit()))))
              .count();
      exposure = OptionalInt.of(onTable + (int) Math.min(supportedPoints, opponentsBehind.size()));
    } else if (ruffed && trumps.outside().size() == 1) {
      var outsideTrump = trumps.outside().get(0);
      int strength = Rules.strength(card, conditions);
      var overtakes =
          cards.outsideCards().stream()
              .filter(other -> Rules.strength(other, conditions) > strength)
              .filter(
                  other ->
                      opponentsBehind.stream()
                          .anyMatch(seat -> locations.mayPlay(seat, other, conditions)))
              .toList();
      if (overtakes.equals(List.of(outsideTrump))) {
        // 마지막 외부 기루가 이기면 한 자리가 그 기루를 써야 합니다.
        // 그 카드의 점수와 나머지 야당 자리의 최대 추가 점수를 한 번씩만 셉니다.
        exposure = OptionalInt.of(onTable + outsideTrump.points() + opponentsBehind.size() - 1);
      }
    }
    // 미출 기루가 모두 야당에 있다고 보아도 남는 자기 기루를 회수 여유로 봅니다.
    int reserve = trumps.own().size() - (ruffed ? 1 : 0) - trumps.outside().size();
    return Optional.of(
        new DeclarerRuffOutlook(exposure, reserve, promotableSidePoints(view, card)));
  }

  private Set<StandardCard> promotableSidePoints(View view, StandardCard spent) {
    var trump = view.contract().trump();
    var mighty = Rules.mighty(trump);
    Set<StandardCard> result = new HashSet<>();
    for (Suit suit : Suit.values()) {
      if (trump.matches(suit) || declarerSuits.assess(suit).ordinaryLeads() == 0) {
        continue;
      }
      var retained =
          view.hand().stream()
              .filter(StandardCard.class::isInstance)
              .map(StandardCard.class::cast)
              .filter(card -> card.suit() == suit && !card.equals(spent) && !card.equals(mighty))
              .toList();
      var top = retained.stream().max(Comparator.comparingInt(c -> c.rank().value()));
      if (top.isEmpty() || top.get().points() == 0 || retained.size() == 1) {
        continue;
      }
      var blockers =
          cards.outsideCards(suit).stream()
              .filter(
                  card -> !card.equals(mighty) && card.rank().value() > top.get().rank().value())
              .toList();
      // 앞서 돌린 사이드에 받침이 남아 있고, 상위가 먼저 함께 빠질 수 있어야 합니다.
      // 단독 외부 상위는 받침 한 장으로 도전할 수 있습니다.
      if (blockers.size() < retained.size()
          || (blockers.size() == retained.size()
              && blockers.stream()
                  .allMatch(card -> locations.possibleHolders(card).size() >= blockers.size()))) {
        result.add(top.get());
      }
    }
    return Set.copyOf(result);
  }

  private LeadProspect leadProspect(
      View view, List<PublicPlay> table, PublicPlay winner, boolean closed) {
    boolean occupiedByAlly = knownAlly(view, winner.seat());
    if (closed) {
      if (occupiedByAlly) {
        return LeadProspect.OWN_SIDE;
      }
      boolean knownOpponent =
          switch (view.role()) {
            case DECLARER ->
                view.context().friendStatus() instanceof RevealedFriend
                    || view.context().friendStatus() instanceof NoFriend;
            case FRIEND -> true;
            case OPPOSITION ->
                winner.seat().equals(view.context().declarer())
                    || (view.context().friendStatus() instanceof RevealedFriend friend
                        && winner.seat().equals(friend.seat()));
            case UNDETERMINED -> false;
          };
      return knownOpponent ? LeadProspect.OTHER_SIDE : LeadProspect.UNRESOLVED;
    }
    if (!occupiedByAlly) {
      return LeadProspect.UNRESOLVED;
    }
    var order = view.context().playOrder();
    var leader = table.get(0);
    var conditions =
        Rules.conditionsFor(view.contract().trump(), view.trickNumber(), leader.action());
    int strength = Rules.strength(winner.action().card(), conditions);
    for (Seat seat = order.nextAfter(view.self());
        !seat.equals(leader.seat());
        seat = order.nextAfter(seat)) {
      if (knownAlly(view, seat)) {
        continue;
      }
      Seat remainingSeat = seat;
      boolean canOvertake =
          cards.outsideCards().stream()
              .filter(card -> Rules.strength(card, conditions) > strength)
              // 지정 카드의 보유 위치를 확정하지 않고, 냈을 때 드러나는 소속만 구분합니다.
              .filter(
                  card ->
                      !(view.role() == Role.DECLARER
                          && view.friendSelection() instanceof mighty.game.friend.CardFriend friend
                          && friend.card().equals(card)))
              .anyMatch(card -> locations.mayPlay(remainingSeat, card, conditions));
      if (canOvertake) {
        return LeadProspect.UNRESOLVED;
      }
    }
    return LeadProspect.OWN_SIDE;
  }

  private void assessRemainingPoints(
      View view, Action action, Set<StandardCard> guards, Set<StandardCard> unsupported) {
    var trump = view.contract().trump();
    var mighty = Rules.mighty(trump);
    var declarer = view.context().declarer();
    var retained =
        view.hand().stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(card -> !card.equals(action.card()) && !card.equals(mighty))
            .toList();
    for (var card : retained) {
      if (card.points() == 0 || trump.matches(card.suit())) {
        continue;
      }
      var unseen =
          cards.outsideCards(card.suit()).stream().filter(other -> !other.equals(mighty)).toList();
      long higher =
          unseen.stream().filter(other -> other.rank().value() > card.rank().value()).count();
      var suit = declarerSuits.assess(card.suit());
      boolean canContest =
          unseen.stream().anyMatch(other -> locations.possibleHolders(other).contains(declarer));
      if (higher == 0
          && !suit.shownVoid()
          && canContest
          && locations.remainingResources(declarer).nonTrumps().maximum() > 0
          && hasOperatingEvidence(view, card.suit())) {
        guards.add(card);
      }
      long remainingLength = retained.stream().filter(other -> other.suit() == card.suit()).count();
      // 외부 상위가 남긴 문양의 총 장수보다도 많을 때에만 승격 근거가 부족하다고 봅니다.
      if (higher > remainingLength) {
        unsupported.add(card);
      }
    }
  }

  private boolean hasOperatingEvidence(View view, Suit suit) {
    var assessment = declarerSuits.assess(suit);
    if (assessment.beyondOpeningSignal()) {
      return true;
    }
    // 조커콜 자체는 운영을 뜻하지 않습니다. 같은 문양을 별도로 선출한 기록이 있어야 보강합니다.
    return assessment.ordinaryLeads() > 0
        && view.context().history().stream()
            .map(trick -> trick.cards().get(0))
            .anyMatch(
                lead ->
                    lead.seat().equals(view.context().declarer())
                        && lead.action() instanceof StandardPlay play
                        && play.call()
                        && play.card().suit() == suit);
  }

  /** 남겨 둔 자기 카드 한 장의 점수만 증명한다. 상대 점수의 획득 가능성은 더하지 않는다. */
  boolean guaranteedPointTrump(View view, StandardCard guard) {
    var trump = view.contract().trump();
    if (guard.points() == 0 || !trump.matches(guard.suit())) return false;
    var outside = cards.outsideCards();
    if (outside.contains(Rules.mighty(trump))
        || (view.trickNumber().value() < 9 && outside.contains(Joker.INSTANCE))) return false;
    return cards.outsideCards(guard.suit()).stream()
        .noneMatch(other -> other.rank().value() > guard.rank().value());
  }

  boolean knownAlly(View view, Seat seat) {
    if (seat.equals(view.self())) return true;
    if (view.role() == Role.FRIEND) return seat.equals(view.context().declarer());
    var status = view.context().friendStatus();
    if (view.role() == Role.DECLARER) {
      return status instanceof RevealedFriend friend && seat.equals(friend.seat());
    }
    return view.role() == Role.OPPOSITION
        && !seat.equals(view.context().declarer())
        && (status instanceof NoFriend
            || status instanceof RevealedFriend friend && !seat.equals(friend.seat()));
  }

  public CardKnowledge cards() {
    return cards;
  }

  public PublicBehaviorInference behavior() {
    return behavior;
  }

  public CardLocationInference locations() {
    return locations;
  }

  public TeamKnowledge teams() {
    return teams;
  }

  public JokerBelief joker() {
    return joker;
  }

  public DeclarerSuitInference declarerSuits() {
    return declarerSuits;
  }
}
