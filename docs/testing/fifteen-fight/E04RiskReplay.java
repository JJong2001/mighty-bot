package mighty.ai.bidding;

import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.model.*;

/** Reprice the risk-active archived E03 #31 candidate on independent same-deal payoffs. */
public final class E04RiskReplay {
  private static StandardCard card(String s){return (StandardCard)CardParser.parse(s);}
  public static void main(String[] args) {
    int count=Integer.parseInt(args[0]);
    var source=E02Independent.shape(31);
    var hand=source.hands().get(D06PolicyReplay.ME);
    var kitty=source.kitty();
    var unseen=DeckFactory.create().stream().filter(c->!hand.contains(c)&&!kitty.contains(c)).toList();
    var h18=new Bid(18,Trump.CLUB);
    var n19=new Bid(19,Trump.NO_TRUMP);
    var mud=CardParser.parseList("H2 H6 S10");
    var joker=new CardFriend(Joker.INSTANCE);
    if(!D06PolicyReplay.declaredAward(source).equals(h18))throw new AssertionError("expected #31");
    var plans=List.of(
        new D06PolicyReplay.Plan(List.of(),List.of(),mud,joker,Optional.of(card("H9")),Optional.empty(),
            Optional.empty(),h18,0L),
        new D06PolicyReplay.Plan(List.of(n19),List.of(),mud,joker,Optional.of(card("DA")),Optional.of(card("C4")),
            Optional.empty(),n19,0L),
        new D06PolicyReplay.Plan(List.of(n19),List.of(),mud,joker,Optional.of(card("H9")),Optional.empty(),
            Optional.empty(),n19,0L));
    var rng=new Random(451052914779L);
    System.out.println("board\tplan\tpoints\tactual\tnominal\tsuccess\tbackrun\tpool");
    for(int j=0;j<count;j++) {
      var pool=new ArrayList<>(unseen);Collections.shuffle(pool,rng);
      var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(D06PolicyReplay.ME,hand);
      for(int s=1;s<5;s++)hands.put(D06PolicyReplay.SEATS.get(s),List.copyOf(pool.subList((s-1)*10,s*10)));
      var i=new D06PolicyReplay.Input(hands,kitty,source.auction(),source.startingHistory(),source.shape());
      for(int a=0;a<plans.size();a++){
        var p=plans.get(a);var o=D06PolicyReplay.play(i,p,false,false);
        System.out.printf(Locale.ROOT,"%d\t%d\t%d\t%d\t%d\t%b\t%b\t%s%n",j,a,o.points(),
            o.immediate(),o.nominal(),o.made(),o.points()<=p.contract().points()-10,D06PolicyReplay.codes(pool));
      }
    }
  }
}