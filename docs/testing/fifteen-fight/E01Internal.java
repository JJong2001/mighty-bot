package mighty.ai.bidding;

import java.util.*;
import mighty.game.Seat;
import mighty.game.deal.DeckFactory;
import mighty.model.Card;

/**
 * E01 candidate scoring counterfactual. This is not the selection engine: all eight arms
 * are deliberately admitted on the same allocations. Banks match the randomization used
 * for ordinary prepare and D06 respectively, not D06's cross-arm screen or confirmation rule.
 */
public final class E01Internal extends D05 {
  public static void main(String[] args) {
    int count = Integer.parseInt(args[0]);
    String bank = args[1];
    var d = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(d, new Random(17501482));
    var original = new LinkedHashMap<Seat,List<Card>>();
    for (int j=0;j<5;j++) original.put(SEATS.get(j), List.copyOf(d.subList(10*j,10*j+10)));
    var own = morph(original, "2").get(ME);
    var kitty = List.copyOf(d.subList(50,53));
    var seen = new ArrayList<>(own);
    seen.addAll(kitty);
    var sorted = seen.stream().map(Card::toCode).sorted().toList();
    long seed = switch (bank) {
      case "prepare" -> sorted.toString().hashCode();
      case "d06" -> 0x31a36L ^ sorted.hashCode();
      default -> throw new IllegalArgumentException(bank);
    };
    var random = new Random(seed);
    var unseen = DeckFactory.create().stream().filter(c -> !seen.contains(c)).toList();
    System.out.println("bank\tboard\tpolicy\tarm\tpoints\tactual\tnominal\tsuccess\tnanos\tpool");
    for (int j=0;j<count;j++) {
      var pool = new ArrayList<>(unseen);
      Collections.shuffle(pool,random);
      var hands = new LinkedHashMap<Seat,List<Card>>();
      hands.put(ME,own);
      for (int s=1;s<5;s++) hands.put(SEATS.get(s), List.copyOf(pool.subList((s-1)*10,s*10)));
      var codes=pool.stream().map(Card::toCode).toList();
      for (var arm : E01External.ARMS) for (boolean cheap : List.of(true,false)) {
        long start = System.nanoTime();
        var out = E01External.replay(hands,kitty,arm,cheap);
        System.out.printf(Locale.ROOT,"%s\t%d\t%s\t%s\t%d\t%d\t%d\t%b\t%d\t%s%n",
            bank,j,cheap?"trial":"live",arm.id(),out.points(),out.actual(),out.nominal(),
            out.success(),System.nanoTime()-start,String.join(",",codes));
      }
    }
  }
}