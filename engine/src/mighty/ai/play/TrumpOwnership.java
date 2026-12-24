package mighty.ai.play;

import java.util.*;
import mighty.game.Seat;
import mighty.game.action.StandardPlay;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** 공개 행동의 잔여 장수 추론입니다. 확정 무문양과 카드 제거에는 사용하지 않습니다. */
public final class TrumpOwnership {

  private final Set<Seat> likelyShort;
  private final View view;
  private Boolean exposedLooseSide;
  private final CardKnowledge cards;

  public TrumpOwnership(View view, CardKnowledge cards) {
    this.view = view;
    this.cards = cards;
    Set<Seat> shortSeats = new HashSet<>();
    Set<Card> spent = new HashSet<>();
    for (var trick : view.context().history()) {
      observe(trick.cards(), view, shortSeats, spent);
      trick.cards().forEach(p -> spent.add(p.action().card()));
    }
    observe(view.trick(), view, shortSeats, spent);
    likelyShort = Set.copyOf(shortSeats);
  }

  /** 확정 장수 범위와 별개인, 한 번의 추가 회전이 잃을 간 자원의 비교입니다. */
  public record ExchangeOutlook(
      Map<Seat, CardLocationInference.CountRange> enemyRanges,
      int alliedParticipants,
      int enemyParticipants,
      boolean ownTopControls,
      boolean losesInitiative) {
    public boolean wastesAlliedControl() {
      return alliedParticipants > enemyParticipants && enemyParticipants <= 1 && losesInitiative;
    }
  }

  public ExchangeOutlook exchangeOutlook(PlayFacts facts) {
    if (view.contract().trump() == Trump.NO_TRUMP) {
      return new ExchangeOutlook(Map.of(), 0, 0, false, false);
    }
    Suit suit =
        mighty.game.bidding.PublicContractHistory.suitOf(view.contract().trump()).orElseThrow();
    Map<Seat, CardLocationInference.CountRange> ranges = new LinkedHashMap<>();
    int allies = own().isEmpty() ? 0 : 1;
    for (Seat seat : view.context().playOrder().seats()) {
      if (seat.equals(view.self())) continue;
      var range = facts.locations().countRange(seat, suit);
      if (facts.teams().isAlly(seat)) {
        // 미확정 보유는 확정 장수로 부풀리지 않고 교환 위험에만 사용합니다.
        if (range.maximum() > 0) allies++;
      } else {
        ranges.put(seat, range);
      }
    }
    int enemies = (int) ranges.values().stream().filter(range -> range.maximum() > 0).count();
    var top = own().stream().max(Comparator.comparingInt(card -> card.rank().value()));
    boolean controls = top.filter(facts::isSuitTop).isPresent();
    boolean specialMayHelp =
        cards.outsideCards().contains(Rules.mighty(view.contract().trump()))
            || cards.outsideCards().contains(Joker.INSTANCE);
    boolean shortEnemy =
        ranges.values().stream().mapToInt(CardLocationInference.CountRange::maximum).max().orElse(0)
            <= own().size() + Math.max(0, allies - 1);
    return new ExchangeOutlook(
        Map.copyOf(ranges),
        allies,
        enemies,
        controls,
        top.isPresent() && !controls && !specialMayHelp && shortEnemy);
  }

  public boolean likelyShort(Seat seat) {
    return likelyShort.contains(seat);
  }

  public Set<Seat> likelyShortSeats() {
    return likelyShort;
  }

  /** 강제로 나온 점수와 잔여 낮은 기루의 불확실성을 비교하는 운영 신호입니다. 확정 무기루가 아닙니다. */
  public boolean avoidExchange(PlayFacts facts) {
    var suit = Arrays.stream(Suit.values()).filter(view.contract().trump()::matches).findFirst();
    if (suit.isEmpty()) {
      return false;
    }
    var live =
        view.context().playOrder().seats().stream()
            .filter(s -> !facts.teams().isAlly(s))
            .filter(s -> !facts.cards().isVoid(s, suit.get()))
            .toList();
    if (live.isEmpty()) {
      return false;
    }
    Map<Seat, Integer> possibleRemainder = new HashMap<>();
    Set<Card> spent = new HashSet<>();
    Card mighty = Rules.mighty(view.contract().trump());
    for (var trick : view.context().history()) {
      boolean mightyPlayed = trick.cards().stream().anyMatch(p -> p.action().card().equals(mighty));
      for (int index = 0; index < trick.cards().size(); index++) {
        var play = trick.cards().get(index);
        if (live.contains(play.seat())
            && play.action().card() instanceof StandardCard card
            && card.suit() == suit.get()) {
          long higher =
              Arrays.stream(Rank.values())
                  .filter(rank -> rank.value() > card.rank().value())
                  .map(rank -> new StandardCard(card.suit(), rank))
                  .filter(c -> !c.equals(mighty) && !spent.contains(c))
                  .count();
          boolean ruffed =
              !view.contract()
                  .trump()
                  .matches(
                      Rules.conditionsFor(
                              view.contract().trump(),
                              trick.number(),
                              trick.cards().get(0).action())
                          .leadSuit());
          if (ruffed && card.points() > 0 && higher == 0 && remainingCount() <= 1) {
            possibleRemainder.put(play.seat(), 0);
          } else if (card.points() == 0) {
            possibleRemainder.remove(play.seat());
          } else if (index > 0 && mightyPlayed && higher <= 1) {
            possibleRemainder.put(play.seat(), (int) higher);
          } else if (possibleRemainder.containsKey(play.seat()) && higher <= 1) {
            possibleRemainder.put(play.seat(), (int) higher);
          } else if (index > 0
              && play.seat() != trick.leader()
              && trick.cards().get(0).action().card() instanceof StandardCard lead
              && view.contract().trump().matches(lead.suit())
              && lead.rank().value() > card.rank().value()
              && higher <= 2) {
            possibleRemainder.put(play.seat(), Math.max(0, (int) higher - 1));
          } else {
            possibleRemainder.remove(play.seat());
          }
        }
        spent.add(play.action().card());
      }
    }
    // 모든 야당 후보에 점수 제출 근거가 있고 불확실한 낮은 잔여가 한 장 정도이면 교환을 멈춥니다.
    return live.stream().allMatch(possibleRemainder::containsKey)
        && live.stream().mapToInt(possibleRemainder::get).sum() <= 1;
  }

  /** 반환 판단 전용 소진 추정. 실제 무기루나 카드 위치 확정에는 사용하지 않습니다. */
  public Set<Seat> likelyDepletedOpponents(PlayFacts facts) {
    Set<Seat> depleted = new HashSet<>();
    var trump = view.contract().trump();
    var lowerCandidates = outside();
    for (var trick : view.context().history()) {
      List<PublicPlay> plays = trick.cards();
      for (int i = 0; i < plays.size(); i++) {
        var play = plays.get(i);
        if (facts.teams().isAlly(play.seat())
            || !(play.action().card() instanceof StandardCard card)
            || !trump.matches(card.suit())) {
          continue;
        }
        // 뒤에 기루가 다시 나왔다면 이전 소진 추정은 취소합니다.
        depleted.remove(play.seat());
        if (i == 0 || i == plays.size() - 1 || card.points() == 0) {
          continue;
        }
        var ahead = Rules.currentWinner(trump, trick.number(), plays.subList(0, i)).orElseThrow();
        var conditions = Rules.conditionsFor(trump, trick.number(), plays.get(0).action());
        // 앞 야당의 승리를 바꿀 필요가 없었던 경우만 증거로 삼습니다.
        if (facts.teams().isAlly(ahead.seat())
            || Rules.strength(card, conditions)
                > Rules.strength(ahead.action().card(), conditions)) {
          continue;
        }
        int position = i;
        boolean lowerWasPlausible =
            lowerCandidates.stream()
                .filter(lower -> lower.rank().value() < card.rank().value())
                .anyMatch(
                    lower -> {
                      if (!facts.locations().possibleHolders(lower).contains(play.seat())) {
                        return false;
                      }
                      var alternative = new ArrayList<>(plays);
                      alternative.set(
                          position, new PublicPlay(play.seat(), new StandardPlay(lower, false)));
                      return Rules.currentWinner(trump, trick.number(), alternative)
                          .orElseThrow()
                          .seat()
                          .equals(trick.winner());
                    });
        if (lowerWasPlausible) {
          depleted.add(play.seat());
        }
      }
    }
    return Set.copyOf(depleted);
  }

  /** 자기 기루와 미확인 기루는 관측자의 개인 정보 범위를 유지합니다. */
  public List<StandardCard> own() {
    return view.hand().stream()
        .filter(c -> c instanceof StandardCard card && view.contract().trump().matches(card.suit()))
        .map(StandardCard.class::cast)
        .toList();
  }

  public List<StandardCard> outside() {
    return cards.outsideCards().stream()
        .filter(c -> c instanceof StandardCard card && view.contract().trump().matches(card.suit()))
        .map(StandardCard.class::cast)
        .toList();
  }

  public int remainingCount() {
    return own().size() + outside().size();
  }

  public int remainingHand(Seat seat) {
    return 10
        - view.context().history().size()
        - (view.trick().stream().anyMatch(p -> p.seat().equals(seat)) ? 1 : 0);
  }

  /** 소유 추정은 확정 제거에 쓰지 않고 가능한 자리의 가중치로만 사용합니다. */
  public Map<Seat, Double> ownerProbabilities(StandardCard card, PlayFacts facts) {
    for (var seat : view.context().playOrder().seats()) {
      if (facts.locations().guaranteedInHand(seat, card)) return Map.of(seat, 1.0);
    }
    if (own().contains(card)) {
      return Map.of(view.self(), 1.0);
    }
    if (!outside().contains(card)) {
      return Map.of();
    }
    Map<Seat, Double> weights = new LinkedHashMap<>();
    for (Seat seat : view.context().playOrder().seats()) {
      if (!facts.locations().possibleHolders(card).contains(seat)) {
        continue;
      }
      double weight = likelyShort(seat) ? 0.08 : seat.equals(view.context().declarer()) ? 2.0 : 1.0;
      weights.put(seat, weight * facts.locations().behavioralWeight(seat, card));
    }
    if (!facts.behavior().bypassedOrdinaryControl(view.context().declarer(), card)) {
      adjustForTrumpRounds(weights);
    }
    // 낮은 기루 선출의 반증은 behavioralWeight에서 한 번만 반영합니다.
    double buried = burialAllowance();
    double total = weights.values().stream().mapToDouble(Double::doubleValue).sum() + buried;
    if (total == 0) {
      return Map.of();
    }
    weights.replaceAll((seat, w) -> w / total);
    return Map.copyOf(weights);
  }

  // 버릴 사이드가 모자라 기루까지 묻었다면, 하위 사이드를 손에 남길 이유가 없다.
  // 정상 운영의 추정에만 사용한다. 합법 배분과 확정 보유 범위는 그대로 둔다.
  private double burialAllowance() {
    if (view.privateInfo() instanceof mighty.game.observation.DeclarerInfo) return 0;
    if (exposedLooseSide == null) {
      var trump = view.contract().trump();
      var mighty = Rules.mighty(trump);
      var declarer = view.context().declarer();
      List<StandardCard> sides = new ArrayList<>();
      Map<Suit, Integer> higher = new EnumMap<>(Suit.class);
      for (var card : view.hand()) {
        if (card instanceof StandardCard c && !c.equals(mighty)) {
          higher.merge(c.suit(), c.rank().value(), Math::max);
        }
      }
      var plays = java.util.stream.Stream.concat(
          view.context().history().stream().flatMap(t -> t.cards().stream()), view.trick().stream());
      plays.forEach(p -> {
        if (p.action().card() instanceof StandardCard c && !c.equals(mighty)
            && !trump.matches(c.suit())) {
          if (p.seat().equals(declarer)) sides.add(c);
          else higher.merge(c.suit(), c.rank().value(), Math::max);
        }
      });
      exposedLooseSide = sides.stream()
          .anyMatch(c -> higher.getOrDefault(c.suit(), 0) > c.rank().value());
    }
    return exposedLooseSide ? 0 : 0.3;
  }

  private void adjustForTrumpRounds(Map<Seat, Double> weights) {
    int rounds = 0;
    var trump = view.contract().trump();
    for (var trick : view.context().history()) {
      var first = trick.cards().get(0);
      if (trump.matches(Rules.conditionsFor(trump, trick.number(), first.action()).leadSuit())) {
        rounds++;
      } else if (rounds >= 2 && first.seat().equals(view.context().declarer())) {
        reinforceDeclarer(weights);
        return;
      }
    }
    if (rounds >= 2 && !view.trick().isEmpty()) {
      var lead = view.trick().get(0);
      if (lead.seat().equals(view.context().declarer())
          && !trump.matches(Rules.conditionsFor(trump, view.trickNumber(), lead.action()).leadSuit())) {
        reinforceDeclarer(weights);
      }
    }
  }

  private void reinforceDeclarer(Map<Seat, Double> weights) {
    var declarer = view.context().declarer();
    // 직접 지나친 상위를 일반적인 순회 근거로 다시 주공에게 몰지 않는다.
    boolean onlyDeclarer = weights.keySet().stream().allMatch(declarer::equals);
    weights.computeIfPresent(declarer, (seat, w) -> w * (onlyDeclarer ? 12 : 2));
  }

  /**
   * 주공이 조커로 건너뛴 탑과 야당의 차상위 간을 교차 확인한다.
   * 더 낮은 점수 기루까지 함께 남아야 연결 상위를 보존하는 간과 구별할 수 있다.
   */
  public Optional<Seat> supportedRuffer(StandardCard top, PlayFacts facts) {
    var declarer = view.context().declarer();
    var trump = view.contract().trump();
    if (!trump.matches(top.suit()) || !facts.behavior().bypassedOrdinaryControl(declarer, top)
        || !view.publicCardHistory().hasBeenPlayed(Rules.mighty(trump))) return Optional.empty();
    Set<Card> spent = new HashSet<>();
    for (var trick : view.context().history()) {
      var seat = trick.winner();
      var winning = trick.cards().stream().filter(p -> p.seat().equals(seat))
          .findFirst().orElseThrow().action().card();
      if (winning instanceof StandardCard cut && cut.suit() == top.suit()
          && cut.points() > 0 && cut.rank().value() < top.rank().value()
          && spent.contains(Joker.INSTANCE) && spent.contains(Rules.mighty(trump))
          && !trump.matches(Rules.conditionsFor(trump, trick.number(),
              trick.cards().get(0).action()).leadSuit())
          && facts.remainingSeats().contains(seat) && facts.teams().isAlly(seat)
          && facts.locations().possibleHolders(top).contains(seat)) {
        var remaining = Arrays.stream(Rank.values())
            .map(rank -> new StandardCard(top.suit(), rank))
            .filter(c -> !spent.contains(c) && c.points() > 0)
            .sorted(Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed())
            .toList();
        if (remaining.size() >= 3 && remaining.get(0).equals(top) && remaining.get(1).equals(cut)) {
          var lower = remaining.get(2);
          if (outside().contains(lower)
              && facts.locations().jointOwnership(Map.of(top, seat, lower, declarer)).orElse(0) > 0) {
            return Optional.of(seat);
          }
        }
      }
      trick.cards().forEach(p -> spent.add(p.action().card()));
    }
    return Optional.empty();
  }

  public double expectedCount(Seat seat, PlayFacts facts) {
    if (seat.equals(view.self())) {
      return own().size();
    }
    var suit = Arrays.stream(Suit.values()).filter(view.contract().trump()::matches).findFirst();
    if (suit.isEmpty()) return 0;
    var range = facts.locations().countRange(seat, suit.get());
    double estimate =
        outside().stream()
            .mapToDouble(c -> ownerProbabilities(c, facts).getOrDefault(seat, 0.0))
            .sum();
    return Math.max(range.minimum(), Math.min(range.maximum(), estimate));
  }

  /** 이번 사이드를 놓치면 공격 기회가 사라질 수 있다는 소프트 추정입니다. */
  public boolean likelyLastSide(Seat seat, PlayFacts facts) {
    if (view.contract().trump() == Trump.NO_TRUMP || outside().isEmpty()) {
      return false;
    }
    int hand = remainingHand(seat);
    if (hand <= 0) return false;
    var suit = outside().get(0).suit();
    var range = facts.locations().countRange(seat, suit);
    if (range.minimum() >= hand - 1 && range.minimum() > 0) return true;
    boolean concentrated =
        outside().stream()
            .allMatch(c -> facts.locations().possibleHolders(c).stream().allMatch(seat::equals));
    if (hand > 4 && !concentrated) return false;
    double trumps = expectedCount(seat, facts);
    return trumps >= Math.max(1, hand - 0.75);
  }

  /** 모든 역할이 같은 공개 무문양과 짧은 기루 신호를 참조합니다. */
  public boolean enemiesMayHold(PlayFacts facts) {
    return outside().stream()
        .anyMatch(
            card ->
                view.context().playOrder().seats().stream()
                    .filter(seat -> !facts.teams().isAlly(seat))
                    .anyMatch(seat -> facts.locations().possibleHolders(card).contains(seat)));
  }

  private static void observe(List<PublicPlay> plays, View view, Set<Seat> seats, Set<Card> spent) {
    if (plays.isEmpty()
        || !(plays.get(0).action().card() instanceof StandardCard lead)
        || !view.contract().trump().matches(lead.suit())) {
      return;
    }
    boolean topLead =
        Arrays.stream(Rank.values())
            .filter(rank -> rank.value() > lead.rank().value())
            .map(rank -> new StandardCard(lead.suit(), rank))
            .noneMatch(c -> !c.equals(Rules.mighty(view.contract().trump())) && !spent.contains(c));
    for (PublicPlay play : plays.subList(1, plays.size())) {
      if (!(play.action().card() instanceof StandardCard card)
          || card.suit() != lead.suit()
          || card.equals(Rules.mighty(view.contract().trump()))) {
        continue;
      }
      if (topLead && card.points() > 0) {
        seats.add(play.seat());
      } else if (card.points() == 0) {
        seats.remove(play.seat());
      }
    }
  }
}
