package mighty.ai.play;

import java.util.*;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.bidding.PublicContractHistory;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.rule.LegalActionContext;
import mighty.game.rule.LegalActions;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** 자기 패와 공개 제약으로 가능한 보유자를 구합니다. 미확인 묻은 패도 있으므로 존재를 확정하지 않습니다. */
public final class CardLocationInference {
  /** 현재 리드의 강제 따라내기를 반영한 보유 가능성입니다. 추정 신호는 확정 제약으로 쓰지 않습니다. */
  public boolean mayPlay(Seat seat, Card card, mighty.game.rule.TrickConditions conditions) {
    if (!possibleHolders(card).contains(seat)) return false;
    if (!(card instanceof StandardCard ordinary)
        || card.equals(Rules.mighty(view.contract().trump()))
        || ordinary.suit() == conditions.leadSuit()) return true;
    return countRange(seat, conditions.leadSuit()).minimum() == 0;
  }

  private final View view;
  private final CardKnowledge cards;
  private final PublicBehaviorInference behavior;
  private final Set<Seat> jokerCallNonHolders;
  private Distribution distribution;

  public CardLocationInference(View view, CardKnowledge cards) {
    this(view, cards, new PublicBehaviorInference(view));
  }

  CardLocationInference(View view, CardKnowledge cards, PublicBehaviorInference behavior) {
    this.view = view;
    this.cards = cards;
    this.behavior = behavior;
    Set<Seat> excluded = new HashSet<>();
    for (var completed : view.context().history()) {
      observeJokerCallResponses(completed.cards(), completed.number(), excluded);
    }
    observeJokerCallResponses(view.trick(), view.trickNumber(), excluded);
    jokerCallNonHolders = Set.copyOf(excluded);
  }

  /** 실제 콜에 조커·마이티 이외의 카드로 응답한 자리만 조커 보유에서 제외합니다. */
  public Set<Seat> jokerCallNonHolders() {
    return jokerCallNonHolders;
  }

  private void observeJokerCallResponses(
      List<PublicPlay> plays, TrickNumber number, Set<Seat> excluded) {
    if (plays.size() < 2
        || !Rules.conditionsFor(view.contract().trump(), number, plays.get(0).action())
            .jokerCalled()) {
      return;
    }
    for (int i = 1; i < plays.size(); i++) {
      var response = plays.get(i);
      if (response.action().card() instanceof Joker) {
        continue;
      }
      // 상대의 실제 패를 만들지 않습니다. 조커와 관측 카드가 공존했을 때
      // 그 응답이 합법인지 기존 게임 규칙에 물어, 강제 응답 예외도 함께 재사용합니다.
      var hypothetical =
          new LegalActionContext(
              List.of(Joker.INSTANCE, response.action().card()),
              view.contract().trump(),
              number,
              plays.subList(0, i));
      boolean couldAnswerWithJoker =
          LegalActions.legalActions(hypothetical).stream()
              .anyMatch(action -> action.card().equals(response.action().card()));
      if (!couldAnswerWithJoker) {
        excluded.add(response.seat());
      }
    }
  }

  /** 공개 행동이 지지하는 자리만 반환합니다. 비어 있으면 위치에 대한 행동 근거가 없습니다. */
  public Set<Seat> suggestedHolders(Card card) {
    Set<Seat> possible = possibleHolders(card);
    Set<Seat> suggested = new HashSet<>();
    behavior.holdingHints().stream()
        .filter(h -> h.card().equals(card))
        .map(PublicBehaviorInference.HoldingHint::seat)
        .filter(possible::contains)
        .forEach(suggested::add);
    return Set.copyOf(suggested);
  }

  /** 확률이 아닌 공개 행동 보정 계수입니다. 무문양 등 확정 제약을 먼저 적용합니다. */
  public double behavioralWeight(Seat seat, Card card) {
    if (!possibleHolders(card).contains(seat)) return 0;
    double support = suggestedHolders(card).contains(seat) ? 4.0 : 1.0;
    int missed =
        card instanceof StandardCard ordinary ? behavior.missedCaptures(seat, ordinary) : 0;
    // 같은 기회의 미포획·조커 우선 사용은 중복 가산하지 않습니다.
    double contrary =
        Math.max(
            missed,
            card instanceof StandardCard ordinary
                    && behavior.bypassedOrdinaryControl(seat, ordinary)
                ? 1
                : 0);
    if (seat.equals(view.context().declarer()) && card instanceof StandardCard ordinary)
      contrary = Math.max(contrary, behavior.trumpHonorEvidence(ordinary));
    if (card instanceof StandardCard ordinary
        && ordinary.points() == 0
        && cheapAlternativeUnlikely(seat, ordinary.suit())) contrary = Math.max(contrary, 1);
    return support * Math.pow(0.25, Math.min(3, contrary));
  }

  /** 가능한 위치 중 행동 반증이 상대적으로 적은 자리입니다. 확정 제거와 분리합니다. */
  public boolean supportedHolder(Seat seat, Card card) {
    double best =
        possibleHolders(card).stream().mapToDouble(s -> behavioralWeight(s, card)).max().orElse(0);
    return best > 0 && behavioralWeight(seat, card) >= best * 0.5;
  }

  /** 합법적인 가상 제출을 조건으로 네 문양과 특수 카드의 남은 자리 수를 함께 좁힙니다. */
  public java.util.Optional<java.util.Map<Suit, CountRange>> afterPlay(
      Seat seat, Card played, mighty.game.rule.TrickConditions conditions) {
    if (!mayPlay(seat, played, conditions)) return java.util.Optional.empty();
    var mighty = Rules.mighty(view.contract().trump());
    var ranges = new java.util.EnumMap<Suit, CountRange>(Suit.class);
    if (seat.equals(view.self())) {
      for (Suit suit : Suit.values()) {
        int count =
            (int)
                view.hand().stream()
                    .filter(
                        c ->
                            !c.equals(played)
                                && !c.equals(mighty)
                                && c instanceof StandardCard standard
                                && standard.suit() == suit)
                    .count();
        ranges.put(suit, new CountRange(count, count));
      }
      return java.util.Optional.of(java.util.Map.copyOf(ranges));
    }
    int slots = remaining(seat) - 1;
    if (slots < 0) return java.util.Optional.empty();
    for (Suit suit : Suit.values()) ranges.put(suit, countRange(seat, suit));
    if (played instanceof StandardCard ordinary && !played.equals(mighty)) {
      if (ordinary.suit() != conditions.leadSuit() && conditions.leadSuit() != null)
        ranges.put(conditions.leadSuit(), new CountRange(0, 0));
      var before = ranges.get(ordinary.suit());
      if (before.maximum() < 1) return java.util.Optional.empty();
      ranges.put(
          ordinary.suit(), new CountRange(Math.max(0, before.minimum() - 1), before.maximum() - 1));
    }
    int specialMaximum = 0;
    if (!played.equals(mighty) && possibleHolders(mighty).contains(seat)) specialMaximum++;
    if (!(played instanceof Joker) && possibleHolders(Joker.INSTANCE).contains(seat))
      specialMaximum++;
    boolean changed;
    do {
      changed = false;
      int minimum = ranges.values().stream().mapToInt(CountRange::minimum).sum();
      int maximum = ranges.values().stream().mapToInt(CountRange::maximum).sum();
      if (minimum > slots || maximum + specialMaximum < slots) return java.util.Optional.empty();
      for (Suit suit : Suit.values()) {
        var old = ranges.get(suit);
        int low = Math.max(old.minimum(), slots - (maximum - old.maximum()) - specialMaximum);
        int high = Math.min(old.maximum(), slots - (minimum - old.minimum()));
        if (low > high) return java.util.Optional.empty();
        if (low != old.minimum() || high != old.maximum()) {
          ranges.put(suit, new CountRange(low, high));
          changed = true;
        }
      }
    } while (changed);
    return java.util.Optional.of(java.util.Map.copyOf(ranges));
  }

  public record CountRange(int minimum, int maximum) {}

  /** 문양별 잔여 장수의 보수적 범위. 비주공에게는 묻힌 세 장의 가능성을 남깁니다. */
  private CountRange unconstrainedRange(Seat seat, Suit suit) {
    var mighty = Rules.mighty(view.contract().trump());
    if (seat.equals(view.self())) {
      int count =
          (int)
              view.hand().stream()
                  .filter(c -> c instanceof StandardCard s && s.suit() == suit && !c.equals(mighty))
                  .count();
      return new CountRange(count, count);
    }
    var unseen = cards.outsideCards(suit).stream().filter(c -> !c.equals(mighty)).toList();
    int maximum =
        Math.min(
            remaining(seat),
            (int) unseen.stream().filter(c -> possibleHolders(c).contains(seat)).count());
    int elsewhere = view.privateInfo() instanceof mighty.game.observation.DeclarerInfo ? 0 : 3;
    for (Seat other : view.context().playOrder().seats()) {
      if (other.equals(seat) || other.equals(view.self())) continue;
      elsewhere +=
          Math.min(
              remaining(other),
              (int) unseen.stream().filter(c -> possibleHolders(c).contains(other)).count());
    }
    return new CountRange(Math.min(maximum, Math.max(0, unseen.size() - elsewhere)), maximum);
  }

  /** 일반 기루와 나머지 카드의 보수적 범위. 특수카드도 나머지에 포함됩니다. */
  public record RemainingResources(CountRange trumps, CountRange nonTrumps) {}

  public RemainingResources remainingResources(Seat seat) {
    if (view.contract().trump() == Trump.NO_TRUMP) {
      return new RemainingResources(
          new CountRange(0, 0), new CountRange(remaining(seat), remaining(seat)));
    }
    Suit suit = PublicContractHistory.suitOf(view.contract().trump()).orElseThrow();
    var range = countRange(seat, suit);
    int size = remaining(seat);
    return new RemainingResources(
        range,
        new CountRange(Math.max(0, size - range.maximum()), Math.max(0, size - range.minimum())));
  }

  private int remaining(Seat seat) {
    return Math.max(
        0,
        10
            - view.context().history().size()
            - (int) view.trick().stream().filter(p -> p.seat().equals(seat)).count());
  }

  private Set<Seat> initialHolders(Card card) {
    if (view.hand().contains(card)) return Set.of(view.self());
    if (!cards.outsideCards().contains(card)) return Set.of();
    Set<Seat> result = new HashSet<>();
    for (Seat seat : view.context().playOrder().seats()) {
      if (seat.equals(view.self())) continue;
      if (card instanceof Joker && jokerCallNonHolders.contains(seat)) continue;
      long submitted = view.trick().stream().filter(p -> p.seat().equals(seat)).count();
      if (10 - view.context().history().size() - submitted <= 0) continue;
      // 마이티는 문양을 따르지 않아도 되므로 일반 무문양 증거로 배제하지 않습니다.
      if (card instanceof StandardCard ordinary
          && !card.equals(Rules.mighty(view.contract().trump()))
          && cards.isVoid(seat, ordinary.suit())) continue;
      if (view.friendSelection() instanceof CardFriend called && called.card().equals(card)) {
        if (seat.equals(view.context().declarer())) continue;
        if (view.context().friendStatus() instanceof RevealedFriend friend
            && !seat.equals(friend.seat())) continue;
      }
      result.add(seat);
    }
    return Set.copyOf(result);
  }

  /** 행동 증거도 현재 장수와 양립해야 합니다. 낮은 카드 보유가 강제되면 짧음 추정을 쓰지 않습니다. */
  public boolean cheapAlternativeUnlikely(Seat seat, Suit suit) {
    if (behavior.expensiveFollow(seat, suit).isEmpty()
        && !behavior.pointOnlyJokerProtection(seat, suit)) return false;
    long honors =
        cards.outsideCards(suit).stream()
            .filter(card -> card.points() > 0)
            .filter(card -> !card.equals(Rules.mighty(view.contract().trump())))
            .filter(card -> possibleHolders(card).contains(seat))
            .count();
    return countRange(seat, suit).minimum() <= honors;
  }

  public enum VoidEvidence {
    NONE,
    OBSERVED,
    COUNTED
  }

  public VoidEvidence voidEvidence(Seat seat, Suit suit) {
    if (cards.isVoid(seat, suit)) return VoidEvidence.OBSERVED;
    return countRange(seat, suit).maximum() == 0 ? VoidEvidence.COUNTED : VoidEvidence.NONE;
  }

  public CountRange countRange(Seat seat, Suit suit) {
    if (seat.equals(view.self())) return unconstrainedRange(seat, suit);
    var d = distribution();
    int row = d.seats.indexOf(seat);
    return !d.valid || row < 0
        ? unconstrainedRange(seat, suit)
        : new CountRange(d.minimum[row][suit.ordinal()], d.maximum[row][suit.ordinal()]);
  }

  public Set<Seat> possibleHolders(Card card) {
    if (view.hand().contains(card)) return Set.of(view.self());
    var d = distribution();
    if (!d.valid) return initialHolders(card);
    Integer mask = d.domains.get(card);
    if (mask == null) return Set.of();
    Set<Seat> result = new HashSet<>();
    for (int i = 0; i < d.seats.size(); i++) if ((mask & (1 << i)) != 0) result.add(d.seats.get(i));
    return Set.copyOf(result);
  }

  /** Unlike possibleHolders, this also rules out the concealed burial. */
  public boolean guaranteedInHand(Seat seat, Card card) {
    if (seat.equals(view.self())) return view.hand().contains(card);
    var d = distribution();
    int row = d.seats.indexOf(seat);
    return d.valid && row >= 0 && d.domains.getOrDefault(card, 0) == (1 << row);
  }

  private Distribution distribution() {
    if (distribution == null) distribution = new Distribution();
    return distribution;
  }

  /** 네 문양·특수카드가 같은 손패 칸을 차지한다는 확정 제약만 전파합니다. */
  private final class Distribution {
    final List<Seat> seats =
        view.context().playOrder().seats().stream()
            .filter(seat -> !seat.equals(view.self()))
            .toList();
    final Map<Card, Integer> domains = new LinkedHashMap<>();
    final int rows =
        seats.size() + (view.privateInfo() instanceof mighty.game.observation.DeclarerInfo ? 0 : 1);
    final int[] capacity = new int[rows];
    final int[][] minimum = new int[rows][6];
    final int[][] maximum = new int[rows][6];
    boolean valid = true;

    Distribution() {
      int[] totals = new int[6];
      for (int row = 0; row < seats.size(); row++) capacity[row] = remaining(seats.get(row));
      if (rows > seats.size()) capacity[rows - 1] = 3;
      for (Card card : cards.outsideCards()) {
        int mask = 0;
        var holders = initialHolders(card);
        for (int row = 0; row < seats.size(); row++)
          if (holders.contains(seats.get(row))) mask |= 1 << row;
        boolean called = view.friendSelection() instanceof CardFriend f && f.card().equals(card);
        if (rows > seats.size() && !called) mask |= 1 << (rows - 1);
        domains.put(card, mask);
        totals[category(card)]++;
      }
      if (Arrays.stream(capacity).sum() != domains.size()) {
        valid = false;
        return;
      }
      boolean changed;
      do {
        changed = pruneSaturatedSeats();
        if (!valid) return;
        initializeBounds();
        tightenBounds(totals);
        if (!valid) return;
        changed |= pruneByBounds();
      } while (valid && changed);
    }

    /** 일부 자리의 남은 칸이 전부 찼으면 다른 카드가 그 자리로 갈 수 없습니다. */
    private boolean pruneSaturatedSeats() {
      boolean changed = false;
      if (domains.containsValue(0)) {
        valid = false;
        return false;
      }
      for (int subset = 1; subset < (1 << rows); subset++) {
        int slots = 0, confined = 0;
        for (int row = 0; row < rows; row++) if ((subset & (1 << row)) != 0) slots += capacity[row];
        for (int mask : domains.values()) if ((mask & ~subset) == 0) confined++;
        if (confined > slots) {
          valid = false;
          return false;
        }
        if (confined != slots) continue;
        for (var entry : domains.entrySet()) {
          int mask = entry.getValue();
          if ((mask & ~subset) != 0 && (mask & subset) != 0) {
            entry.setValue(mask & ~subset);
            changed = true;
          }
        }
      }
      return changed;
    }

    private void initializeBounds() {
      for (int row = 0; row < rows; row++) {
        Arrays.fill(minimum[row], 0);
        Arrays.fill(maximum[row], 0);
        for (var entry : domains.entrySet())
          if ((entry.getValue() & (1 << row)) != 0) {
            int category = category(entry.getKey());
            maximum[row][category]++;
            if (Integer.bitCount(entry.getValue()) == 1) minimum[row][category]++;
          }
      }
    }

    /** 행은 한 사람의 손패 칸, 열은 네 문양·마이티·조커의 총 장수입니다. */
    private void tightenBounds(int[] totals) {
      boolean changed;
      do {
        changed = false;
        for (int row = 0; row < rows; row++)
          for (int category = 0; category < totals.length; category++) {
            int otherMin = 0, otherMax = 0, elseMin = 0, elseMax = 0;
            for (int c = 0; c < totals.length; c++)
              if (c != category) {
                otherMin += minimum[row][c];
                otherMax += maximum[row][c];
              }
            for (int r = 0; r < rows; r++)
              if (r != row) {
                elseMin += minimum[r][category];
                elseMax += maximum[r][category];
              }
            int lo =
                Math.max(
                    minimum[row][category],
                    Math.max(capacity[row] - otherMax, totals[category] - elseMax));
            int hi =
                Math.min(
                    maximum[row][category],
                    Math.min(capacity[row] - otherMin, totals[category] - elseMin));
            if (lo > hi) {
              valid = false;
              return;
            }
            changed |= lo != minimum[row][category] || hi != maximum[row][category];
            minimum[row][category] = lo;
            maximum[row][category] = hi;
          }
      } while (changed);
    }

    private boolean pruneByBounds() {
      boolean changed = false;
      for (int row = 0; row < rows; row++)
        for (int category = 0; category < 6; category++) {
          int possible = 0;
          for (var entry : domains.entrySet())
            if (category(entry.getKey()) == category && (entry.getValue() & (1 << row)) != 0)
              possible++;
          for (var entry : domains.entrySet())
            if (category(entry.getKey()) == category && (entry.getValue() & (1 << row)) != 0) {
              int before = entry.getValue();
              if (maximum[row][category] == 0) entry.setValue(before & ~(1 << row));
              else if (minimum[row][category] == possible) entry.setValue(1 << row);
              if (entry.getValue() == 0) {
                valid = false;
                return false;
              }
              changed |= before != entry.getValue();
            }
        }
      return changed;
    }

    int category(Card card) {
      if (card instanceof Joker) return 5;
      if (card.equals(Rules.mighty(view.contract().trump()))) return 4;
      return ((StandardCard) card).suit().ordinal();
    }
  }

  /** 해당 자리의 미소모 점수 위협 후보입니다. 실제 보유 장수나 승리 횟수는 아닙니다. */
  public List<StandardCard> possiblePointCards(Seat seat, Suit suit) {
    return cards.outsideCards(suit).stream()
        .filter(c -> c.points() > 0 && !c.equals(Rules.mighty(view.contract().trump())))
        .filter(c -> possibleHolders(c).contains(seat))
        .toList();
  }
}
