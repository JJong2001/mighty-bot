package mighty.ai.bidding;
import java.util.*;
import java.nio.file.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.rule.Rules;
import mighty.model.*;

public final class D04CoverageScreen {
  static final Set<Long> PASSES=Set.of(17175948L,17192872L,17473390L,17501482L,17543598L,17720632L,
      17733957L,17788542L,19160717L,19465379L,19485750L,19503763L);
  static String shapes(List<Card> exposed) {
    var mighty=Rules.mighty(Trump.NO_TRUMP);
    if (!exposed.contains(mighty)||!exposed.contains(Joker.INSTANCE))return "";
    var cards=exposed.stream().filter(c->c instanceof StandardCard).map(c->(StandardCard)c)
        .filter(c->!c.equals(mighty)).toList();
    var best=new ArrayList<String>();
    for(var suit:Suit.values()){
      var main=cards.stream().filter(c->c.suit()==suit).sorted(Comparator.comparingInt((StandardCard c)->c.rank().value()).reversed()).toList();
      if(main.size()<5)continue;
      var higher=DeckFactory.create().stream().filter(StandardCard.class::isInstance)
          .map(StandardCard.class::cast).filter(c->!c.equals(mighty)&&c.suit()==suit&&c.rank().value()>main.get(0).rank().value()).toList();
      if(higher.size()!=2 || main.get(0).rank().value()-main.get(1).rank().value()!=1)continue;
      var side=cards.stream().filter(c->c.suit()!=suit&&c.rank()==Rank.ACE).toList();
      if(side.isEmpty())continue;
      if(main.get(1).rank().value()-main.get(main.size()-1).rank().value()<2)continue;
      best.add(suit+":"+main+" outside="+higher+" side="+side);
    }
    return String.join("; ",best);
  }
  public static void main(String[] args)throws Exception{
    for(String row:Files.readAllLines(Path.of(args[0]))){
      if(row.isBlank()) continue;
      var f=row.split("\t"); long seed=Long.parseLong(f[0]);
      var rival=Arrays.stream(Trump.values()).filter(t->t.name().startsWith(f[1].substring(2))).findFirst().orElseThrow();
      var original=new ArrayList<>(DeckFactory.create());
      Collections.shuffle(original,new Random(seed));
      var cards=new ArrayList<>(original.subList(0,10));
      var exact=new ArrayList<Card>(cards);
      exact.addAll(original.subList(50,53));
      System.out.printf("SCREEN\tORIGINAL\t%d\t-1\t%s%n",seed,shapes(exact));
      if(!PASSES.contains(seed))continue;
      for(int i=0;i<16;i++){
        var rng=new Random(62000000L+(seed-17000000L)*256+i);
        var rest=new ArrayList<>(DeckFactory.create());rest.removeAll(cards);
        boolean accepted=false;
        for(int j=0;j<50000;j++){
          Collections.shuffle(rest,rng);
          var h=BiddingHand.from(rest.subList(0,10));
          var attack=new Bid(16,rival);
          if(new FirstBidPolicy(h).genuine(attack)||ContestedSuitAuction.plausiblePressure(h,new Bid(15,Trump.NO_TRUMP),attack)){
            accepted=true;break;
          }
        }
        if(!accepted)throw new IllegalStateException("No draw "+seed);
        var visible=new ArrayList<Card>(cards);
        visible.addAll(rest.subList(40,43));
        System.out.printf("SCREEN\tCONDITIONAL\t%d\t%d\t%s%n",seed,i,shapes(visible));
      }
    }
  }
}