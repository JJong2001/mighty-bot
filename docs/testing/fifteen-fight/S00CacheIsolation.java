package mighty.ai.evaluation;

import java.util.*;
import mighty.ai.bidding.D08ResearchFlags;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.model.Trump;
import mighty.model.Suit;

public final class S00CacheIsolation {
  static final List<mighty.model.Card> SEEN=CardParser.parseList("SA SJ DA D8 HK H4 CQ CJ C10 C9 C8 C4 JK");
  static final Bid NT=new Bid(20,Trump.NO_TRUMP);
  static PreparationPlan plan(boolean exact,Suit sign) {
    var p=new PreparationPlan(NT,CardParser.parseList("SJ D8 H4"),new CardFriend(CardParser.parse("CA")),
        "S00",Optional.empty(),Optional.empty(),Optional.ofNullable(sign));
    return exact?p.withExactFriend():p;
  }
  public static void main(String[] args) {
    String[] order=args[0].split(",");
    var evaluator=new PreparedRoundEvaluator();
    var previous=new HashMap<String,List<PreparedRoundEvaluator.Outcome>>();
    for(int i=0;i<order.length;i++){
      boolean on=order[i].equals("1");
      D08ResearchFlags.configure(on);
      for(int variant=0;variant<4;variant++){
        var p=plan(variant==1,variant==2?Suit.CLUB:variant==3?Suit.HEART:null);
        String key=order[i]+":"+variant;
        var result=evaluator.preparedSamples(NT,SEEN,p,List.of(),3,true);
        var repeated=evaluator.preparedSamples(NT,SEEN,p,List.of(),3,true);
        if(result!=repeated)throw new AssertionError("repeat not cached "+key);
        if(previous.containsKey(key)&&previous.get(key)!=result)throw new AssertionError("sequence returned other profile "+key);
        if(previous.entrySet().stream().anyMatch(e->!e.getKey().equals(key)&&e.getValue()==result))
          throw new AssertionError("shared cache across strategy/entry plan "+key);
        previous.put(key,result);
        System.out.printf("CACHE\t%s\t%d\t%s\t%s\t%s%n",args[0],i,order[i],variant,result);
      }
    }
  }
}
