package mighty.ai.play.opposition;

import java.util.*;
import mighty.ai.play.*;
import mighty.ai.play.CardLocationInference.CountRange;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.rule.TrickConditions;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** A bounded public forecast. Conditional windows are alternatives, not extra points to add. */
public final class OppositionFutureForecast {
  public static final String EXPERIMENT = "mighty.experimental.oppositionForecast";
  public static final String ATTACK_REFRESH = "mighty.experimental.oppositionAttackRefresh";
  private static final int CASH_HORIZON = 2;
  private static final int LIVE_FINALISTS = 3;

  public enum Entry { NEEDS_OUR_LEAD, DECLARER_RETURNS_SUIT, ALLY_PROVIDES_ENTRY, ACTIVE_JOKER }
  public enum Lead { SELF, ALLY, OUR_SIDE, OTHER_SIDE, CONTESTED }
  public enum AfterLoss { NO_POINTS_NEEDED, NO_REMAINING_PATH, CONDITIONAL_ROUTE, NOT_RULED_OUT }

  /** At most one next-trick route at a time; each submitted point card has its own seat. */
  public record ScoreRoute(Card control, Suit attack, Seat firstLead, Map<Card, Seat> pointCards,
                           int possiblePoints, boolean specialOrFriendRisk) {
    public ScoreRoute { pointCards = Map.copyOf(pointCards); }
  }

  public record Current(int guaranteedPoints, int possiblePoints, Lead lead, Seat holder,
                        Set<Card> onTable, Set<Seat> enemyCover, Optional<Card> supportedCover,
                        Set<Seat> alliedPointSeats, Set<Seat> alliedPointSeatsAfterDeclarer,
                        int exposedPoints) {
    public Current {
      onTable = Set.copyOf(onTable);
      enemyCover = Set.copyOf(enemyCover);
      alliedPointSeats = Set.copyOf(alliedPointSeats);
      alliedPointSeatsAfterDeclarer = Set.copyOf(alliedPointSeatsAfterDeclarer);
    }
  }

  public record Window(Card control, Entry entry, Suit suit, Set<Card> availableEnemyPoints,
                       boolean callExposure, boolean friendCanInterrupt) {
    public Window { availableEnemyPoints = Set.copyOf(availableEnemyPoints); }
  }

  public record Exposure(CountRange declarerTrump, CountRange declarerOther,
                         Set<Suit> operatingSides, Set<Suit> friendPossibleCovers,
                         Set<Suit> cycledSuits, boolean declarerMayHaveEntry) {
    public Exposure {
      operatingSides = Set.copyOf(operatingSides);
      friendPossibleCovers = Set.copyOf(friendPossibleCovers);
      cycledSuits = Set.copyOf(cycledSuits);
    }
  }

  public record Forecast(Action action, int needed, Current now, List<Card> securedLater,
                         List<Window> conditionalLater, Exposure exposure,
                         int contestedFutureUpper, AfterLoss afterLoss, List<ScoreRoute> lossRoutes,
                         boolean playedTrumpVulnerable) {
    public Forecast {
      securedLater = List.copyOf(securedLater);
      conditionalLater = List.copyOf(conditionalLater);
      lossRoutes = List.copyOf(lossRoutes);
    }

    public int securedPoints() {
      return now.guaranteedPoints() + securedLater.stream().mapToInt(Card::points).sum();
    }

    public boolean guaranteesSetNow() { return needed > 0 && now.guaranteedPoints() >= needed; }

    public boolean guaranteesSetWithinHorizon() { return needed > 0 && securedPoints() >= needed; }
  }

  private OppositionFutureForecast() {}

  /** Offline diagnostic / traced production entry point; does not choose an action. */
  public static List<Forecast> inspect(View view, PlayFacts facts, List<Action> legal) {
    if (!eligible(view)) return List.of();
    Frame frame = new Frame(view, facts, true);
    return legal.stream().map(frame::forecast).toList();
  }

  private static boolean eligible(View view) {
    return view.role() == Role.OPPOSITION
        && !(view.context().friendStatus() instanceof UnrevealedFriend);
  }

  /**
   * Last arbitration only. Once the existing policy can prove a set, retain it.
   * Never replace a proven line with a conditional guess.
   */
  public static PlayDecision improve(View view, PlayFacts facts, List<Action> legal,
                                     PlayDecision existing) {
    if (!eligible(view) || legal.size() < 2 || view.trickNumber().isFirst()) return existing;
    Frame frame = new Frame(view, facts, false);
    Current before = frame.current(existing.action());
    if (frame.needed > 0 && before.guaranteedPoints() >= frame.needed) return existing;
    Forecast stored = frame.forecast(existing.action());
    // Don't buy an immediate setting point by spending a different, already certified setting
    // line. E.g. keep a top for the next lead if the current point plus that top already sets.
    if (stored.guaranteesSetWithinHorizon()) return existing;

    // All legal actions receive the cheap immediate proof; only three lines get paired continuation
    // forecasts (baseline plus the strongest immediate bets). No simulated round is launched.
    var candidates = legal.stream().filter(a -> !a.equals(existing.action()))
        .filter(a -> !(a instanceof StandardPlay p && p.call()))
        .sorted(Comparator.<Action>comparingInt(a -> frame.current(a).guaranteedPoints()).reversed()
            .thenComparingInt(a -> frame.current(a).lead() == Lead.SELF ? 0 : 1)
            .thenComparingInt(a -> PlaySupport.cost(a, view)))
        .toList();
    if (frame.needed > 0) {
      for (Action candidate : candidates) {
        if (frame.current(candidate).guaranteedPoints() >= frame.needed) {
          return selected(candidate, "공개 정보로 이번 구에 공약 실패를 확정합니다.");
        }
      }
    }
    if (existing.action() instanceof StandardPlay p && p.call()) return existing;
    for (Action candidate : candidates.stream().limit(LIVE_FINALISTS - 1).toList()) {
      Forecast next = frame.forecast(candidate);
      if (next.now().guaranteedPoints() < stored.now().guaranteedPoints()) continue;
      if (next.guaranteesSetWithinHorizon()) {
        return selected(candidate, "현재 득점과 선을 지킨 뒤의 확정 승구를 합쳐 공약 실패를 확정합니다.");
      }
      // Once set, a higher lower bound alone does not dominate an established
      // line that can still yield more points or a backrun.
      if (next.needed() == 0 && next.now().guaranteedPoints() > 0
          && stored.now().lead() == Lead.OTHER_SIDE
          && facts.board().opponentsControlRemainder(view, stored.action())) {
        return selected(candidate, "이미 실패한 공약에서 선을 보존하며 추가 확정 점수를 확보합니다.");
      }
      if (keepsIndependentGuard(stored, next)) {
        return selected(candidate, "현재 점수와 다음 선은 같아 주공 운영 문양을 막을 상위를 남깁니다.");
      }
    }
    return existing;
  }

  /** Re-read the board after our own scoring lead, instead of carrying over a reserve decision. */
  public static PlayDecision refreshAfterAttack(View view, PlayFacts facts, List<Action> legal,
                                                PlayDecision existing) {
    if (!eligible(view) || !view.trick().isEmpty() || legal.size() < 2
        || view.context().history().isEmpty()) return existing;
    var history = view.context().history();
    var attack = history.get(history.size() - 1);
    if (!attack.leader().equals(view.self()) || !attack.winner().equals(view.self())
        || attack.points() == 0) return existing;
    int needed = Math.max(0, ContractFailurePressure.pointsToDefeat(view, facts));
    if (!(existing.action() instanceof StandardPlay low) || low.call()
        || low.card().points() != 0) return existing;
    var suit = low.card().suit();
    var trumps = view.contract().trump();
    // Compare one ordinary cash candidate per side suit. A different-suit change needs
    // a proof; a conditional pressure comparison is restricted to the original suit.
    // Trump draws and Joker calls still belong to the ordinary forecast.
    if (trumps.matches(suit) || low.card().equals(Rules.mighty(trumps))) return existing;
    var topsBySuit = new EnumMap<Suit,Action>(Suit.class);
    for (Action a : legal) {
      if (!(a instanceof StandardPlay p) || p.call() || p.card().points() == 0
          || trumps.matches(p.card().suit()) || p.card().equals(Rules.mighty(trumps))
          || !facts.isSuitTop(p.card())) continue;
      topsBySuit.merge(p.card().suit(), a,
          (first, second) -> PlaySupport.cost(first, view) <= PlaySupport.cost(second, view) ? first : second);
    }
    var tops = topsBySuit.values().stream()
        .sorted(Comparator.comparing((Action a) -> ((StandardCard) a.card()).suit() != suit)
            .thenComparingInt(a -> PlaySupport.cost(a, view))).toList();
    if (tops.isEmpty()) return existing;

    var frame = new Frame(view, facts, false);
    var stored = frame.forecast(existing.action());
    // Existing sole proof must never be traded for a promising pressure or payout line.
    boolean alreadyProved = stored.guaranteesSetWithinHorizon();
    // A teammate could have the last trump, but the same unknown card may be on the
    // declaring side. Only a publicly supported, certain holder vetoes the same-suit cash.
    boolean alliedContinuation = frame.continuation.alliedLeadAfter(low)
        .filter(line -> !line.counterRisk()
            && facts.locations().guaranteedInHand(line.ally(), line.control())).isPresent();
    for (Action top : tops) {
      var high = frame.forecast(top);
      if (high.now().guaranteedPoints() < stored.now().guaranteedPoints()) continue;
      if (alreadyProved) {
        boolean keepsCertifiedWinners = stored.securedLater().stream()
            .allMatch(card -> card.equals(top.card()) || high.securedLater().contains(card));
        if (high.guaranteesSetWithinHorizon() && keepsCertifiedWinners
            && high.securedPoints() > stored.securedPoints()) {
          return selected(top, "두 수가 모두 공약 실패를 확정하며, 기존 확정 승구를 잃지 않고 점수를 더 확보합니다.");
        }
        continue;
      }
      if (high.guaranteesSetWithinHorizon()) {
        return selected(top, "앞 구의 득점과 갱신된 공개 승구로 공약 실패를 확정합니다.");
      }
      var highCard = (StandardCard) top.card();
      var waits = stored.conditionalLater().stream()
          .filter(w -> w.control().equals(top.card()))
          .anyMatch(w -> w.entry() == Entry.DECLARER_RETURNS_SUIT);
      boolean lastPoint = needed > 0 && needed <= highCard.points();
      boolean nowControls = high.now().lead() == Lead.SELF;
      // Positive points just earned can make a formerly useful guard worth cashing.
      // Where the top is contested, compare only within the same suit, at the last point,
      // and only if passing had no established allied line and creates the same or worse
      // opponent cover. Do not deliberately feed a credible ruff or a special recovery.
      if (highCard.suit() == suit && lastPoint && waits && !stored.guaranteesSetNow()
          && !alliedContinuation
          && stored.now().lead() != Lead.ALLY && stored.now().lead() != Lead.OUR_SIDE
          && high.now().lead() != Lead.OTHER_SIDE
          && stored.now().enemyCover().containsAll(high.now().enemyCover())
          && !frame.continuation.enemyRuffRisk(suit)
          && !frame.possible(frame.mighty).stream().anyMatch(s -> !facts.teams().isAlly(s))
          && !frame.possible(Joker.INSTANCE).stream().anyMatch(s -> !facts.teams().isAlly(s))) {
        return selected(top, "앞 구 득점으로 마지막 한 점이 남아 같은 문양의 보존 탑을 바로 공격에 씁니다.");
      }
      if (needed == 0 && nowControls
          && high.securedPoints() > stored.now().possiblePoints()
          && facts.board().opponentsControlRemainder(view, stored.action())) {
        return selected(top, "공약 실패가 확정됐고 기존 수는 남은 선을 잃어 현재 추가 점수를 확보합니다.");
      }
    }
    return existing;
  }

  static boolean keepsIndependentGuard(Forecast base, Forecast change) {
    if (!base.now().lead().equals(Lead.ALLY) || !change.now().lead().equals(Lead.ALLY)
        || !Objects.equals(base.now().holder(), change.now().holder())
        || base.now().guaranteedPoints() != change.now().guaranteedPoints()
        || change.now().possiblePoints() < base.now().possiblePoints()
        || base.guaranteesSetNow()) return false;
    // The changed card must not consume any viable resource that the baseline retains.
    if (base.conditionalLater().stream().anyMatch(w -> w.control().equals(change.action().card())))
      return false;
    return change.conditionalLater().stream().anyMatch(w -> w.entry() == Entry.DECLARER_RETURNS_SUIT
        && w.control().equals(base.action().card()) && !w.friendCanInterrupt()
        && !w.availableEnemyPoints().isEmpty());
  }

  private static PlayDecision selected(Action candidate, String reason) {
    return new PlayDecision(candidate, reason, true);
  }

  private record Candidates(TrickConditions conditions, Map<Seat, List<Card>> cards) {}

  private static final class Frame {
    final View view;
    final PlayFacts facts;
    final TrickContinuation continuation;
    final DeclarerPressure pressure;
    final TrumpSurvival survival;
    final Seat declarer;
    final Optional<Seat> friend;
    final Card mighty;
    final int needed;
    final List<Card> unseen;
    final List<Seat> behind;
    final Map<Card, Set<Seat>> owners = new HashMap<>();
    final Map<TrickConditions, Candidates> responses = new HashMap<>();
    final Map<Action, Current> current = new HashMap<>();
    final Map<Action, Forecast> forecasts = new HashMap<>();
    final Exposure exposure;
    final boolean diagnoseBranches;

    Frame(View view, PlayFacts facts, boolean diagnoseBranches) {
      this.diagnoseBranches = diagnoseBranches;
      this.view = view;
      this.facts = facts;
      this.continuation = new TrickContinuation(view, facts);
      this.pressure = new DeclarerPressure(view, facts);
      this.survival = new TrumpSurvival(view, facts);
      this.declarer = view.context().declarer();
      this.friend = facts.teams().friendSeat();
      this.mighty = Rules.mighty(view.contract().trump());
      this.needed = Math.max(0, ContractFailurePressure.pointsToDefeat(view, facts));
      this.unseen = facts.cards().outsideCards();
      this.behind = facts.remainingSeats();
      this.exposure = exposure();
    }

    Exposure exposure() {
      var ranges = facts.locations().remainingResources(declarer);
      var active = EnumSet.noneOf(Suit.class);
      var help = EnumSet.noneOf(Suit.class);
      var cycled = EnumSet.noneOf(Suit.class);
      boolean entry = ranges.trumps().maximum() > 0;
      for (Suit suit : Suit.values()) {
        if (!view.contract().trump().matches(suit) && pressure.operating(suit)) active.add(suit);
        if (friend.filter(s -> facts.cards().outsideCards(suit).stream().anyMatch(c ->
            facts.isSuitTop(c) && possible(c).contains(s)) || continuation.credibleRuff(s, suit))
            .isPresent()) help.add(suit);
        entry |= facts.cards().outsideCards(suit).stream().anyMatch(c ->
            facts.isSuitTop(c) && possible(c).contains(declarer));
      }
      for (var t : view.context().history()) {
        cycled.add(Rules.conditionsFor(view.contract().trump(), t.number(),
            t.cards().get(0).action()).leadSuit());
      }
      return new Exposure(ranges.trumps(), ranges.nonTrumps(), active, help, cycled, entry);
    }

    Set<Seat> possible(Card card) {
      return owners.computeIfAbsent(card, facts.locations()::possibleHolders);
    }

    Candidates responses(TrickConditions cond) {
      return responses.computeIfAbsent(cond, k -> {
        var data = new LinkedHashMap<Seat, List<Card>>();
        for (Seat seat : behind) {
          boolean canDiscard = facts.locations().countRange(seat, k.leadSuit()).minimum() == 0;
          data.put(seat, unseen.stream().filter(c -> possible(c).contains(seat))
              .filter(c -> !(c instanceof StandardCard s) || c.equals(mighty)
                  || s.suit() == k.leadSuit() || canDiscard).toList());
        }
        return new Candidates(k, data);
      });
    }

    Current current(Action a) { return current.computeIfAbsent(a, this::judgeCurrent); }

    Current judgeCurrent(Action a) {
      var table = new ArrayList<>(view.trick());
      table.add(new PublicPlay(view.self(), a));
      var cond = Rules.conditionsFor(view.contract().trump(), view.trickNumber(), table.get(0).action());
      var winner = Rules.currentWinner(view.contract().trump(), view.trickNumber(), table).orElseThrow();
      int strength = Rules.strength(winner.action().card(), cond);
      var res = responses(cond);
      var enemies = new LinkedHashSet<Seat>();
      boolean alliedCover = false;
      boolean canOvertake = false;
      var loading = new LinkedHashSet<Seat>();
      for (var e : res.cards().entrySet()) {
        boolean ally = facts.teams().isAlly(e.getKey());
        if (ally && e.getValue().stream().anyMatch(c -> c.points() > 0)) loading.add(e.getKey());
        if (e.getValue().stream().noneMatch(c -> Rules.strength(c, cond) > strength)) continue;
        canOvertake = true;
        if (ally) alliedCover = true;
        else enemies.add(e.getKey());
      }
      boolean ally = facts.teams().isAlly(winner.seat());
      Lead outcome = ally && enemies.isEmpty() ? canOvertake ? Lead.OUR_SIDE :
          winner.seat().equals(view.self()) ? Lead.SELF : Lead.ALLY
          : !ally && !alliedCover ? Lead.OTHER_SIDE : Lead.CONTESTED;
      int points = table.stream().mapToInt(p -> p.action().card().points()).sum();
      var onTable = new HashSet<Card>();
      table.forEach(p -> onTable.add(p.action().card()));
      Optional<Card> cover = !ally && alliedCover ? supportedCover(a, res, strength) : Optional.empty();
      return new Current(outcome == Lead.OTHER_SIDE || outcome == Lead.CONTESTED ? 0 : points,
          outcome == Lead.OTHER_SIDE ? 0 : points + matchingPoints(res.cards()), outcome,
          outcome == Lead.SELF || outcome == Lead.ALLY ? winner.seat() : null,
          onTable, enemies, cover, loading,
          loading.stream().filter(s -> behind.indexOf(s) > behind.indexOf(declarer))
              .collect(java.util.stream.Collectors.toSet()),
          outcome == Lead.OTHER_SIDE || outcome == Lead.CONTESTED ? points : 0);
    }

    Optional<Card> supportedCover(Action a, Candidates res, int strength) {
      if (view.trick().isEmpty()) {
        return continuation.alliedLeadAfter(a).filter(x -> !x.counterRisk()).map(x -> x.control());
      }
      // After playing this candidate, check its actual table strength, not the old winner's.
      return res.cards().entrySet().stream().filter(e -> facts.teams().isAlly(e.getKey()))
          .flatMap(e -> e.getValue().stream()
              .filter(c -> Rules.strength(c, res.conditions()) > strength)
              .filter(c -> facts.locations().guaranteedInHand(e.getKey(), c)
                  || facts.locations().suggestedHolders(c).contains(e.getKey()))
              .filter(c -> res.cards().entrySet().stream().filter(x -> !facts.teams().isAlly(x.getKey()))
                  .noneMatch(x -> x.getValue().stream().anyMatch(h -> Rules.strength(h, res.conditions())
                      > Rules.strength(c, res.conditions())))))
          .findFirst();
    }

    Forecast forecast(Action a) { return forecasts.computeIfAbsent(a, this::judgeFuture); }

    Forecast judgeFuture(Action a) {
      var now = current(a);
      var remaining = new ArrayList<>(view.hand());
      remaining.remove(a.card());
      var certificate = now.lead() == Lead.SELF ? cashChain(remaining) : List.<Card>of();
      var windows = new ArrayList<Window>();
      int next = view.trickNumber().value() + 1;
      if (next <= TrickNumber.LAST) {
        TrickNumber number = new TrickNumber(next);
        for (Card c : remaining) {
          if (certificate.contains(c)) continue;
          if (c instanceof Joker && !number.isLast()) {
            var potential = new HashSet<Card>();
            for (Card point : unseen) {
              if (!now.onTable().contains(point) && point.points() > 0
                  && possible(point).stream().anyMatch(seat -> !seat.equals(view.self()))) potential.add(point);
            }
            boolean call = !view.hand().contains(Rules.gun(view.contract().trump()))
                && possible(Rules.gun(view.contract().trump())).stream()
                    .anyMatch(s -> !facts.teams().isAlly(s));
            windows.add(new Window(c, Entry.ACTIVE_JOKER, null, potential, call,
                friend.filter(s -> possible(mighty).contains(s)).isPresent()));
          } else if (c instanceof StandardCard s) {
            boolean guard = !s.equals(mighty) && !view.contract().trump().matches(s.suit())
                && facts.isSuitTop(s) && pressure.defense(s) && exposure.operatingSides().contains(s.suit());
            var targets = guard ? new HashSet<Card>(facts.locations().possiblePointCards(declarer, s.suit()))
                : new HashSet<Card>();
            targets.removeAll(now.onTable());
            boolean absolute = absoluteWin(c, number).isPresent();
            boolean strongTrump = view.contract().trump().matches(s.suit()) && !s.equals(mighty)
                && survival.survivesAfterSpending(s, ordinaryTrump(a.card()) ? 1 : 0);
            if (guard && !targets.isEmpty()) {
              windows.add(new Window(c, Entry.DECLARER_RETURNS_SUIT, s.suit(), targets, false,
                  exposure.friendPossibleCovers().contains(s.suit())));
            } else if (absolute || strongTrump || s.equals(mighty) || (facts.isSuitTop(s) && s.points() > 0)) {
              windows.add(new Window(c, absolute ? Entry.NEEDS_OUR_LEAD : Entry.ALLY_PROVIDES_ENTRY,
                  s.suit(), Set.of(), false, !absolute && exposure.friendPossibleCovers().contains(s.suit())));
            }
          }
        }
      }
      boolean vulnerableTrump = ordinaryTrump(a.card()) && a.card() instanceof StandardCard s
          && !survival.survives(s) && exposure.declarerTrump().minimum() > 0;
      // These are mutually exclusive next-trick lines. The best window is reported, not their sum.
      int conditionalOpportunity = windows.stream().mapToInt(w -> w.control().points()
          + Math.min(4, w.availableEnemyPoints().size())).max().orElse(0);
      // A lost current trick does not include any points already on the table. A ceiling for
      // the remaining cards only says "not ruled out", not that a playable path is proved.
      int remainingCardPoints = remaining.stream().mapToInt(Card::points).sum()
          + unseen.stream().filter(c -> !now.onTable().contains(c)).mapToInt(Card::points).sum();
      var routes = diagnoseBranches && needed > 0 && next <= TrickNumber.LAST
          ? lossRoutes(now, windows, new TrickNumber(next)) : List.<ScoreRoute>of();
      AfterLoss afterLoss = needed == 0 ? AfterLoss.NO_POINTS_NEEDED :
          remainingCardPoints < needed || next > TrickNumber.LAST ? AfterLoss.NO_REMAINING_PATH :
              routes.stream().anyMatch(r -> r.possiblePoints() >= needed)
                  ? AfterLoss.CONDITIONAL_ROUTE : AfterLoss.NOT_RULED_OUT;
      return new Forecast(a, needed, now, certificate, windows, exposure,
          Math.min(conditionalOpportunity, remainingCardPoints), afterLoss, routes, vulnerableTrump);
    }

    List<ScoreRoute> lossRoutes(Current now, List<Window> windows, TrickNumber number) {
      var routes = new ArrayList<ScoreRoute>();
      for (Window window : windows) {
        if (window.entry() != Entry.ACTIVE_JOKER && window.entry() != Entry.DECLARER_RETURNS_SUIT) continue;
        for (Suit suit : Suit.values()) {
          if (window.suit() != null && !window.suit().equals(suit)) continue;
          // An opposing player first has to choose this honor and suit. It is not a forecast
          // that they actually will, and these routes are mutually exclusive for this trick.
          for (Card attack : facts.cards().outsideCards(suit)) {
            if (attack.points() <= 0 || now.onTable().contains(attack)
                || !possible(attack).contains(declarer)
                || !facts.isSuitTop(attack) && window.entry() == Entry.ACTIVE_JOKER) continue;
            var cond = new TrickConditions(view.contract().trump(), suit, number, false);
            int hold = Rules.strength(window.control(), cond);
            if (hold <= Rules.strength(attack, cond)) continue;
            var feeders = new LinkedHashMap<Seat, List<Card>>();
            for (Seat seat : view.context().playOrder().seats()) {
              if (seat.equals(view.self()) || !facts.teams().isAlly(seat)) continue;
              feeders.put(seat, unseen.stream().filter(c -> c.points() > 0 && !c.equals(attack)
                  && !now.onTable().contains(c) && Rules.strength(c, cond) <= hold
                  && facts.locations().mayPlay(seat, c, cond)).toList());
            }
            var witness = matchedCards(feeders);
            witness.put(attack, declarer);
            if (window.control().points() > 0) witness.put(window.control(), view.self());
            boolean risk = window.callExposure() || window.friendCanInterrupt()
                || unseen.stream().anyMatch(c -> !c.equals(attack) && !now.onTable().contains(c)
                    && Rules.strength(c, cond) > hold && possible(c).stream()
                        .anyMatch(s -> !facts.teams().isAlly(s)));
            routes.add(new ScoreRoute(window.control(), suit, declarer, witness, witness.size(), risk));
          }
        }
      }
      return routes.stream().sorted(Comparator.comparing(ScoreRoute::specialOrFriendRisk)
          .thenComparing(Comparator.comparingInt(ScoreRoute::possiblePoints).reversed()))
          .limit(LIVE_FINALISTS).toList();
    }

    boolean ordinaryTrump(Card c) {
      return c instanceof StandardCard s && !c.equals(mighty) && view.contract().trump().matches(s.suit());
    }

    List<Card> cashChain(List<Card> remaining) {
      var free = new ArrayList<>(remaining);
      var result = new ArrayList<Card>();
      for (int offset = 1; offset <= CASH_HORIZON && view.trickNumber().value() + offset <= TrickNumber.LAST; offset++) {
        var n = new TrickNumber(view.trickNumber().value() + offset);
        var best = free.stream().filter(c -> absoluteWin(c, n).isPresent())
            .max(Comparator.comparingInt(Card::points).thenComparing(c -> !(c instanceof Joker)));
        if (best.isEmpty()) break;
        result.add(best.get()); free.remove(best.get());
      }
      return List.copyOf(result);
    }

    Optional<Action> absoluteWin(Card c, TrickNumber next) {
      // Do not project a legal Joker lead on the last trick; do not count opponents'
      // unplayed blockers as spent (including cards they might have discarded this trick).
      if (c instanceof Joker && next.isLast()) return Optional.empty();
      Action lead = c instanceof StandardCard s ? new StandardPlay(s, false)
          : new JokerLead(Suit.SPADE);
      var cond = Rules.conditionsFor(view.contract().trump(), next, lead);
      int own = Rules.strength(c, cond);
      return unseen.stream().noneMatch(x -> Rules.strength(x, cond) > own)
          ? Optional.of(lead) : Optional.empty();
    }
  }

  /** Maximum distinct point cards assignable to remaining seats, one card per seat. */
  static int matchingPoints(Map<Seat, List<Card>> candidates) {
    return matchedCards(candidates).size();
  }

  private static Map<Card, Seat> matchedCards(Map<Seat, List<Card>> candidates) {
    var assigned = new LinkedHashMap<Card, Seat>();
    for (Seat seat : candidates.keySet()) match(seat, candidates, assigned, new HashSet<>());
    return assigned;
  }

  private static boolean match(Seat seat, Map<Seat, List<Card>> candidates,
                               Map<Card, Seat> assigned, Set<Card> visited) {
    for (Card card : candidates.get(seat)) {
      if (card.points() <= 0 || !visited.add(card)) continue;
      Seat existing = assigned.get(card);
      if (existing == null || match(existing, candidates, assigned, visited)) {
        assigned.put(card, seat);
        return true;
      }
    }
    return false;
  }
}
