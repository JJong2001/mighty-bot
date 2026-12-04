package mighty.ai.evaluation;
import mighty.game.round.ChipEvaluation;

import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import mighty.ai.preparation.*;
import mighty.application.round.RoundPreparation;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.model.*;

/** 준비를 확정한 후보의 대국 평가를 공유합니다. 배분 순서·표본 수·정산 기준을 보존합니다. */
public final class PreparedRoundEvaluator {

  private static final int KNOWN_KITTY_SAMPLES = 32;
  private static final int CONFIRM_KNOWN_KITTY_SAMPLES = 128;
  private static final Map<PreparedEvaluationKey, List<Outcome>> PREPARED_CACHE =
      new ConcurrentHashMap<>();
  private static final List<Seat> SEATS =
      IntStream.range(0, GameMode.PLAYING_PLAYER_COUNT).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER =
      PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), new HashSet<>(SEATS));
  private static final Seat DECLARER = SEATS.get(0);
  private static final RoundService ROUND_SERVICE = RoundService.strategic();
  private static final RoundPreparation ROUND_PREPARATION =
      new RoundPreparation(new PreparationPlanner(), new RuleFriendPolicy());

  public record Score(double mean, int wins) {}

  public record Outcome(int settlement, boolean succeeded) {}

  public record ResolvedPreparation(
      List<Bid> beforeDiscard, List<Card> discarded, List<Bid> afterDiscard, FriendSelection friend) {}

  private record PreparedEvaluationKey(
      Bid current,
      List<Card> kept,
      Bid selected,
      FriendSelection friend,
      Set<Card> discarded,
      List<PublicBid> auction,
      int samples, ChipEvaluation.Frame scoring) {}

  public Score evaluate(
      Bid current, List<Card> seen, PreparationPlan preparation, List<PublicBid> auction) {
    return preparedScore(current, seen, preparation, auction, KNOWN_KITTY_SAMPLES);
  }

  public double confirmedMean(Bid current, List<Card> seen, PreparationPlan preparation) {
    return preparedScore(current, seen, preparation, List.of(), CONFIRM_KNOWN_KITTY_SAMPLES).mean();
  }

  /** 같은 배분의 정산 차가 불확실할 때만 128판으로 확대합니다. */
  public double compare(
      Bid current, List<Card> seen, PreparationPlan candidate, PreparationPlan baseline) {
    return compare(current, seen, candidate, baseline, List.of());
  }

  public double compare(
      Bid current, List<Card> seen, PreparationPlan candidate, PreparationPlan baseline,
      List<PublicBid> auction) {
    var left = preparedSamples(current, seen, candidate, auction, KNOWN_KITTY_SAMPLES);
    var right = preparedSamples(current, seen, baseline, auction, KNOWN_KITTY_SAMPLES);
    var differences =
        java.util.stream.IntStream.range(0, left.size())
            .map(i -> left.get(i).settlement() - right.get(i).settlement())
            .boxed()
            .toList();
    double difference = differences.stream().mapToInt(Integer::intValue).average().orElseThrow();
    if (needsConfirmation(differences)) {
      return preparedScore(current, seen, candidate, auction, CONFIRM_KNOWN_KITTY_SAMPLES).mean()
          - preparedScore(current, seen, baseline, auction, CONFIRM_KNOWN_KITTY_SAMPLES).mean();
    }
    return difference;
  }

  static boolean needsConfirmation(List<Integer> differences) {
    if (differences.size() < 2) {
      return true;
    }
    double mean = differences.stream().mapToInt(Integer::intValue).average().orElseThrow();
    double squares = differences.stream().mapToDouble(x -> (x - mean) * (x - mean)).sum();
    double standardError = Math.sqrt(squares / (differences.size() - 1) / differences.size());
    // 기존 4점 근접 비교도 유지하되, 변동이 큰 32판의 95% 구간(t≈2.04)도 봅니다.
    return Math.abs(mean) <= Math.max(4, 2.04 * standardError);
  }

  private Score preparedScore(
      Bid current,
      List<Card> seen,
      PreparationPlan preparation,
      List<PublicBid> auction,
      int samples) {
    var outcomes = preparedSamples(current, seen, preparation, auction, samples);
    return new Score(
        outcomes.stream().mapToInt(Outcome::settlement).average().orElseThrow(),
        (int) outcomes.stream().filter(Outcome::succeeded).count());
  }

  private List<Outcome> preparedSamples(
      Bid current,
      List<Card> seen,
      PreparationPlan preparation,
      List<PublicBid> auction,
      int samples) {
    List<Card> kept =
        DeckFactory.create().stream()
            .filter(seen::contains)
            .filter(card -> !preparation.discarded().contains(card))
            .toList();
    var key =
        new PreparedEvaluationKey(
            current,
            kept,
            preparation.contract(),
            preparation.friend(),
            Set.copyOf(preparation.discarded()),
            List.copyOf(auction),
            samples, ChipEvaluation.cacheKey());
    if (PREPARED_CACHE.size() > 512) {
      PREPARED_CACHE.clear();
    }
    var cached = PREPARED_CACHE.get(key);
    if (cached != null) return cached;
    List<Card> unseen = DeckFactory.create().stream().filter(card -> !seen.contains(card)).toList();
    String seenKey = seen.stream().map(Card::toCode).sorted().toList().toString();
    Random random = new Random(seenKey.hashCode());
    List<Outcome> outcomes = new ArrayList<>();
    for (int sample = 0; sample < samples; sample++) {
      if (Thread.currentThread().isInterrupted()) throw new CancellationException();
      List<Card> opponents = new ArrayList<>(unseen);
      Collections.shuffle(opponents, random);
      RoundState round =
          createRound(kept, current, preparation.discarded(), opponents, key.auction());
      round.takeKitty(DECLARER);
      try (var seats = ChipEvaluation.synthetic();
           var allocation = ChipEvaluation.withDraw(opponents, seenKey)) {
        outcomes.add(playPrepared(round, preparation));
      }
    }
    var completed = List.copyOf(outcomes);
    var previous = PREPARED_CACHE.putIfAbsent(key, completed);
    return previous == null ? completed : previous;
  }

  public static Outcome playPrepared(RoundState round, PreparationPlan preparation) {
    applyPreparation(round, preparation);
    return playResolved(round);
  }

  /** 비교 대상이 특정 프렌드가 아니면 실제 준비 정책이 최종 공약과 프렌드를 확정합니다. */
  public static ResolvedPreparation resolvePreparation(RoundState round, PreparationPlan preparation) {
    int first = round.contractHistory().size();
    discard(round, preparation);
    int middle = round.contractHistory().size();
    ROUND_PREPARATION.choosePreparedFriend(
        round, preparation.contract(), bid -> round.reviseContract(DECLARER, bid),
        friend -> round.chooseFriend(DECLARER, friend));
    var history = round.contractHistory();
    return new ResolvedPreparation(
        List.copyOf(history.subList(first, middle)), preparation.discarded(),
        List.copyOf(history.subList(middle, history.size())), round.friendSelection().orElseThrow());
  }

  public static Outcome playPrepared(RoundState round, ResolvedPreparation preparation) {
    applyPreparation(round, preparation);
    return playResolved(round);
  }

  public static double scorePreparedBid(RoundState round, ResolvedPreparation preparation) {
    applyPreparation(round, preparation);
    boolean solo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
    return ChipEvaluation.bidScore(ROUND_SERVICE.playToEnd(round), solo, DECLARER);
  }

  public static void applyPreparation(RoundState round, ResolvedPreparation preparation) {
    for (var bid : preparation.beforeDiscard()) round.reviseContract(DECLARER, bid);
    round.discard(DECLARER, preparation.discarded());
    for (var bid : preparation.afterDiscard()) round.reviseContract(DECLARER, bid);
    round.chooseFriend(DECLARER, preparation.friend());
  }

  private static Outcome playResolved(RoundState round) {
    boolean declaredSolo = round.friendSelection().orElseThrow() == SpecialFriend.NONE;
    RoundResult result = ROUND_SERVICE.playToEnd(round);
    return new Outcome(
        ChipEvaluation.score(result, declaredSolo, DECLARER), result.succeeded());
  }

  public static void applyPreparation(RoundState round, PreparationPlan preparation) {
    discard(round, preparation);
    var history = round.contractHistory();
    for (var bid :
        PreparationDeclarations.declarationSequence(
            round.friendView(DECLARER), history.get(0), history, preparation.contract(),
            Optional.of(preparation.friend()))) {
      round.reviseContract(DECLARER, bid);
    }
    round.chooseFriend(DECLARER, preparation.friend());
  }

  private static void discard(RoundState round, PreparationPlan preparation) {
    RoundPreparation.applyDiscardPlan(
        round, preparation, bid -> round.reviseContract(DECLARER, bid),
        cards -> round.discard(DECLARER, cards));
  }

  public static RoundState createRound(
      List<Card> own, Bid contract, List<Card> kitty, List<Card> opponentPool) {
    return createRound(own, contract, kitty, opponentPool, List.of());
  }

  public static RoundState createRound(
      List<Card> own,
      Bid contract,
      List<Card> kitty,
      List<Card> opponentPool,
      List<PublicBid> auction) {
    Map<Seat, List<Card>> hands = new HashMap<>();
    hands.put(DECLARER, own);
    for (int index = 1; index < SEATS.size(); index++) {
      int start = (index - 1) * 10;
      hands.put(SEATS.get(index), List.copyOf(opponentPool.subList(start, start + 10)));
    }
    return RoundState.start(ORDER, new BiddingResult(DECLARER, contract), hands, kitty, auction);
  }
}
