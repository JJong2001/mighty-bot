package mighty.benchmark;

import java.util.*;
import mighty.ai.play.*;
import mighty.game.Seat;
import mighty.game.action.StandardPlay;
import mighty.game.round.RoundSettlement;
import mighty.game.trick.PublicPlay;
import mighty.model.Suit;

/** Diagnostic only. Force one legal club return after the same opening, then release control. */
public final class ReturnRankProbe {
  public static void main(String[] args) {
    var policy = new RulePlayPolicy();
    var chips = new HashMap<Seat,Integer>();
    for (int i = 0; i < 5; i++) chips.put(new Seat(i),40);
    System.out.println("mask,seed,natural,forced,points,chips");
    for (int mask = 0; mask < 8; mask++) {
      for (int seed = 0; seed < Integer.parseInt(args[0]); seed++) {
        var round = LastWaterReplay.start((mask&4)!=0,(mask&2)!=0,(mask&1)!=0,seed);
        String natural = "", forced = "";
        while (round.result().isEmpty()) {
          var v = round.currentView();
          var action = policy.choose(v);
          if (v.trickNumber().value() == 2 && v.trick().isEmpty()) {
            if (!v.self().equals(new Seat(1))) throw new AssertionError("unexpected leader");
            natural = action.card().toCode();
            var clubs = new PlayFacts(v).legalActions().stream()
                .filter(StandardPlay.class::isInstance).map(StandardPlay.class::cast)
                .filter(a -> a.card().suit() == Suit.CLUB && !a.call())
                .sorted(Comparator.comparingInt(a -> a.card().rank().value())).toList();
            // 공개 시 낮은 반환을, 미공개 시 공개 쌍의 높은 반환을 비교한다.
            action = clubs.get((mask&2)!=0 ? 0 : clubs.size()-1);
            forced = action.card().toCode();
          }
          round.play(new PublicPlay(v.self(), action));
        }
        var result = round.result().orElseThrow();
        var net = RoundSettlement.settle(result,false,chips,0,new Random(seed)).ordinary();
        System.out.printf("%d,%d,%s,%s,%d,%d%n",mask,seed,natural,forced,
            result.teamPoints(),net.get(new Seat(0)));
      }
    }
  }
}
