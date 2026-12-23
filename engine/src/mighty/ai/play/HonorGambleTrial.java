package mighty.ai.play;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.round.RoundSettlement;
import mighty.game.round.RoundState;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;

final class HonorGambleTrial {

  private static final int SCREEN_DEALS = 24;
  private static final int CONFIRMATION_DEALS = 400;
  private static final int SPREAD_DEALS = 32;
  private static final int RUFF_DEALS = 32;
  private static final int OPPOSITION_JOKER_DEALS = 8;

  private record Deal(Map<Seat, List<Card>> hands, List<Card> buried) {}

  private record Outcome(boolean success, int settlement, int oppositionPoints) {}

  static final class Results {
    int samples;
    int usualWins;
    int gambleWins;
    int gain;
    double squaredGain;

    void add(boolean usualSuccess, boolean gambleSuccess, int difference) {
      samples++;
      usualWins += usualSuccess ? 1 : 0;
      gambleWins += gambleSuccess ? 1 : 0;
      gain += difference;
      squaredGain += (double) difference * difference;
    }

    boolean confirms() {
      if (samples != CONFIRMATION_DEALS || gambleWins <= usualWins) {
        return false;
      }
      // 같은 배분에서 얻은 정산점 차이의 단측 95% 근사 하한이 양수일 때만 확정 수를 포기합니다.
      double variance = Math.max(0, (squaredGain - (double) gain * gain / samples) / (samples - 1));
      return gain > 1.645 * Math.sqrt(variance * samples);
    }
  }

  private HonorGambleTrial() {}

  private static final int RECOVERY_DEALS = 16;

  /** 부기루를 잡는 데 쓸 조커가 기루 승격에도 필요한 경우만 비교한다. */
  static Optional<PlayDecision> declarerRecovery(
      View view, PlayFacts facts, List<Action> legal, RulePlayPolicy policy) {
    var trump = view.contract().trump();
    if (trump == mighty.model.Trump.NO_TRUMP || trump.matches(facts.conditions().leadSuit())
        || facts.allyWinning() || view.trickNumber().isFirst() || view.hand().size() < 3
        || facts.conditions().jokerCalled()) return Optional.empty();
    var joker = legal.stream().filter(a -> a.card() == Joker.INSTANCE)
        .filter(facts.winningActions()::contains).findFirst();
    if (joker.isEmpty()) return Optional.empty();
    var own = facts.cards().trumps().own();
    if (own.isEmpty()) return Optional.empty();
    int high = own.stream().mapToInt(c -> c.rank().value()).max().orElseThrow();
    if (facts.cards().trumps().outside().stream().noneMatch(c -> c.rank().value() > high))
      return Optional.empty();
    var ordinary = PlaySupport.ordinary(legal, view);
    var wins = ordinary.stream().filter(facts.winningActions()::contains).toList();
    // 일반 카드로 선을 찾을 수 있으면 기존 일반 승구·간 선택에 맡긴다.
    if (!wins.isEmpty()) return Optional.empty();
    var alternatives = new ArrayList<Action>();
    ordinary.stream().filter(a -> !trump.matches(((StandardCard) a.card()).suit()))
        .min(java.util.Comparator.comparingInt((Action a) -> a.card().points())
            .thenComparingInt(a -> ((StandardCard) a.card()).rank().value())
            .thenComparing(a -> a.card().toCode())).ifPresent(alternatives::add);
    legal.stream().filter(a -> a.card().equals(Rules.mighty(trump)))
        .filter(facts.winningActions()::contains).findFirst().ifPresent(alternatives::add);
    if (alternatives.isEmpty()) return Optional.empty();
    alternatives.add(joker.get());
    var past = new ArrayList<>(facts.cards().publicHistory().completedPlays());
    past.addAll(view.trick());
    var pool = new ArrayList<>(facts.cards().outsideCards());
    if (!(view.privateInfo() instanceof DeclarerInfo info)
        || pool.size() + past.size() + view.hand().size() + info.discardedCards().size() != 53)
      return Optional.empty();
    var random = new Random(view.hand().stream().map(Card::toCode).sorted().toList().hashCode());
    int[] totals = new int[alternatives.size()];
    int[] successes = new int[alternatives.size()];
    int largestJokerGain = 0;
    int samples = 0;
    for (int attempt = 0; samples < RECOVERY_DEALS && attempt < RECOVERY_DEALS * 8; attempt++) {
      var deal = draw(view, pool, past, random);
      var start = position(view, deal, past);
      if (start.isEmpty()) continue;
      try (var scope = mighty.game.round.ChipEvaluation.withDraw(deal.hands(), deal.buried())) {
        int ordinaryResult = 0;
        for (int i = 0; i < alternatives.size(); i++) {
          var round = i == 0 ? start.get() : position(view, deal, past).orElseThrow();
          var outcome = finish(round, view, alternatives.get(i), policy::usualDecision, true);
          totals[i] += outcome.settlement();
          if (i == 0) ordinaryResult = outcome.settlement();
          if (alternatives.get(i).card() == Joker.INSTANCE)
            largestJokerGain = Math.max(largestJokerGain, outcome.settlement() - ordinaryResult);
          if (outcome.success()) successes[i]++;
        }
      }
      samples++;
    }
    if (samples < RECOVERY_DEALS) return Optional.empty();
    int best = 0;
    for (int i = 1; i < totals.length; i++)
      if (totals[i] > totals[best] || totals[i] == totals[best] && successes[i] > successes[best]) best = i;
    // 성공 수가 같고 가장 유리한 한 배분을 빼면 조커 우위가 사라질 때만 기루용으로 남긴다.
    boolean reserve = alternatives.size() == 2 && best == 1
        && alternatives.get(0).card() instanceof StandardCard ordinaryCard
        && !ordinaryCard.equals(Rules.mighty(trump))
        && successes[0] == successes[1] && totals[1] - totals[0] <= largestJokerGain;
    if (reserve) best = 0;
    var reason = new StringBuilder("기루 승격과 현재 회수 비교 ").append(samples).append("배분");
    for (int i = 0; i < totals.length; i++)
      reason.append(" / ").append(alternatives.get(i).card().toCode())
          .append(" 성공 ").append(successes[i]).append("회, 정산 합계 ").append(totals[i]);
    if (reserve) reason.append(" / 한 배분에 의존하는 정산 우위로 조커 보존");
    return Optional.of(new PlayDecision(alternatives.get(best), reason.toString(), true));
  }

  static PlayDecision compareOppositionJoker(View view, PlayFacts facts, List<Action> legal,
      PlayDecision selected, RulePlayPolicy policy) {
    var lastCapture = mighty.ai.play.opposition.OppositionStrategy.lastJokerCapture(view, facts, legal);
    if (lastCapture.isPresent()) {
      return lastCapture.get().action().equals(selected.action()) ? selected : lastCapture.get();
    }
    if (facts.allyWinning() || view.trickNumber().isFirst() || view.trickNumber().isLast()
        || view.contract().trump() == mighty.model.Trump.NO_TRUMP) return selected;
    var joker = facts.winningActions().stream().filter(legal::contains)
        .filter(action -> action.card() instanceof mighty.model.Joker).findFirst();
    if (joker.isEmpty()) return selected;
    var leader = view.trick().get(0).seat();
    boolean friendDrawsTrump = facts.teams().friendSeat().filter(leader::equals).isPresent()
        && view.contract().trump().matches(facts.conditions().leadSuit())
        && !facts.cards().trumps().own().isEmpty();
    int captured = view.context().history().stream()
        .filter(trick -> facts.board().knownAlly(view, trick.winner())).mapToInt(trick -> trick.points()).sum();
    boolean lastChance = captured < 21 - view.contract().points()
        && (facts.board().opponentsControlRemainder(view, joker.get())
            || facts.cards().trumps().likelyLastSide(view.context().declarer(), facts));
    if (!friendDrawsTrump && !lastChance) return selected;
    var ordinary = PlaySupport.ordinary(legal, view);
    if (ordinary.isEmpty()) return selected;
    Action alternative = selected.action().equals(joker.get())
        ? ordinary.stream().max(java.util.Comparator
            .comparingInt((Action action) -> facts.board().planAfter(view, action).floor())
            .thenComparing(action -> facts.resources().preservationCost(action.card()),
                java.util.Comparator.reverseOrder()))
            .orElseThrow()
        : joker.get();
    var past = new ArrayList<PublicPlay>(facts.cards().publicHistory().completedPlays());
    past.addAll(view.trick());
    // 실제 진행과 같은 장수에서만 공개 이력으로 원배분을 복원합니다.
    if (view.hand().size() + past.stream().filter(p -> p.seat().equals(view.self())).count() != 10
        || facts.cards().outsideCards().size() + past.size() + view.hand().size() != 53) {
      return selected;
    }
    long started = System.nanoTime();
    var comparison = runOppositionJoker(view, facts, past, selected.action(), alternative, policy);
    var results = comparison.results;
    String evidence = String.format(
        "같은 배분 %d개에서 야당 공약 저지 %d→%d회, 야당 득점 합계 차이 %+d, 정산 합계 차이 %+d. "
            + "최대 이득 한 쌍 제외 시 정산 차이 %+d. 일반 수→조커 사용 순으로 %s → %s.",
        results.samples, results.usualWins, results.gambleWins, comparison.points, results.gain,
        results.gain - comparison.bestGain, comparison.hold, comparison.spend);
    TurnTrace.compared(view, "야당 조커 공통 배분 결과", selected.action(), alternative,
        evidence + String.format(java.util.Locale.ROOT, " 비교 %.2f ms.", (System.nanoTime() - started) / 1_000_000.0));
    if (!comparison.justifiesChange(alternative.card() instanceof Joker)) {
      return selected;
    }
    return new PlayDecision(alternative, evidence);
  }

  // 같은 배분의 최대 이득 한 건을 빼면 사라지는 우위로 기본 전술을 바꾸지 않는다.
  static boolean survivesBestPair(int total, int bestPair) {
    return total > 0 && total > bestPair;
  }

  static final class OppositionComparison {
    final Results results = new Results();
    final CaptureValue hold = new CaptureValue();
    final CaptureValue spend = new CaptureValue();
    int points, bestPoints, bestGain;

    void add(boolean usualWon, boolean alternativeWon, int pointDelta, int gain) {
      results.add(usualWon, alternativeWon, gain);
      points += pointDelta;
      bestPoints = Math.max(bestPoints, pointDelta);
      bestGain = Math.max(bestGain, gain);
    }

    boolean justifiesChange(boolean toJoker) {
      if (results.samples != OPPOSITION_JOKER_DEALS) return false;
      int wins = results.gambleWins - results.usualWins;
      if (wins != 0) return survivesBestPair(wins, 1);
      if (points != 0) return survivesBestPair(points, bestPoints);
      // 성패와 총점이 같으면 자원을 바꿔 얻은 승구를 검증한다. 총점에 중복 가산하지 않는다.
      int captureDelta = spend.points() - hold.points();
      return survivesBestPair(results.gain, bestGain)
          && (toJoker ? captureDelta > 0 : captureDelta >= 0);
    }
  }

  static final class CaptureValue {
    int current, laterTrumps, laterJoker, afterMighty;

    void observe(RoundState round, View view) {
      var history = round.history();
      var mighty = Rules.mighty(view.contract().trump());
      boolean spent = view.publicCardHistory().hasBeenPlayed(mighty);
      int start = view.context().history().size();
      for (int i = start; i < history.size(); i++) {
        var trick = history.get(i);
        if (trick.winner().equals(view.self())) {
          var card = trick.cards().stream().filter(p -> p.seat().equals(view.self()))
              .findFirst().orElseThrow().action().card();
          if (i == start) current += trick.points();
          else if (card instanceof Joker) {
            laterJoker += trick.points();
            if (spent) afterMighty += trick.points();
          } else if (card instanceof StandardCard c && view.contract().trump().matches(c.suit())) {
            laterTrumps += trick.points();
          }
        }
        if (!spent) spent = trick.cards().stream().anyMatch(p -> p.action().card().equals(mighty));
      }
    }

    int points() {
      return current + laterTrumps + laterJoker;
    }

    @Override public String toString() {
      return "이번 구 " + current + ", 후속 기루 " + laterTrumps + ", 후속 조커 " + laterJoker
          + "(마이티 소진 뒤 " + afterMighty + ")";
    }
  }

  private static OppositionComparison runOppositionJoker(
      View view, PlayFacts facts, List<PublicPlay> past, Action control, Action gamble,
      RulePlayPolicy policy) {
    var pool = new ArrayList<>(facts.cards().outsideCards());
    var hints = new HashMap<Card, java.util.Set<Seat>>();
    pool.forEach(card -> hints.put(card, facts.locations().possibleHolders(card)));
    var random = new Random(view.hand().stream().map(Card::toCode).sorted().toList().hashCode());
    var comparison = new OppositionComparison();
    var results = comparison.results;
    for (int attempt = 0; results.samples < OPPOSITION_JOKER_DEALS
        && attempt < OPPOSITION_JOKER_DEALS * 8; attempt++) {
      var deal = drawOppositionDeal(view, pool, past, hints, random);
      if (deal.isEmpty()) continue;
      var round = position(view, deal.get(), past);
      if (round.isEmpty()) continue;
      try (var draw = mighty.game.round.ChipEvaluation.withDraw(deal.get().hands(), deal.get().buried())) {
        var first = finish(round.get(), view, control, policy::usualDecision);
        var other = position(view, deal.get(), past).orElseThrow();
        var second = finish(other, view, gamble, policy::usualDecision);
        comparison.add(first.success(), second.success(),
            second.oppositionPoints() - first.oppositionPoints(), second.settlement() - first.settlement());
        boolean toJoker = gamble.card() instanceof Joker;
        comparison.hold.observe(toJoker ? round.get() : other, view);
        comparison.spend.observe(toJoker ? other : round.get(), view);
      }
    }
    return comparison;
  }

  private static Optional<Deal> drawOppositionDeal(View view, List<Card> pool, List<PublicPlay> past,
      Map<Card, java.util.Set<Seat>> holders, Random random) {
    Map<Seat, List<Card>> hands = new java.util.LinkedHashMap<>();
    for (var seat : view.context().playOrder().seats()) {
      var hand = new ArrayList<Card>();
      past.stream().filter(play -> play.seat().equals(seat))
          .forEach(play -> hand.add(play.action().card()));
      if (seat.equals(view.self())) hand.addAll(view.hand());
      hands.put(seat, hand);
    }
    Collections.shuffle(pool, random);
    pool.sort(java.util.Comparator.comparingInt(card -> holders.get(card).size()));
    var buried = new ArrayList<Card>();
    for (var card : pool) {
      var available = new ArrayList<List<Card>>();
      for (var seat : holders.get(card).stream().sorted(java.util.Comparator.comparingInt(Seat::index)).toList()) {
        var hand = hands.get(seat);
        if (hand != null && hand.size() < 10) available.add(hand);
      }
      if (buried.size() < 3 && !(card instanceof mighty.model.Joker)
          && !card.equals(mighty.game.rule.Rules.mighty(view.contract().trump()))
          && !(view.friendSelection() instanceof mighty.game.friend.CardFriend friend && card.equals(friend.card()))) {
        available.add(buried);
      }
      if (available.isEmpty()) return Optional.empty();
      available.get(random.nextInt(available.size())).add(card);
    }
    return Optional.of(new Deal(hands, buried));
  }

  static PlayDecision compareRuffLeads(
      View view,
      PlayFacts facts,
      PlayDecision usual,
      List<Action> sideLeads,
      RulePlayPolicy policy) {
    var friend = ((RevealedFriend) view.context().friendStatus()).seat();
    var past = facts.cards().publicHistory().completedPlays();
    var pool = new ArrayList<>(facts.cards().outsideCards());
    var random = new Random(view.hand().stream().map(Card::toCode).sorted().toList().hashCode());
    var comparisons = sideLeads.stream().map(a -> new RuffComparison()).toList();
    int samples = 0;
    for (int attempt = 0; samples < RUFF_DEALS && attempt < RUFF_DEALS * 24; attempt++) {
      var deal = draw(view, pool, past, random);
      var control = position(view, deal, past);
      if (control.isEmpty()) continue;
      try (var scope = mighty.game.round.ChipEvaluation.withDraw(deal.hands(), deal.buried())) {
        var baseline = control.get();
        var drawn = finish(baseline, view, usual.action(), policy::usualDecision, true);
        samples++;
        for (int i = 0; i < sideLeads.size(); i++) {
          var round = position(view, deal, past).orElseThrow();
          var side = finish(round, view, sideLeads.get(i), policy::usualDecision, true);
          var trick = round.history().get(view.context().history().size());
          boolean ruffed = trick.winner().equals(friend)
              && trick.cards().stream().anyMatch(play -> play.seat().equals(friend)
                  && play.action().card() instanceof StandardCard card
                  && view.contract().trump().matches(card.suit())
                  && !card.equals(mighty.game.rule.Rules.mighty(view.contract().trump())));
          comparisons.get(i).add(drawn.success(), side.success(), ruffed,
              side.settlement() - drawn.settlement());
        }
      }
    }
    if (samples < RUFF_DEALS) return usual;
    int best = -1;
    for (int i = 0; i < comparisons.size(); i++) {
      var candidate = comparisons.get(i);
      if (candidate.preferSide() && (best < 0 || candidate.gain > comparisons.get(best).gain))
        best = i;
    }
    if (best < 0) return usual;
    var choice = comparisons.get(best);
    return new PlayDecision(sideLeads.get(best), String.format(java.util.Locale.ROOT,
        "기루 회수 %d/%d, 부기루 선출 %d/%d 성공. 프렌드 간으로 %d회 구제, 주공 평균 정산 차이 %+.2f.",
        choice.drawWins, samples, choice.sideWins, samples, choice.rescues, (double) choice.gain / samples));
  }

  static final class RuffComparison {
    int drawWins, sideWins, rescues, gain, bestGain;

    void add(boolean drawn, boolean won, boolean ruffed, int delta) {
      if (drawn) drawWins++;
      if (won) sideWins++;
      if (!drawn && won && ruffed) rescues++;
      gain += delta;
      bestGain = Math.max(bestGain, delta);
    }

    boolean preferSide() {
      // 간이 실제로 공약을 살린 근거가 있고, 최대 이득 한 판을 빼도 정산 우위가 남아야 한다.
      return rescues > 0 && sideWins > drawWins && survivesBestPair(gain, bestGain);
    }
  }

  /** Compare two generic main leads only when retaining Joker exposes a public call risk. */
  static PlayDecision compareMainPressure(
      View view, PlayFacts facts, PlayDecision sweep, PlayDecision pressure, RulePlayPolicy policy) {
    if (!(view.privateInfo() instanceof DeclarerInfo)) return sweep;
    final int pairs = 24;
    final int backrunLimit = 30 - view.contract().points();
    long deadline = System.nanoTime() + 1_500_000_000L;
    var past = facts.cards().publicHistory().completedPlays();
    var pool = new ArrayList<>(facts.cards().outsideCards());
    long seed = java.util.Objects.hash(view.hand().stream().map(Card::toCode).sorted().toList(), past);
    var random = new Random(seed);
    var existing = new ArrayList<Integer>(pairs);
    var alternative = new ArrayList<Integer>(pairs);
    int oldBackruns = 0, newBackruns = 0;
    for (int attempt = 0; existing.size() < pairs && attempt < pairs * 16; attempt++) {
      if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
      if (System.nanoTime() - deadline >= 0) break;
      var owners = facts.locations().sampleOpponents(random);
      if (owners.isEmpty()) break;
      var deal = uniformPressureDeal(view, pool, past, owners.orElseThrow());
      var left = position(view, deal, past);
      if (left.isEmpty()) continue;
      try (var chipDraw = mighty.game.round.ChipEvaluation.withDraw(deal.hands(), deal.buried())) {
        var a = finish(left.orElseThrow(), view, sweep.action(), policy::usualDecision, true);
        var b = finish(position(view, deal, past).orElseThrow(),
            view, pressure.action(), policy::usualDecision, true);
        existing.add(a.settlement());
        alternative.add(b.settlement());
        if (a.oppositionPoints() >= backrunLimit) oldBackruns++;
        if (b.oppositionPoints() >= backrunLimit) newBackruns++;
      }
    }
    int complete = existing.size();
    double delta = alternative.stream().mapToInt(Integer::intValue).average().orElse(0)
        - existing.stream().mapToInt(Integer::intValue).average().orElse(0);
    boolean accept = complete == pairs && newBackruns <= oldBackruns
        && mighty.ai.evaluation.PairedSettlementComparison.hasClearGain(existing, alternative);
    String evidence = String.format(java.util.Locale.ROOT,
        "공개 조건 %d/%d쌍, 압박 쪽 칩 차이 %+.2f, 백런 %d→%d: %s.",
        complete, pairs, delta, oldBackruns, newBackruns, accept ? "압박 선택" : "조커 선택 유지");
    TurnTrace.compared(view, "노기루 조커콜 위험이 남은 주력 비교", sweep.action(), pressure.action(), evidence);
    return accept ? new PlayDecision(pressure.action(), evidence, true) : sweep;
  }

  // Draw from the legal public-prefix range without using actual hidden hands.
  // Exact history replay rejects impossible follows before either arm is played.
  private static Deal uniformPressureDeal(View view, List<Card> pool, List<PublicPlay> past,
      Map<Card, Seat> owners) {
    var hands = new HashMap<Seat, List<Card>>();
    for (var seat : view.context().playOrder().seats()) {
      var hand = new ArrayList<Card>();
      for (var play : past) if (play.seat().equals(seat)) hand.add(play.action().card());
      if (seat.equals(view.self())) {
        hand.addAll(view.hand());
      } else {
        for (var card : pool) if (seat.equals(owners.get(card))) hand.add(card);
      }
      hands.put(seat, hand);
    }
    return new Deal(hands, ((DeclarerInfo) view.privateInfo()).discardedCards());
  }

  static PlayDecision compareSpreadLead(
      View view, PlayFacts facts, PlayDecision usual, PlayDecision top, RulePlayPolicy policy) {
    var past = new ArrayList<PublicPlay>();
    view.context().history().forEach(trick -> past.addAll(trick.cards()));
    long seed = view.hand().stream().map(Card::toCode).sorted().toList().hashCode();
    var pool = new ArrayList<>(facts.cards().outsideCards());
    var random = new Random(seed);
    int samples = 0;
    int usualWins = 0;
    int topWins = 0;
    // 같은 배분에서 기존 운영과 탑카 우선 운영을 끝까지 비교합니다.
    for (int attempt = 0; samples < SPREAD_DEALS && attempt < SPREAD_DEALS * 8; attempt++) {
      var deal = draw(view, pool, past, random);
      var control = position(view, deal, past);
      if (control.isEmpty()) {
        continue;
      }
      var alternative = position(view, deal, past).orElseThrow();
      usualWins +=
          finish(control.get(), view, usual.action(), policy::usualDecision).success() ? 1 : 0;
      topWins +=
          finish(alternative, view, top.action(), policy::spreadTopContinuation).success() ? 1 : 0;
      samples++;
    }
    if (samples < SCREEN_DEALS || !survivesBestPair(topWins - usualWins, 1)) {
      return usual;
    }
    return new PlayDecision(
        top.action(),
        String.format(
            "%s 같은 가상 배분 %d개에서 이 운영 %d회, 기존 운영 %d회 공약 성공.",
            top.reason(), samples, topWins, usualWins));
  }

  static PlayDecision compare(
      View view, PlayFacts facts, PlayDecision usual, Action gamble, RulePlayPolicy policy) {
    if (usual.action().equals(gamble)) {
      return usual;
    }
    return evidence(view, facts, usual, gamble, policy, false)
        .map(results -> gambleDecision(gamble, results))
        .orElse(usual);
  }

  static PlayDecision compareOpeningHonors(
      View view, PlayFacts facts, PlayDecision mighty, List<Action> honors, RulePlayPolicy policy) {
    PlayDecision best = mighty;
    double bestGain = 0;
    for (Action honor : honors) {
      var results = evidence(
          view, facts, mighty, honor, policy, HonorGamble.openingAceReturn(view, facts, honor));
      if (results.isPresent()) {
        var qualifying = results.get();
        double gain = (double) qualifying.gain / qualifying.samples;
        if (gain > bestGain) {
          best = gambleDecision(honor, qualifying);
          bestGain = gain;
        }
      }
    }
    return best;
  }

  private static Optional<Results> evidence(
      View view, PlayFacts facts, PlayDecision usual, Action gamble, RulePlayPolicy policy,
      boolean openingAceReturn) {
    var past = new ArrayList<PublicPlay>();
    view.context().history().forEach(t -> past.addAll(t.cards()));
    past.addAll(view.trick());
    long seed = view.hand().stream().map(Card::toCode).sorted().toList().hashCode();
    Results results = run(view, facts, past, usual.action(), gamble, policy, seed, SCREEN_DEALS);
    // 에이스로 먼저 이기는 수는 예비 표본에서 성패가 같아도 정산이 높으면 재검증합니다.
    boolean passesScreen = openingAceReturn
        ? results.samples == SCREEN_DEALS && results.gambleWins >= results.usualWins
            && results.gain > 0
        : HonorGamble.improvesHardContract(
            results.samples, results.usualWins, results.gambleWins, results.gain);
    if (!passesScreen) {
      return Optional.empty();
    }

    // 물기루로 흘릴 때와 달리, 지금 선을 보장하는 조커나 마이티가 있으면 그 수와도 비교합니다.
    var mightyCard = mighty.game.rule.Rules.mighty(view.contract().trump());
    var secureSpecials =
        facts.winningActions().stream()
            .filter(a -> a.card().equals(mightyCard) || a.card() instanceof mighty.model.Joker)
            .filter(a -> facts.isSecured(new PublicPlay(view.self(), a)))
            .toList();
    for (var safe : secureSpecials) {
      results =
          run(view, facts, past, safe, gamble, policy, seed ^ 0xFD27E1B648A9L, CONFIRMATION_DEALS);
      if (!results.confirms()) {
        return Optional.empty();
      }
    }
    return Optional.of(results);
  }

  private static PlayDecision gambleDecision(Action gamble, Results results) {
    String reason =
        String.format(
            "같은 가상 배분 %d개에서 비교 수 성공 %d회, %s 성공 %d회, 평균 정산점 차이 %+.2f점으로 선을 노립니다.",
            results.samples,
            results.usualWins,
            gamble.card().displayName(),
            results.gambleWins,
            (double) results.gain / results.samples);
    return new PlayDecision(gamble, reason);
  }

  private static Results run(
      View view,
      PlayFacts facts,
      List<PublicPlay> past,
      Action control,
      Action gamble,
      RulePlayPolicy policy,
      long seed,
      int target) {
    var pool = new ArrayList<>(facts.cards().outsideCards());
    var random = new Random(seed);
    var results = new Results();
    for (int attempt = 0; results.samples < target && attempt < target * 8; attempt++) {
      Deal deal = draw(view, pool, past, random);
      var round = position(view, deal, past);
      if (round.isEmpty()) {
        continue;
      }
      var first = finish(round.get(), view, control, policy::usualDecision);
      var second =
          finish(position(view, deal, past).orElseThrow(), view, gamble, policy::usualDecision);
      results.add(first.success(), second.success(), second.settlement() - first.settlement());
    }
    return results;
  }

  private static Deal draw(View view, List<Card> pool, List<PublicPlay> past, Random random) {
    // 공개 입찰과 최종 기루에 어울리는 패에 가중치를 주되, 특정 카드 소유자는 확정하지 않습니다.
    Deal selected = null;
    double total = 0;
    for (int i = 0; i < 4; i++) {
      Collections.shuffle(pool, random);
      Map<Seat, List<Card>> hands = new HashMap<>();
      int offset = 0;
      for (var seat : view.context().playOrder().seats()) {
        List<Card> hand = new ArrayList<>();
        past.stream().filter(p -> p.seat().equals(seat)).forEach(p -> hand.add(p.action().card()));
        if (seat.equals(view.self())) {
          hand.addAll(view.hand());
        } else {
          int end = offset + 10 - hand.size();
          hand.addAll(pool.subList(offset, end));
          offset = end;
        }
        hands.put(seat, hand);
      }
      var buried =
          view.privateInfo() instanceof DeclarerInfo info
              ? info.discardedCards()
              : List.copyOf(pool.subList(offset, offset + 3));
      double weight = suitSupport(hands.get(view.context().declarer()), view.contract().trump());
      // 테탑 관측에는 낙찰 후 선언 이력만 담길 수도 있습니다. 같은 노기루 신호는 한 번만 셉니다.
      boolean noTrumpAward =
          view.context().contractHistory().stream()
              .anyMatch(b -> b.points() >= 16 && b.trump() == mighty.model.Trump.NO_TRUMP);
      boolean noTrumpBid =
          view.context().auction().stream()
              .anyMatch(
                  b ->
                      b.seat().equals(view.context().declarer())
                          && b.action() instanceof BidOffer offer
                          && offer.bid().points() >= 16
                          && offer.bid().trump() == mighty.model.Trump.NO_TRUMP);
      if (noTrumpAward && !noTrumpBid && view.contract().trump() != mighty.model.Trump.NO_TRUMP) {
        weight *= suitSupport(hands.get(view.context().declarer()), mighty.model.Trump.NO_TRUMP);
      }
      for (var entry : view.context().auction()) {
        if (entry.action() instanceof BidOffer offer
            && offer.bid().points() >= 16
            && hands.containsKey(entry.seat())) {
          weight *= suitSupport(hands.get(entry.seat()), offer.bid().trump());
        }
      }
      total += weight;
      if (random.nextDouble() * total < weight) {
        selected = new Deal(hands, buried);
      }
    }
    return selected;
  }

  private static double suitSupport(List<Card> hand, mighty.model.Trump trump) {
    // 가상 패의 노기루는 즉시 회수할 일반 탑, 기루는 상위 소진 후 남을 수 있는
    // 장수로 비교한다. 특수카드를 문양마다 중복해서 세지 않는다.
    int winners = 0;
    for (var suit : mighty.model.Suit.values()) {
      if (trump != mighty.model.Trump.NO_TRUMP && !trump.matches(suit)) continue;
      var control = mighty.ai.analysis.HoldingControl.analyze(hand, List.of(), trump, suit);
      winners += trump == mighty.model.Trump.NO_TRUMP ? control.topRun() : control.possibleWinners();
    }
    return Math.max(1, winners);
  }

  private static Optional<RoundState> position(View view, Deal deal, List<PublicPlay> past) {
    var ctx = view.context();
    var round =
        RoundState.start(
            ctx.playOrder(),
            new BiddingResult(ctx.declarer(), view.contract()),
            deal.hands(),
            deal.buried(),
            ctx.auction());
    round.takeKitty(ctx.declarer());
    round.discard(ctx.declarer(), deal.buried());
    round.chooseFriend(ctx.declarer(), view.friendSelection());
    try {
      for (var play : past) {
        round.play(play);
      }
    } catch (IllegalArgumentException incompatibleHistory) {
      // 이미 팔로우하지 못했던 자리 등 공개 행동과 양립하지 않는 배분은 양쪽에서 제외합니다.
      return Optional.empty();
    }
    return round.currentView().role() == view.role() ? Optional.of(round) : Optional.empty();
  }

  private static Outcome finish(
      RoundState round, View view, Action action, Function<View, PlayDecision> policy) {
    return finish(round, view, action, policy, view.role() == mighty.game.Role.OPPOSITION);
  }

  private static Outcome finish(
      RoundState round, View view, Action action, Function<View, PlayDecision> policy,
      boolean useChipLedger) {
    try (var event = new mighty.diagnostics.RoundEvaluation("play")) {
      var result = simulate(round, view, action, policy, useChipLedger);
      event.completed = true;
      return result;
    }
  }

  private static Outcome simulate(
      RoundState round, View view, Action action, Function<View, PlayDecision> policy,
      boolean useChipLedger) {
    round.play(new PublicPlay(view.self(), action));
    while (round.phase() == GamePhase.PLAY) {
      var actor = round.currentView();
      var ctx = actor.context();
      var observed =
          new mighty.game.observation.Context(
              ctx.playOrder(),
              ctx.declarer(),
              ctx.friendStatus(),
              ctx.history(),
              view.context().contractHistory(),
              ctx.auction());
      var turn =
          new View(
              actor.self(),
              actor.privateInfo(),
              actor.role(),
              actor.contract(),
              actor.friendSelection(),
              observed,
              actor.trick());
      round.play(new PublicPlay(actor.self(), policy.apply(turn).action()));
    }
    var result = round.result().orElseThrow();
    return new Outcome(
        view.role() == mighty.game.Role.OPPOSITION ? !result.succeeded() : result.succeeded(),
        useChipLedger
            ? mighty.game.round.ChipEvaluation.score(result, view.friendSelection() == SpecialFriend.NONE, view.self())
            : RoundSettlement.nominal(result, view.friendSelection() == SpecialFriend.NONE).get(view.self()),
        result.oppositionPoints());
  }
}
