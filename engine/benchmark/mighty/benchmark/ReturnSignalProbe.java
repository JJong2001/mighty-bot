package mighty.benchmark;

import java.util.*;
import mighty.ai.play.*;
import mighty.game.Seat;
import mighty.game.trick.PublicPlay;

/** Hold the first return fixed, then trace the first effect of the public declaration. */
public final class ReturnSignalProbe {
  public static void main(String[] args) {
    var policy = new RulePlayPolicy();
    System.out.println("mask,seed,turn,seat,publicCard,hiddenCard,publicRule,hiddenRule,publicPoints,hiddenPoints");
    for (int mask : List.of(0,1,4,5)) {
      for (int seed = 0; seed < Integer.parseInt(args[0]); seed++) {
        var a = LastWaterReplay.start((mask&4)!=0,true,(mask&1)!=0,seed);
        var b = LastWaterReplay.start((mask&4)!=0,false,(mask&1)!=0,seed);
        String difference = "0,,,,,";
        boolean aligned = true;
        for (int i = 0; i < 50; i++) {
          var va = a.currentView();
          var vb = b.currentView();
          var aa = policy.choose(va);
          var ab = policy.choose(vb);
          if (i == 5) {
            if (!va.self().equals(new Seat(1)) || !aa.card().toCode().equals("CJ"))
              throw new AssertionError("not the expected public return");
            ab = aa;
          }
          if (aligned && !aa.equals(ab)) {
            if (i < 6 || !va.self().equals(vb.self()) || !va.hand().equals(vb.hand()))
              throw new AssertionError("different prefix");
            var ta = new ArrayList<TurnTrace>();
            var tb = new ArrayList<TurnTrace>();
            if (!policy.recommend(va,ta::add).action().equals(aa)
                || !policy.recommend(vb,tb::add).action().equals(ab))
              throw new AssertionError("trace mismatch");
            difference = (i+1)+","+va.self().index()+","+aa.card().toCode()+","+ab.card().toCode()
                +","+source(ta.get(0))+","+source(tb.get(0));
            aligned = false;
          }
          a.play(new PublicPlay(va.self(),aa));
          b.play(new PublicPlay(vb.self(),ab));
        }
        System.out.println(mask+","+seed+","+difference+","+a.result().orElseThrow().teamPoints()
            +","+b.result().orElseThrow().teamPoints());
      }
    }
  }

  private static String source(TurnTrace t) {
    return t.branch().split(" · ")[0].replace(',','/');
  }
}
