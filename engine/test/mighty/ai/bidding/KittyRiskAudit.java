package mighty.ai.bidding;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.preparation.RuleDiscardPolicy;
import mighty.ai.preparation.RuleFriendPolicy;
import mighty.application.round.RoundService;
import mighty.game.friend.SpecialFriend;
import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.Seat;
import mighty.game.round.ChipEvaluation;
import mighty.model.*;

/** Paired reproducible kitty probes. No opponent cards participate in plan selection. */
public final class KittyRiskAudit {
  public static void main(String[] args) {
    var contract = new Bid(15, Trump.NO_TRUMP);
    var service = new RoundService(new RuleDiscardPolicy(), new RuleFriendPolicy(),
        new RulePlayPolicy()::chooseForContractTrial);
    var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var balances = new HashMap<Seat,Integer>();
    seats.forEach(s -> balances.put(s, 40));
    for (var line : List.of("DQ DJ DT D7 D5 D2", "DQ D9 D8 D7 D5 D2")) {
      for (var sides : List.of("SA HA H4 C6", "SA HA HK CA")) {
        var hand = CardParser.parseList(line + " " + sides);
        var before = BidExpectedScoreEvaluator.sampledBeforeKitty(hand, contract);
        var random = new Random(args.length > 1 ? Long.parseLong(args[1]) : 120915L);
        var times = new long[100];
        var counts = new TreeMap<String,Integer>();
        for (int i = -10; i < times.length; i++) {
          var unseen = new ArrayList<>(DeckFactory.create());
          unseen.removeAll(hand);
          Collections.shuffle(unseen, random);
          var round = PreparedRoundEvaluator.createRound(hand, contract, unseen.subList(0,3),
              unseen.subList(3,43));
          long start = System.nanoTime();
          var plan = BidExpectedScoreEvaluator.sampledPreparation(round, contract, before);
          if (i < 0) continue;
          times[i] = System.nanoTime() - start;
          counts.merge(plan.contract().points() + plan.contract().trump().name(),1,Integer::sum);
          if (args.length > 0) {
            try (var scope = ChipEvaluation.bind(new ChipEvaluation.Table(seats, balances, 0), seats.get(0))) {
              double chips;
              if (args[0].equals("trial")) {
                PreparedRoundEvaluator.applyPreparation(round, plan);
                chips = ChipEvaluation.bidScore(service.playToEnd(round),
                    plan.friend() == SpecialFriend.NONE, seats.get(0));
              } else {
                var resolved = PreparedRoundEvaluator.resolvePreparation(round, plan);
                chips = PreparedRoundEvaluator.scorePreparedBid(
                    prepared(hand, contract, before, unseen), resolved);
              }
              System.out.println("draw " + i + " " + plan.contract().points() + " " + chips);
            }
          }
        }
        Arrays.sort(times);
        System.out.println(line+" "+sides+" before="+before+" "+counts+" ms median/p95="
            +times[49]/1e6+"/"+times[94]/1e6);
      }
    }
  }

  private static mighty.game.round.RoundState prepared(
      List<Card> hand, Bid contract, Bid before, List<Card> unseen) {
    var round = PreparedRoundEvaluator.createRound(hand, contract, unseen.subList(0,3),
        unseen.subList(3,43));
    if (!contract.equals(before)) round.reviseContract(new Seat(0), before);
    round.takeKitty(new Seat(0));
    return round;
  }
}
