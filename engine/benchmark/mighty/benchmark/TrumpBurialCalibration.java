package mighty.benchmark;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.*;
import mighty.ai.preparation.*;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Frozen plays, paired rescoring against the 0.3 baseline at fc68726. */
public class TrumpBurialCalibration {
  public static void main(String[] args) {
    boolean replay = Arrays.asList(args).contains("replay");
    boolean paired = Arrays.asList(args).contains("paired");
    if (paired && Arrays.stream(TrumpOwnership.class.getDeclaredMethods())
        .noneMatch(field -> field.getName().equals("auditBurialWeight")))
      throw new IllegalStateException("Compile the audit-only copy of TrumpOwnership first");
    if (replay) System.out.println("seed,burial,points,net,line");
    else if (paired) System.out.println("seed,weight,points,net,line");
    else System.out.println("seed,trick,observer,card,owner,buriedCount,p0,p1,p2,p3,p4");
    for (int i = 0; i < Integer.parseInt(args[0]); i++) {
      boolean stress = Arrays.asList(args).contains("stress");
      int seed = stress ? new int[]{115,134,154}[i] : i;
      var random = new Random((stress ? 150000L : 130000L) + seed);
      var deck = new ArrayList<>(DeckFactory.create());
      var trump = Trump.values()[seed % 4];
      do {
        Collections.shuffle(deck, random);
      } while (TrumpDiscardAudit.count(deck.subList(0, 10), trump) < (stress ? 8 : 5));
      var me = new Seat(0);
      var round = PreparedRoundEvaluator.createRound(deck.subList(0, 10),
          new Bid(15 + (seed / 4) % 3, trump), deck.subList(10, 13), deck.subList(13, 53));
      round.takeKitty(me);
      var burial = new RuleDiscardPolicy().choose(round.discardView(me));
      round.discard(me, burial);
      var friend = new RuleFriendPolicy().choose(round.friendView(me));
      round.chooseFriend(me, friend);
      if (paired || replay) {
        for (String weight : replay ? List.of("default") : List.of("0.3", "0.05")) {
          var copy = PreparedRoundEvaluator.createRound(deck.subList(0, 10), round.contract(),
              deck.subList(10, 13), deck.subList(13, 53));
          copy.takeKitty(me);
          copy.discard(me, burial);
          copy.chooseFriend(me, friend);
          if (paired) System.setProperty("audit.burial", weight);
          try {
            var play = new RulePlayPolicy();
            var line = new StringJoiner("-");
            for (int t = 0; t < 50; t++) {
              var v = copy.currentView();
              var a = play.choose(v);
              line.add(v.self().index() + a.card().toCode() + ":" + a.toString().replace(",", "/"));
              copy.play(new PublicPlay(v.self(), a));
            }
            var result = copy.result().orElseThrow();
            var net = mighty.game.round.RoundSettlement.nominal(result, false);
            String label = replay ? String.join("-", burial.stream().map(Card::toCode).sorted().toList()) : weight;
            System.out.println(seed + "," + label + "," + result.teamPoints() + "," + net.get(me) + "," + line);
          } finally {
            if (paired) System.clearProperty("audit.burial");
          }
        }
        continue;
      }
      var policy = new RulePlayPolicy();
      for (int turn = 0; turn < 50; turn++) {
        var view = round.currentView();
        int trick = turn / 5 + 1;
        if (!view.self().equals(me) && trick % 3 == 0) {
          var facts = new PlayFacts(view);
          for (var card : facts.cards().trumps().outside()) {
            var prob = facts.cards().trumps().ownerProbabilities(card, facts);
            // 주공 외에 후보가 없고 묻힘을 할인하지 않으면 추정치도 1이 된다.
            // 이때 공개 정보로 확정되지 않은 카드까지 평가에서 누락하지 않는다.
            if (prob.isEmpty() || prob.keySet().stream()
                .anyMatch(seat -> facts.locations().guaranteedInHand(seat, card))) continue;
            int index = deck.indexOf(card);
            int owner = burial.contains(card) ? 5 : index < 13 ? 0 : 1 + (index - 13) / 10;
            if (owner != 5 && !prob.containsKey(new Seat(owner))) throw new AssertionError(card);
            var row = new StringBuilder(seed + "," + trick + "," + view.self().index() + ","
                + card.toCode() + "," + owner + "," + TrumpDiscardAudit.count(burial, trump));
            for (int s = 0; s < 5; s++) row.append(",").append(prob.getOrDefault(new Seat(s), 0.0));
            System.out.println(row);
          }
        }
        round.play(new PublicPlay(view.self(), policy.choose(view)));
      }
      if (round.result().isEmpty()) throw new AssertionError(seed);
    }
  }
}
