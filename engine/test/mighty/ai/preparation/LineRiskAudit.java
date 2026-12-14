package mighty.ai.preparation;

import java.util.*;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.planning.distribution.NoTrumpDistributionEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.round.RoundSettlement;
import mighty.model.*;

/** Offline synthetic scenarios. Condition on hidden cards only to stratify the report. */
public final class LineRiskAudit {
  static final Seat SELF = new Seat(0);
  static final RoundService SERVICE = new RoundService(new RuleDiscardPolicy(),
      new RuleFriendPolicy(), new RulePlayPolicy()::chooseForContractTrial);
  record Result(int chips, int actual, int points, boolean win, boolean suitLost) {}
  static Result play(List<Card> hand, List<Card> buried, List<Card> pool, Bid award,
      PreparationPlan plan, Suit suit) {
    var round = PreparedRoundEvaluator.createRound(hand, award, buried, pool);
    round.takeKitty(SELF);
    PreparedRoundEvaluator.applyPreparation(round, plan);
    var end = SERVICE.playToEnd(round);
    boolean lost = round.history().stream().anyMatch(t -> !SELF.equals(t.winner())
        && !end.friend().filter(t.winner()::equals).isPresent()
        && t.cards().stream().anyMatch(p -> SELF.equals(p.seat())
            && p.action().card() instanceof StandardCard c && c.suit() == suit));
    var balances = new HashMap<Seat, Integer>();
    end.captured().keySet().forEach(seat -> balances.put(seat, 40));
    boolean solo = plan.friend() == mighty.game.friend.SpecialFriend.NONE;
    int actual = RoundSettlement.settle(end, solo, balances, 0, new Random(1)).net(SELF);
    return new Result(RoundSettlement.nominal(end, solo).get(SELF), actual, end.teamPoints(),
        end.succeeded(), lost);
  }

  static void report(String label, List<Result> rows) {
    System.out.printf(Locale.ROOT, "%s n=%d succeeded=%d lost=%d points=%.3f nominal=%.3f actual=%.3f%n",
        label, rows.size(), rows.stream().filter(Result::win).count(),
        rows.stream().filter(Result::suitLost).count(),
        rows.stream().mapToInt(Result::points).average().orElseThrow(),
        rows.stream().mapToInt(Result::chips).average().orElseThrow(),
        rows.stream().mapToInt(Result::actual).average().orElseThrow());
  }

  public static void main(String[] args) {
    var heart = new Bid(16, Trump.HEART);
    var hand = CardParser.parseList("DA DJ D9 D8 D7 D5 D2 JK CA SQ");
    var buried = CardParser.parseList("HT HJ HQ");
    var seen = new ArrayList<>(hand);
    seen.addAll(buried);
    var explorer = new DiscardPlanExplorer();
    var options = explorer.explore(new DiscardView(SELF, heart, seen), heart);
    var low = options.stream().map(DiscardPlanExplorer.Candidate::plan)
        .filter(p -> p.contract().equals(new Bid(18, Trump.DIAMOND))
            && p.discarded().containsAll(buried)).findFirst().orElseThrow();
    System.out.println(low);
    System.out.println("20D generated: " + options.stream().anyMatch(c ->
        c.plan().contract().equals(new Bid(20, Trump.DIAMOND))));
    var high = new PreparationPlan(new Bid(20, Trump.DIAMOND), low.discarded(),
        low.friend(), low.reason(), low.openingLead(), low.secondLead());
    var initial = CardParser.parseList("DA DJ D9 D8 D7 JK CA HT HJ HQ");
    var kitty = CardParser.parseList("D5 D2 SQ");
    var a = new ArrayList<Result>();
    var b = new ArrayList<Result>();
    var delta = new IntSummaryStatistics();
    double squares = 0;
    var random = new Random(20261214);
    for (int i = 0; i < 128; i++) {
      var pool = new ArrayList<>(DeckFactory.create());
      pool.removeAll(seen);
      Collections.shuffle(pool, random);
      var x = play(initial, kitty, pool, heart, low, Suit.SPADE);
      var y = play(initial, kitty, pool, heart, high, Suit.SPADE);
      a.add(x);
      b.add(y);
      int diff = x.chips() - y.chips();
      delta.accept(diff);
      squares += diff * diff;
    }
    report("18D", a);
    report("20D", b);
    System.out.println("mean 18-20=" + delta.getAverage() + " SE="
        + Math.sqrt((squares / delta.getCount() - delta.getAverage() * delta.getAverage())
            / (delta.getCount() - 1)));

    var nt = new Bid(17, Trump.NO_TRUMP);
    var cards = CardParser.parseList("DK D10 D9 D8 D7 D6 HA HK CA SA");
    var away = CardParser.parseList("C2 C4 H2");
    var plan = new PreparationPlan(nt, away, new CardFriend(Joker.INSTANCE), "SPECIAL",
        Optional.of((StandardCard) CardParser.parse("CA")),
        Optional.empty());
    System.out.println(NoTrumpDistributionEvaluator.evaluate(BiddingHand.from(cards), away, Joker.INSTANCE));
    System.out.println(mighty.ai.planning.NoTrumpOpeningPlanner.forCandidate(BiddingHand.from(cards), away, Joker.INSTANCE, 0, List.of()));
    var own = DeckFactory.create().stream().filter(cards::contains).toList();
    random = new Random((own.stream().map(Card::toCode).toList().toString() + "/" +
        away.stream().map(Card::toCode).sorted().toList()).hashCode());
    var longDefense = new ArrayList<Result>();
    var start = new Bid(16, Trump.DIAMOND);
    var all = new ArrayList<>(cards);
    all.addAll(away);
    var choices = explorer.explore(new DiscardView(SELF, start, all), start);
    for (var candidate : choices) System.out.println(candidate.plan() + " estimated losses=" + candidate.estimatedLosses());
    var rows = new LinkedHashMap<PreparationPlan, List<Result>>();
    for (var candidate : choices) {
      var option = candidate.plan();
      if (option.reason().equals("SPECIAL") && option.secondLead().equals(Optional.of(CardParser.parse("D6")))
          && option.discarded().equals(away)) rows.put(option, new ArrayList<>());
    }
    int longThree = 0, longFour = 0, honorThree = 0;
    var unconditioned = new ArrayList<Result>();
    var concentrated = new ArrayList<Result>();
    var honors = CardParser.parseList("DA DQ DJ");
    int trials = 0, matched = 0;
    int[] predicted = new int[3], falseWins = new int[3], falseLosses = new int[3];
    while (trials < 20000) {
      var pool = new ArrayList<>(DeckFactory.create());
      pool.removeAll(cards);
      pool.removeAll(away);
      Collections.shuffle(pool, random);
      trials++;
      boolean event = false, length = false, three = false, danger = false;
      for (int i = 0; i < 40; i += 10) {
        var seat = pool.subList(i, i + 10);
        if (!seat.contains(Joker.INSTANCE) && seat.stream().filter(c ->
            c instanceof StandardCard s && s.suit() == Suit.DIAMOND).count() >= 4) length = true;
        if (!seat.contains(Joker.INSTANCE) && seat.stream().filter(c -> c instanceof StandardCard s
            && s.suit() == Suit.DIAMOND).count() >= 3) {
          three = true;
          if (!Collections.disjoint(seat, honors)) danger = true;
        }
        if (seat.containsAll(honors) && !seat.contains(Joker.INSTANCE)
            && seat.stream().filter(c -> c instanceof StandardCard s && s.suit() == Suit.DIAMOND)
                .count() == 4) event = true;
      }
      if (three) longThree++;
      if (length) longFour++;
      if (danger) honorThree++;
      if (event) matched++;
      if (trials <= 256) for (var entry : rows.entrySet())
        entry.getValue().add(play(cards, away, pool, start, entry.getKey(), Suit.DIAMOND));
      if (trials <= 256 || event && concentrated.size() < 64) {
        var r = play(cards, away, pool, nt, plan, Suit.DIAMOND);
        int model = mighty.ai.planning.distribution.RouteAudit.predictedPoints(own, away, pool);
        for (int group = 0; group < 3; group++) {
          if (group == 0 && trials > 256 || group == 1 && (trials > 256 || !length)
              || group == 2 && (!event || concentrated.size() >= 64)) continue;
          if (model >= 17) predicted[group]++;
          if (model >= 17 && !r.win()) falseWins[group]++;
          if (model < 17 && r.win()) falseLosses[group]++;
        }
        if (trials <= 256) {
          unconditioned.add(r);
          if (length) longDefense.add(r);
        }
        if (event && concentrated.size() < 64) concentrated.add(r);
      }
    }
    System.out.println("AQJx opposition frequency " + matched + "/" + trials);
    System.out.println("model wins / false wins / false losses: " + Arrays.toString(predicted)
        + Arrays.toString(falseWins) + Arrays.toString(falseLosses));
    System.out.println("3+ / 4+ / 3+ honor " + longThree + " " + longFour + " " + honorThree);
    rows.forEach((option, results) -> report(option.contract().toString(), results));
    report("17NT", unconditioned);
    report("17NT defense 4+", longDefense);
    report("17NT AQJx", concentrated);
  }
}
