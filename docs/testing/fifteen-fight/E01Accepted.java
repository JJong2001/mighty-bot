package mighty.ai.bidding;

import java.nio.file.Path;
import java.util.List;
import mighty.game.friend.CardFriend;
import mighty.game.friend.SpecialFriend;

/** The separate S16 trace where D06 actually accepts a healthy challenger. */
public final class E01Accepted extends D05 {
  public static void main(String[] args) {
    final java.util.Map<Integer,E01External.Saved> records;
    try { records = E01External.source(Path.of(args[0])); }
    catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    var base = new E01External.Arm("base",List.of(),List.of(),E01External.AUTO_MUD,
        SpecialFriend.FIRST_TRICK,List.of(),"C4");
    var accepted = new E01External.Arm("accepted",List.of(),List.of(),E01External.AUTO_MUD,
        new CardFriend(card("CA")),List.of("DA","C4"),"");
    System.out.println("board\tarm\tpoints\tactual\tnominal\tsuccess\tfirst\tsecond");
    for(var e:records.entrySet()) for(var arm:List.of(base,accepted)) {
      var r=E01External.replay(e.getValue().hands(),e.getValue().kitty(),arm,false);
      System.out.printf("%d\t%s\t%d\t%d\t%d\t%b\t%s\t%s%n",e.getKey(),arm.id(),
          r.points(),r.actual(),r.nominal(),r.success(),r.first(),r.second());
    }
  }
}