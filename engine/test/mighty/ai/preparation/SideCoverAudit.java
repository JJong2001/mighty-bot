package mighty.ai.preparation;

import static mighty.ai.preparation.LineRiskAudit.*;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundSettlement;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Matched trials after a forced side queen lead, with a known friend. */
public final class SideCoverAudit {
  static PublicPlay playCard(int seat, String card) {
    return new PublicPlay(new Seat(seat), new StandardPlay((StandardCard) CardParser.parse(card), false));
  }

  public static void main(String[] args) {
    if (args.length > 0) trace = true;
    if (args.length > 1) forced = args[1];
    if (!trace) run("C2 H6 HK DA DK D9 D8 D6 D5 S7");
    run("C2 H6 HK DA DK DQ D8 D6 JK SA");
  }

  static boolean trace;
  static String forced;

  static void run(String cards) {
    System.out.println(cards);
    var hand = CardParser.parseList(cards);
    var buried = CardParser.parseList("C9 CJ S3");
    var bid = new Bid(17, Trump.DIAMOND);
    var plan = new PreparationPlan(bid, buried, new CardFriend(CardParser.parse("CK")), "TEST");

    for (int lead : new int[]{4, 2, 1}) {
      if (trace && lead != 1) continue;
      for (int friend : lead == 4 ? new int[]{1, 2, 3} : lead == 2 ? new int[]{1, 3} : new int[]{2}) {
        var random = new Random(20261215 + lead);
        var prefix = new ArrayList<PublicPlay>();
        prefix.add(playCard(0, "C2"));
        for (int i = 1; i <= 4; i++)
          prefix.add(playCard(i, i == lead ? "CA" : i == friend ? "CK" : "C" + (i + 3)));
        for (int i = lead; i < 5; i++) prefix.add(playCard(i, i == lead ? "HQ" : "H" + i));
        int[] wins = new int[2];
        int[] tricks = new int[2];
        double sum = 0, square = 0;
        int n = 192;
        for (int trial = 0; trial < n; trial++) {
          var rest = new ArrayList<>(DeckFactory.create());
          rest.removeAll(hand);
          rest.removeAll(buried);
          prefix.forEach(p -> rest.remove(p.action().card()));
          Collections.shuffle(rest, random);
          var pool = new ArrayList<Card>();
          for (int i = 1; i <= 4; i++) {
            for (var p : prefix) if (p.seat().index() == i) pool.add(p.action().card());
            while (pool.size() < i * 10) pool.add(rest.remove(rest.size() - 1));
          }
          int diff = 0;
          for (int k = 0; k < 2; k++) {
            var round = PreparedRoundEvaluator.createRound(hand, bid, buried, pool);
            round.takeKitty(SELF);
            PreparedRoundEvaluator.applyPreparation(round, plan);
            prefix.forEach(round::play);
            if (k == 0 && "policy".equals(forced)) {
              round.play(new PublicPlay(SELF, new mighty.ai.play.RulePlayPolicy()
                  .chooseForContractTrial(round.currentView())));
            } else round.play(playCard(0, k == 0 ? "HK" : "H6"));
            if (trace && trial == 0 && k == 0)
              System.err.println(new mighty.ai.play.RulePlayPolicy().recommend(round.currentView()));
            if (forced != null && !"policy".equals(forced) && k == 0) round.play(playCard(0, forced));
            var end = SERVICE.playToEnd(round);
            if (trace) {
              System.out.print(trial + " " + k + " " + end.teamPoints() + " "
                  + RoundSettlement.nominal(end, false).get(SELF));
              for (var trick : round.history()) {
                System.out.print(" " + trick.winner().index() + ":" + String.join(",", trick.cards().stream()
                    .map(p -> p.action().card().toCode()).toList()));
              }
              System.out.println();
            }
            if (end.succeeded()) wins[k]++;
            int seat = round.history().get(1).winner().index();
            if (seat == 0 || seat == friend) tricks[k]++;
            diff += (k == 0 ? 1 : -1) * RoundSettlement.nominal(end, false).get(SELF);
          }
          sum += diff;
          square += diff * diff;
        }
        System.out.printf(Locale.ROOT, "behind=%d friend=%d n=%d K/6 tricks=%s wins=%s D=%.2f SE=%.2f%n",
            lead-1, friend, n, Arrays.toString(tricks), Arrays.toString(wins),
            sum/n, Math.sqrt((square-sum*sum/n)/(n*(n-1))));
      }
    }
  }
}
