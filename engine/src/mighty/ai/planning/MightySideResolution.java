package mighty.ai.planning;

import java.util.*;
import mighty.ai.analysis.HoldingControl;
import mighty.game.friend.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/** An independent main run can spend allied Mighty on a side loss, not on promotion. */
public final class MightySideResolution {
  public static final String ROUTE = "MIGHTY_SIDE_RESOLUTION";
  private MightySideResolution() {}

  public static List<StandardCard> openings(List<Card> own, List<Card> buried, Suit main,
      FriendSelection friend) {
    if (!own.contains(Joker.INSTANCE) || own.contains(Rules.mighty(Trump.NO_TRUMP))
        || !friend.equals(new CardFriend(Rules.mighty(Trump.NO_TRUMP)))) return List.of();
    var holding=HoldingControl.analyze(own,buried,Trump.NO_TRUMP,main);
    // The same residual boundary used for ordinary run-before-support, but
    // with only natural tops as sweeps: Joker is reserved for lead recovery.
    if(holding.topRun()<2 || (holding.topRun()!=holding.length()
        && NoTrumpControlPlan.naturalSweepResidual(own,buried,main)>=1.0)) return List.of();
    var result=new ArrayList<StandardCard>();
    for(Suit s:Suit.values()) {
      if(s==main) continue;
      var side=HoldingControl.analyze(own,buried,Trump.NO_TRUMP,s);
      if(side.length()<=side.topRun()) continue;
      own.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
          .filter(c->c.suit()==s&&!c.equals(Rules.mighty(Trump.NO_TRUMP)))
          .min(Comparator.comparingInt(c->c.rank().value())).ifPresent(result::add);
    }
    return List.copyOf(result);
  }
}
