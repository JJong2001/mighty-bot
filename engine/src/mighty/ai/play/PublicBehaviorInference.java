package mighty.ai.play;

import java.util.*;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** 자기 패·버림패·역할을 읽지 않고 모든 관측자가 공유할 공개 행동 증거만 구성합니다. */
public final class PublicBehaviorInference {

  public enum SupportEvidence {
    ANSWERED_REQUEST,
    RETURNED_TRUMP,
    CONTINUED_WITH_TOP
  }

  private enum SupportPattern {
    NONE, CORROBORATED, TRUMP_RETURN, CONFIRMED_RETURN, ALL_SIGNALS;

    static SupportPattern from(Set<SupportEvidence> evidence, boolean attacked) {
      boolean complete = evidence.size() == SupportEvidence.values().length;
      if (attacked) return complete ? CORROBORATED : NONE;
      if (complete) return ALL_SIGNALS;
      if (evidence.contains(SupportEvidence.RETURNED_TRUMP))
        return evidence.size() > 1 ? CONFIRMED_RETURN : TRUMP_RETURN;
      return evidence.size() > 1 ? CORROBORATED : NONE;
    }
  }

  public enum HoldingEvidence {
    INDEPENDENT_FRIEND_OPENING_HONOR,
    CONNECTED_SUPPORT_HONOR,
    DECLARER_GUN_LEAD
  }

  public record HoldingHint(
      Seat seat, Card card, HoldingEvidence evidence, BoardInference.HoldingAssessment strength) {}

  private final List<HoldingHint> holdingHints;
  private final Map<Seat, Map<Suit, ConsumptionEvidence>> consumption;

  private final Set<Seat> likelyFriends;
  private final Map<Seat, Set<SupportEvidence>> support;
  private final Map<Seat, Integer> missedJokerCaptures;
  private final List<JokerOpportunity> jokerOpportunities;
  private final List<JokerProtectionEvidence> jokerProtections;

  public record MissedHonor(Seat seat, StandardCard card) {}

  private final Map<MissedHonor, Integer> missedHonors;
  private final Set<MissedHonor> bypassedOrdinaryControls;
  private final boolean trumpAceBypassedAgainstKing;
  private final Map<StandardCard, Double> trumpHonorEvidence;
  private final Set<StandardCard> passedSingleHonors;

  /** 상대 기루에 맞고도 쓰지 않은 바로 위 상위입니다. 보유 불가를 뜻하지 않습니다. */
  public boolean declarerPassedTrumpHonor(StandardCard card) {
    return passedSingleHonors.contains(card);
  }

  double trumpHonorEvidence(StandardCard card) {
    return trumpHonorEvidence.getOrDefault(card, 0.0);
  }

  /** 일반 카드로 합법 승리할 수 있는데 조커를 먼저 쓴 전략적 반증입니다. 확정 배제는 아닙니다. */
  public boolean bypassedOrdinaryControl(Seat seat, StandardCard card) {
    return bypassedOrdinaryControls.contains(new MissedHonor(seat, card));
  }

  public boolean trumpAceBypassedAgainstKing() {
    return trumpAceBypassedAgainstKing;
  }

  public PublicBehaviorInference(View view) {
    this(view, new CardKnowledge(view));
  }

  PublicBehaviorInference(View view, CardKnowledge knowledge) {
    List<HoldingHint> hints = new ArrayList<>();
    Set<Card> earlierSignals = new HashSet<>();
    for (var trick : view.context().history()) {
      BoardInference.observeLead(view, trick.cards(), trick.number(), hints);
      BoardInference.observeConnectedSupport(
          view, trick.cards(), trick.number(), hints, earlierSignals);
      trick.cards().forEach(play -> earlierSignals.add(play.action().card()));
    }
    BoardInference.observeLead(view, view.trick(), view.trickNumber(), hints);
    BoardInference.observeConnectedSupport(
        view, view.trick(), view.trickNumber(), hints, earlierSignals);
    holdingHints = List.copyOf(hints);
    consumption = observeConsumption(view);
    Map<Seat, EnumSet<SupportEvidence>> observed = new HashMap<>();
    var attacks = OppositionSignals.openingAttackers(view);
    var declarer = view.context().declarer();
    var mighty = Rules.mighty(view.contract().trump());
    Set<Card> spent = new HashSet<>();
    for (var trick : view.context().history()) {
      var lead = trick.cards().get(0).action().card();
      if (trick.leader().equals(declarer)
          && lead instanceof StandardCard card
          && !card.equals(mighty)
          && !trick.winner().equals(declarer)
          && (card.points() == 0 || !publicTop(card, view, spent))) {
        add(observed, trick.winner(), SupportEvidence.ANSWERED_REQUEST);
      }
      observeLead(view, trick.cards(), trick.number(), spent, observed);
      trick.cards().forEach(play -> spent.add(play.action().card()));
    }
    observeLead(view, view.trick(), view.trickNumber(), spent, observed);
    Map<Seat, Set<SupportEvidence>> copy = new HashMap<>();
    observed.forEach((seat, evidence) -> copy.put(seat, Set.copyOf(evidence)));
    support = Map.copyOf(copy);
    Set<Seat> candidates = new HashSet<>();
    if (!(view.context().friendStatus() instanceof NoFriend)) {
      var best = SupportPattern.NONE;
      for (var entry : observed.entrySet()) {
        // 일반 지정 문양이 없는 자리는 지원처럼 보이는 행동을 해도 프렌드가 될 수 없다.
        if (view.friendSelection() instanceof CardFriend friend
            && friend.card() instanceof StandardCard named && !named.equals(mighty)
            && knowledge.isVoid(entry.getKey(), named.suit())) continue;
        var pattern = SupportPattern.from(entry.getValue(), attacks.contains(entry.getKey()));
        if (pattern.compareTo(best) > 0) {
          candidates.clear();
          best = pattern;
        }
        if (pattern == best && pattern != SupportPattern.NONE) {
          candidates.add(entry.getKey());
        }
      }
    }
    likelyFriends = Set.copyOf(candidates);
    var knownFriend = publicFriend(view);
    List<JokerOpportunity> opportunities = new ArrayList<>();
    Set<Card> earlier = new HashSet<>();
    for (var trick : view.context().history()) {
      observeJokerOpportunities(view, trick.cards(), trick.number(), earlier, opportunities);
      trick.cards().forEach(p -> earlier.add(p.action().card()));
    }
    observeJokerOpportunities(view, view.trick(), view.trickNumber(), earlier, opportunities);
    jokerOpportunities = List.copyOf(opportunities);
    jokerProtections = observeJokerProtections(view);
    Map<Seat, Integer> missed = new HashMap<>();
    opportunities.forEach(o -> missed.merge(o.actor(), 1, Integer::sum));
    missedJokerCaptures = Map.copyOf(missed);
    Map<MissedHonor, Integer> honors = new HashMap<>();
    for (var trick : view.context().history()) {
      var plays = trick.cards();
      if (plays.size() != view.context().playOrder().seats().size()) continue;
      var actor = plays.get(plays.size() - 1);
      var prefix = plays.subList(0, plays.size() - 1);
      var winner =
          Rules.currentWinner(view.contract().trump(), trick.number(), prefix).orElseThrow();
      var conditions =
          Rules.conditionsFor(view.contract().trump(), trick.number(), plays.get(0).action());
      if (prefix.stream().mapToInt(p -> p.action().card().points()).sum() < 2
          || !opposed(view, actor.seat(), winner.seat(), knownFriend, attacks)
          || !(actor.action().card() instanceof StandardCard played)
          || played.suit() != conditions.leadSuit()
          || Rules.strength(played, conditions)
              > Rules.strength(winner.action().card(), conditions)) continue;
      // 마지막 자리에서 점수 구를 잡지 않은 행동만 사용합니다. 보유 불가능이 아닌 약한 반증입니다.
      for (Rank rank : Rank.values()) {
        var candidate = new StandardCard(played.suit(), rank);
        if (!candidate.equals(mighty)
            && candidate.points() > 0
            && Rules.strength(candidate, conditions)
                > Rules.strength(winner.action().card(), conditions)) {
          honors.merge(new MissedHonor(actor.seat(), candidate), 1, Integer::sum);
        }
      }
    }
    missedHonors = Map.copyOf(honors);
    Set<MissedHonor> bypassed = new HashSet<>();
    Set<Card> publicSpent = new HashSet<>();
    boolean bypassedAce = false;
    for (var trick : view.context().history()) {
      bypassedAce |=
          observeBypassedControl(view, trick.cards(), trick.number(), publicSpent, bypassed);
      trick.cards().forEach(play -> publicSpent.add(play.action().card()));
    }
    observeBypassedControl(view, view.trick(), view.trickNumber(), publicSpent, bypassed);
    bypassedOrdinaryControls = Set.copyOf(bypassed);
    trumpAceBypassedAgainstKing = bypassedAce;
    var singleHonors = new HashSet<StandardCard>();
    trumpHonorEvidence = observePassedTrumpHonors(view, knownFriend, singleHonors);
    passedSingleHonors = Set.copyOf(singleHonors);
  }

  private Map<StandardCard, Double> observePassedTrumpHonors(
      View view, Optional<Seat> friend, Set<StandardCard> singleHonors) {
    var trump = view.contract().trump();
    if (trump == Trump.NO_TRUMP) return Map.of();
    boolean teamsKnown = friend.isPresent() || view.context().friendStatus() instanceof NoFriend;
    boolean jokerControlled = view.friendSelection() instanceof CardFriend f && f.card() instanceof Joker;
    if (!teamsKnown && !jokerControlled) return Map.of();
    var declarer = view.context().declarer();
    var mighty = Rules.mighty(trump);
    Set<Card> spentCards = new HashSet<>();
    Map<StandardCard, Double> passed = new HashMap<>();
    for (var trick : view.context().history()) {
      var winner = trick.cards().stream()
          .filter(play -> play.seat().equals(trick.winner())).findFirst().orElseThrow();
      var declarerPlay = trick.cards().stream().filter(play -> play.seat().equals(declarer))
          .findFirst();
      var lead = trick.cards().get(0).action().card();
      if (!trick.winner().equals(declarer) && friend.filter(trick.winner()::equals).isEmpty()
          && lead instanceof StandardCard opening && trump.matches(opening.suit())
          && !lead.equals(mighty)
          && winner.action().card() instanceof StandardCard won && trump.matches(won.suit())
          && !won.equals(mighty)
          && declarerPlay.isPresent()
          && declarerPlay.get().action().card() instanceof StandardCard yielded
          && yielded.points() == 0 && yielded.suit() == won.suit()
          && (trick.leader().equals(declarer) || trick.cards().indexOf(declarerPlay.get())
              > trick.cards().indexOf(winner))) {
        var higher = Arrays.stream(Rank.values())
            .filter(rank -> rank.value() > won.rank().value())
            .map(rank -> new StandardCard(won.suit(), rank))
            .filter(card -> !card.equals(mighty) && !spentCards.contains(card)).toList();
        boolean led = trick.leader().equals(declarer);
        // 낮게 선출한 주공의 미출 탑만 평가한다. 여러 상위를 승자에게 몰지 않는다.
        // 후출 및 동료 점수 지원 신호에는 승리 카드 바로 위 한 장만 사용한다.
        if (!higher.isEmpty() && (led || teamsKnown && higher.size() == 1)) {
          var top = higher.stream().max(Comparator.comparingInt(c -> c.rank().value())).orElseThrow();
          double strength = !led || jokerControlled ? 1.0 : priorJokerSupport(view, trick.number());
          if (strength > 0) passed.merge(top, strength, Math::max);
          if (teamsKnown && higher.size() == 1 && strength == 1.0) singleHonors.add(top);
        }
      }
      // 선출 당시의 정보만 사용한다. 나중에 나온 조커는 앞선 낮은 선출을 반증하지 않는다.
      jokerControlled |= trick.leader().equals(declarer) && lead.equals(Rules.gun(trump))
          || trick.cards().stream().anyMatch(p -> p.action().card() instanceof Joker);
      trick.cards().forEach(play -> spentCards.add(play.action().card()));
    }
    return Map.copyOf(passed);
  }

  // 조커를 쓸 기회를 넘긴 공개 행동으로 주공 쪽에 기운 정도만 사용한다.
  // 마이티 소지는 기루에 사용할 수 있다는 보장이 없으므로 여기에 포함하지 않는다.
  private double priorJokerSupport(View view, TrickNumber before) {
    double total = 0, own = 0;
    for (var seat : view.context().playOrder().seats()) {
      double weight = jokerAbsenceWeight(seat, before.value());
      total += weight;
      if (seat.equals(view.context().declarer())) own = weight;
    }
    double neutral = 1.0 / view.context().playOrder().seats().size();
    return Math.max(0, (own / total - neutral) / (1 - neutral));
  }

  private static boolean observeBypassedControl(
      View view,
      List<PublicPlay> plays,
      TrickNumber number,
      Set<Card> previous,
      Set<MissedHonor> result) {
    if (plays.isEmpty() || number.isFirst() || number.value() >= 9) return false;
    var conditions = Rules.conditionsFor(view.contract().trump(), number, plays.get(0).action());
    if (conditions.jokerCalled()) {
      return false;
    }
    Set<Card> spent = new HashSet<>(previous);
    var mighty = Rules.mighty(view.contract().trump());
    for (int i = 0; i < plays.size(); i++) {
      var play = plays.get(i);
      if (i > 0
          && play.seat().equals(view.context().declarer())
          && play.action().card() instanceof Joker) {
        StandardCard top =
            Arrays.stream(Rank.values())
                .map(rank -> new StandardCard(conditions.leadSuit(), rank))
                .filter(card -> !card.equals(mighty) && !spent.contains(card))
                .max(Comparator.comparingInt(card -> card.rank().value()))
                .orElse(null);
        var winner =
            Rules.currentWinner(view.contract().trump(), number, plays.subList(0, i)).orElseThrow();
        var second =
            Arrays.stream(Rank.values())
                .map(rank -> new StandardCard(conditions.leadSuit(), rank))
                .filter(
                    card ->
                        !card.equals(mighty)
                            && (!spent.contains(card) || card.equals(winner.action().card()))
                            && !card.equals(top))
                .max(Comparator.comparingInt(card -> card.rank().value()));
        boolean adjacentControl =
            second.filter(card -> card.equals(winner.action().card())).isPresent();
        boolean aceAgainstKing =
            top != null
                && top.rank() == Rank.ACE
                && winner.action().card() instanceof StandardCard king
                && king.suit() == top.suit()
                && king.rank() == Rank.KING;
        if (top != null
            && (spent.contains(mighty) || adjacentControl
                || view.contract().trump().matches(conditions.leadSuit())
                    && view.friendSelection() instanceof CardFriend f
                    && f.card().equals(mighty))
            && winner.action().card() instanceof StandardCard leading
            && leading.suit() == conditions.leadSuit()
            && Rules.strength(top, conditions)
                > Rules.strength(winner.action().card(), conditions)) {
          result.add(new MissedHonor(play.seat(), top));
          // 기존 기루 A 지원 소비자는 기루에서 나온 근거만 읽습니다. 일반 문양 근거는 위 집합으로 공유합니다.
          return view.contract().trump().matches(conditions.leadSuit()) && aceAgainstKing;
        }
      }
      spent.add(play.action().card());
    }
    return false;
  }

  /** 합법적으로 문양을 따른 고가 카드 소비. 무문양 확정이나 실제 보유 확률이 아닙니다. */
  public record ConsumptionEvidence(StandardCard spent, TrickNumber trick, Card unbeatableWinner) {}

  public Optional<ConsumptionEvidence> expensiveFollow(Seat seat, Suit suit) {
    return Optional.ofNullable(consumption.getOrDefault(seat, Map.of()).get(suit));
  }

  private static Map<Seat, Map<Suit, ConsumptionEvidence>> observeConsumption(View view) {
    Map<Seat, Map<Suit, ConsumptionEvidence>> result = new HashMap<>();
    Set<Card> spent = new HashSet<>();
    List<List<PublicPlay>> tricks = new ArrayList<>();
    view.context().history().forEach(t -> tricks.add(t.cards()));
    tricks.add(view.trick());
    var mighty = Rules.mighty(view.contract().trump());
    var friend = publicFriend(view);
    for (int t = 0; t < tricks.size(); t++) {
      var plays = tricks.get(t);
      var number = new TrickNumber(t + 1);
      if (plays.isEmpty()) continue;
      var conditions = Rules.conditionsFor(view.contract().trump(), number, plays.get(0).action());
      for (int i = 0; i < plays.size(); i++) {
        var play = plays.get(i);
        if (i > 0
            && play.action().card() instanceof StandardCard card
            && !card.equals(mighty)
            && card.suit() == conditions.leadSuit()) {
          var evidence = result.computeIfAbsent(play.seat(), ignored -> new EnumMap<>(Suit.class));
          // 더 싼 숫자를 실제로 보이면 이전 '점카만 남음' 추정은 취소합니다.
          if (card.points() == 0) evidence.remove(card.suit());
          var winner =
              Rules.currentWinner(view.contract().trump(), number, plays.subList(0, i))
                  .orElseThrow();
          boolean settled =
              winner.action().card().equals(mighty)
                  || winner.action().card() instanceof Joker
                      && spent.contains(mighty)
                      && number.value() > 1
                      && number.value() < 10;
          boolean intentionalSupport =
              friend.isPresent() && samePublicTeam(view, friend.get(), play.seat(), winner.seat())
                  || view.context().friendStatus() instanceof NoFriend
                      && !play.seat().equals(view.context().declarer())
                      && !winner.seat().equals(view.context().declarer());
          settled |= i == plays.size() - 1 && plays.size() == 5;
          if ((card.points() > 0 || publicTop(card, view, spent))
              && settled
              && !intentionalSupport
              && Rules.strength(card, conditions)
                  < Rules.strength(winner.action().card(), conditions)) {
            evidence.put(
                card.suit(), new ConsumptionEvidence(card, number, winner.action().card()));
          }
        }
        spent.add(play.action().card());
      }
    }
    Map<Seat, Map<Suit, ConsumptionEvidence>> copy = new HashMap<>();
    result.forEach((seat, evidence) -> copy.put(seat, Map.copyOf(evidence)));
    return Map.copyOf(copy);
  }

  private static boolean samePublicTeam(View view, Seat friend, Seat first, Seat second) {
    boolean a = first.equals(view.context().declarer()) || first.equals(friend);
    boolean b = second.equals(view.context().declarer()) || second.equals(friend);
    return a == b;
  }

  public int missedCaptures(Seat seat, StandardCard card) {
    return missedHonors.getOrDefault(new MissedHonor(seat, card), 0);
  }

  public Set<Seat> likelyFriends() {
    return likelyFriends;
  }

  /** 행동의 설계 의도를 읽는 증거이며, 카드 보유를 확정하거나 합법 수를 제한하지 않습니다. */
  public List<HoldingHint> holdingHints() {
    return holdingHints;
  }

  public Map<Seat, Set<SupportEvidence>> supportEvidence() {
    return support;
  }

  public Map<Seat, Integer> missedJokerCaptures() {
    return missedJokerCaptures;
  }

  private static Optional<Seat> publicFriend(View view) {
    if (view.context().friendStatus() instanceof RevealedFriend friend) {
      return Optional.of(friend.seat());
    }
    if (view.friendSelection() instanceof CardFriend friend) {
      return java.util.stream.Stream.concat(
              view.context().history().stream().flatMap(t -> t.cards().stream()),
              view.trick().stream())
          .filter(
              p ->
                  !p.seat().equals(view.context().declarer())
                      && p.action().card().equals(friend.card()))
          .map(PublicPlay::seat)
          .findFirst();
    }
    return Optional.empty();
  }

  /** 공개 기회에 대한 반증 강도입니다. 확률이나 보유 불가능 판정이 아닙니다. */
  public record JokerOpportunity(
      Seat actor,
      TrickNumber trick,
      int availablePoints,
      boolean mightyRiskBehind,
      boolean preservationReason,
      double absenceStrength) {}

  public List<JokerOpportunity> jokerOpportunities() {
    return jokerOpportunities;
  }

  /** 같은 구·비슷한 반복 기회를 독립 사건처럼 곱하지 않고 가장 강한 공개 반증을 사용합니다. */
  public double jokerAbsenceStrength(Seat seat) {
    return jokerAbsenceStrength(seat, Integer.MAX_VALUE);
  }

  double jokerAbsenceWeight(Seat seat, int before) {
    return Math.pow(0.25, Math.min(3.0, jokerAbsenceStrength(seat, before)));
  }

  private double jokerAbsenceStrength(Seat seat, int before) {
    return jokerOpportunities.stream()
        .filter(o -> o.trick().value() < before && o.actor().equals(seat))
        .mapToDouble(JokerOpportunity::absenceStrength)
        .max()
        .orElse(0);
  }

  private void observeJokerOpportunities(
      View view,
      List<PublicPlay> plays,
      TrickNumber number,
      Set<Card> earlier,
      List<JokerOpportunity> result) {
    if (plays.isEmpty() || number.value() == 1 || number.value() == 10) return;
    var conditions = Rules.conditionsFor(view.contract().trump(), number, plays.get(0).action());
    Set<Card> spent = new HashSet<>(earlier);
    for (int i = 0; i < plays.size(); i++) {
      var play = plays.get(i);
      var prefix = plays.subList(0, i);
      var winner = Rules.currentWinner(view.contract().trump(), number, prefix);
      if (winner.isPresent()
          && !(play.action().card() instanceof Joker)
          && Rules.strength(Joker.INSTANCE, conditions)
              > Rules.strength(winner.get().action().card(), conditions)
          && Rules.strength(play.action().card(), conditions)
              <= Rules.strength(winner.get().action().card(), conditions)
          && opposedAt(view, play.seat(), winner.get().seat(), friendAt(view, number, prefix))) {
        var hypothetical =
            new mighty.game.rule.LegalActionContext(
                List.of(Joker.INSTANCE, play.action().card()),
                view.contract().trump(),
                number,
                prefix);
        boolean legal =
            mighty.game.rule.LegalActions.legalActions(hypothetical).stream()
                .anyMatch(a -> a.card() instanceof Joker);
        int points = prefix.stream().mapToInt(p -> p.action().card().points()).sum();
        boolean behind =
            !view.context().playOrder().nextAfter(play.seat()).equals(plays.get(0).seat());
        boolean mightyRisk = !spent.contains(Rules.mighty(view.contract().trump())) && behind;
        boolean reserve =
            hintsAt(view, number, prefix).stream()
                .anyMatch(
                    h ->
                        h.seat().equals(play.seat())
                            && h.card() instanceof StandardCard c
                            && view.contract().trump().matches(c.suit())
                            && c.points() > 0
                            && !spent.contains(c));
        if (legal && points > 0) {
          double strength =
              Math.max(0, points + play.action().card().points() - 1.0)
                  * (mightyRisk ? 0.2 : 1.0)
                  * (reserve ? 0.5 : 1.0)
                  * (friendAt(view, number, prefix).isEmpty()
                          && !(view.context().friendStatus() instanceof NoFriend)
                      ? 0.5
                      : 1.0);
          if (strength > 0)
            result.add(
                new JokerOpportunity(play.seat(), number, points, mightyRisk, reserve, strength));
        }
      }
      spent.add(play.action().card());
    }
  }

  public enum ProtectionInterpretation {
    POINT_CONTROL,
    LENGTH_GUARD
  }

  public record JokerProtectionEvidence(
      Seat actor, TrickNumber trick, Suit suit, Set<ProtectionInterpretation> interpretations) {
    public JokerProtectionEvidence {
      interpretations = Set.copyOf(interpretations);
    }
  }

  public List<JokerProtectionEvidence> jokerProtections() {
    return jokerProtections;
  }

  public boolean pointOnlyJokerProtection(Seat seat, Suit suit) {
    return jokerProtections.stream()
        .anyMatch(
            e ->
                e.actor().equals(seat)
                    && e.suit() == suit
                    && e.interpretations().equals(Set.of(ProtectionInterpretation.POINT_CONTROL)));
  }

  private static Optional<Seat> friendAt(View view, TrickNumber number, List<PublicPlay> prefix) {
    if (view.friendSelection() instanceof CardFriend called) {
      return java.util.stream.Stream.concat(
              view.context().history().stream()
                  .filter(t -> t.number().value() < number.value())
                  .flatMap(t -> t.cards().stream()),
              prefix.stream())
          .filter(p -> p.action().card().equals(called.card()))
          .map(PublicPlay::seat)
          .findFirst();
    }
    if (view.friendSelection() == SpecialFriend.FIRST_TRICK
        && number.value() > 1
        && !view.context().history().isEmpty()) {
      var seat = view.context().history().get(0).winner();
      if (!seat.equals(view.context().declarer())) return Optional.of(seat);
    }
    return Optional.empty();
  }

  private static boolean opposedAt(View view, Seat actor, Seat winner, Optional<Seat> friend) {
    if (view.context().friendStatus() instanceof NoFriend)
      return actor.equals(view.context().declarer()) != winner.equals(view.context().declarer());
    if (friend.isPresent()) return !samePublicTeam(view, friend.get(), actor, winner);
    return actor.equals(view.context().declarer()) != winner.equals(view.context().declarer());
  }

  private static List<HoldingHint> hintsAt(View view, TrickNumber number, List<PublicPlay> prefix) {
    List<HoldingHint> hints = new ArrayList<>();
    view.context().history().stream()
        .filter(t -> t.number().value() < number.value())
        .forEach(t -> BoardInference.observeLead(view, t.cards(), t.number(), hints));
    BoardInference.observeLead(view, prefix, number, hints);
    return hints;
  }

  /** 행동자의 패나 선택 이유 대신 공개된 조커·선두·강제 콜 여부만 읽습니다. */
  private static List<JokerProtectionEvidence> observeJokerProtections(View view) {
    List<JokerProtectionEvidence> result = new ArrayList<>();
    List<List<PublicPlay>> tricks = new ArrayList<>();
    view.context().history().forEach(t -> tricks.add(t.cards()));
    tricks.add(view.trick());
    for (int t = 0; t < tricks.size(); t++) {
      var plays = tricks.get(t);
      var number = new TrickNumber(t + 1);
      if (plays.isEmpty() || number.isFirst() || number.isLast()) continue;
      var conditions = Rules.conditionsFor(view.contract().trump(), number, plays.get(0).action());
      if (conditions.jokerCalled()) continue;
      for (int i = 1; i < plays.size(); i++) {
        var actor = plays.get(i);
        if (actor.action().card() instanceof StandardCard ordinary
            && ordinary.suit() == conditions.leadSuit()
            && ordinary.points() == 0)
          result.removeIf(e -> e.actor().equals(actor.seat()) && e.suit() == ordinary.suit());
        if (!(actor.action().card() instanceof Joker)) continue;
        var prefix = plays.subList(0, i);
        var winner = Rules.currentWinner(view.contract().trump(), number, prefix).orElseThrow();
        boolean mighty = winner.action().card().equals(Rules.mighty(view.contract().trump()));
        var friend = friendAt(view, number, prefix);
        boolean allied =
            friend.isPresent() && samePublicTeam(view, friend.get(), actor.seat(), winner.seat());
        if (!mighty && !allied) continue;
        var meanings = EnumSet.of(ProtectionInterpretation.POINT_CONTROL);
        if (view.contract().trump().matches(conditions.leadSuit()))
          meanings.add(ProtectionInterpretation.LENGTH_GUARD);
        result.add(
            new JokerProtectionEvidence(actor.seat(), number, conditions.leadSuit(), meanings));
      }
    }
    return List.copyOf(result);
  }

  private boolean opposed(
      View view, Seat actor, Seat winner, Optional<Seat> knownFriend, Set<Seat> attackers) {
    var declarer = view.context().declarer();
    if (view.context().friendStatus() instanceof NoFriend) {
      return actor.equals(declarer) != winner.equals(declarer);
    }
    if (knownFriend.isPresent() || likelyFriends.size() == 1) {
      var friend = knownFriend.orElseGet(() -> likelyFriends.iterator().next());
      return (actor.equals(declarer) || actor.equals(friend))
          != (winner.equals(declarer) || winner.equals(friend));
    }
    return actor.equals(declarer) && !likelyFriends.contains(winner)
        || winner.equals(declarer) && attackers.contains(actor);
  }

  private static void observeLead(
      View view,
      List<PublicPlay> plays,
      TrickNumber number,
      Set<Card> spent,
      Map<Seat, EnumSet<SupportEvidence>> observed) {
    if (plays.isEmpty()) {
      return;
    }
    var lead = plays.get(0);
    if (lead.seat().equals(view.context().declarer())) {
      return;
    }
    if (number.value() <= 3
        && view.contract()
            .trump()
            .matches(
                Rules.conditionsFor(view.contract().trump(), number, lead.action()).leadSuit())) {
      add(observed, lead.seat(), SupportEvidence.RETURNED_TRUMP);
    }
    if (lead.action().card() instanceof StandardCard card
        && observed
            .getOrDefault(lead.seat(), EnumSet.noneOf(SupportEvidence.class))
            .contains(SupportEvidence.ANSWERED_REQUEST)
        && !card.equals(Rules.mighty(view.contract().trump()))
        && publicTop(card, view, spent)) {
      add(observed, lead.seat(), SupportEvidence.CONTINUED_WITH_TOP);
    }
  }

  private static boolean publicTop(StandardCard card, View view, Set<Card> spent) {
    return Arrays.stream(Rank.values())
        .filter(rank -> rank.value() > card.rank().value())
        .map(rank -> new StandardCard(card.suit(), rank))
        .allMatch(
            higher ->
                higher.equals(Rules.mighty(view.contract().trump())) || spent.contains(higher));
  }

  private static void add(
      Map<Seat, EnumSet<SupportEvidence>> observed, Seat seat, SupportEvidence evidence) {
    observed.computeIfAbsent(seat, ignored -> EnumSet.noneOf(SupportEvidence.class)).add(evidence);
  }
}
