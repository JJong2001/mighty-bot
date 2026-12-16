package mighty.ai.preparation;

import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.friend.SpecialFriend;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.observation.DiscardView;
import mighty.game.round.ChipEvaluation;
import mighty.model.*;
import org.junit.jupiter.params.provider.CsvSource;

/** 고정 손패별 선별 전후 공통 배분 비교. 첫 8배분에서 고른 안과 기준안을 독립 검증한다. */
public final class DiscardPlanTrial {
  private static final Bid CURRENT = new Bid(16, Trump.DIAMOND);
  private static final Seat SELF = new Seat(0);
  private static final int SCREEN = 8;
  private static final int VERIFY = 24;

  public static void main(String[] args) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var chips = new LinkedHashMap<Seat, Integer>();
    seats.forEach(s -> chips.put(s, 40));
    var source = Arrays.stream(DiscardPlanExplorerTest.class.getDeclaredMethods())
        .filter(m -> m.getName().equals("retainsPlan")).findFirst().orElseThrow()
        .getAnnotation(CsvSource.class);
    try (var ledger = ChipEvaluation.bind(new ChipEvaluation.Table(seats, chips, 0), SELF)) {
      System.out.println("hand\tgroup\tseed\tchips\twin\tplan");
      for (String row : source.value()) {
        var f = row.split(",");
        if (args.length == 0 || args[0].contains(f[0]))
          compare(f, CardParser.parseList(f[1]), args.length > 1 && args[1].equals("reference"));
      }
    }
  }

  private static List<PreparationPlan> plans(DiscardView view, boolean prune) {
    return new DiscardPlanExplorer(prune).explore(view, CURRENT).stream()
        .map(c -> {
          var p = c.plan();
          return new PreparationPlan(p.contract(), p.discarded(), p.friend(),
              c.secondCallsJoker() ? "CALL_JOKER" : "", p.openingLead(), p.secondLead());
        }).toList();
  }

  private static void compare(String[] f, List<Card> hand, boolean referenceOnly) {
    String id = f[0];
    var view = new DiscardView(SELF, CURRENT, hand);
    var kept = plans(view, true);
    var broad = plans(view, false);
    var excluded = broad.stream().filter(p -> !kept.contains(p)).toList();
    var reference = kept.stream().filter(p ->
        p.contract().equals(new Bid(Integer.parseInt(f[2]), Trump.valueOf(f[3])))
            && Set.copyOf(p.discarded()).equals(Set.copyOf(CardParser.parseList(f[4])))
            && p.openingLead().orElseThrow().toCode().equals(f[6])
            && p.secondLead().map(Card::toCode).orElse("-").equals(f[7])
            && p.friend().equals(switch (f[5]) {
              case "NONE" -> SpecialFriend.NONE;
              case "FIRST" -> SpecialFriend.FIRST_TRICK;
              default -> new mighty.game.friend.CardFriend(CardParser.parse(f[5]));
            })).findFirst().orElseThrow();
    System.err.println(id + " " + broad.size() + " " + kept.size() + " " + excluded.size());
    var scores = new LinkedHashMap<PreparationPlan, Integer>();
    kept.forEach(p -> scores.put(p, 0));
    excluded.forEach(p -> scores.put(p, 0));
    var unseen = new ArrayList<>(DeckFactory.create());
    unseen.removeAll(hand);
    var labels = new LinkedHashMap<String, PreparationPlan>();
    var verification = new LinkedHashMap<PreparationPlan, List<Integer>>();
    for (int i = referenceOnly ? SCREEN : 0; i < SCREEN + VERIFY; i++) {
      if (i == SCREEN) {
        labels.put("reference", reference);
        if (!referenceOnly) {
          var order = Comparator.comparingInt(scores::get);
          labels.put("kept", Collections.max(kept, order));
          labels.put("original", Collections.max(broad, order));
          if (!excluded.isEmpty()) labels.put("excluded", Collections.max(excluded, order));
        }
        scores.keySet().retainAll(labels.values());
        scores.keySet().forEach(p -> verification.put(p, new ArrayList<>()));
      }
      long seed = 1400000L + 1000 * (id.charAt(0) - 'A') + i;
      var pool = new ArrayList<>(unseen);
      Collections.shuffle(pool, new Random(seed));
      for (var entry : scores.entrySet()) {
        var p = entry.getKey();
        var round = PreparedRoundEvaluator.createRound(hand.subList(0, 10), CURRENT,
            hand.subList(10, 13), pool);
        round.takeKitty(SELF);
        try (var draw = ChipEvaluation.withDraw(pool, id)) {
          var o = PreparedRoundEvaluator.playPrepared(round, p);
          if (o.gameEnds().isEmpty()) throw new IllegalStateException("ledger");
          entry.setValue(entry.getValue() + o.settlement());
          if (i >= SCREEN) verification.get(p).add(o.settlement());
          String group = excluded.contains(p) ? "excluded" : broad.contains(p) ? "both" : "new";
          System.out.println(id + "\t" + group + "\t" + seed + "\t" + o.settlement()
              + "\t" + o.succeeded() + "\t" + p);
        }
      }
    }
    labels.forEach((label, p) -> {
      var values = verification.get(p);
      double mean = values.stream().mapToInt(Integer::intValue).average().orElseThrow();
      System.err.printf(Locale.ROOT, "%s %s %.2f %s%n", id, label, mean, p);
    });
  }
}
