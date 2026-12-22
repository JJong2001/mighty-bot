package mighty.ai.preparation;
import java.util.*;
import mighty.ai.evaluation.NoTrumpRebidRisk;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.observation.DiscardView;
import mighty.model.*;
public final class FastFallbackScan {
  static Card c(String s){return CardParser.parse(s);}
  public static void main(String[] args){
    var rng=new Random(306035L);
    System.setProperty(NoTrumpFriendRecovery.OPTION,"true");
    System.setProperty(NoTrumpNamedAceAlternatives.OPTION,"true");
    int risk=0,newarms=0;
    for(int k=0;k<128;k++){
      var nt=new Bid(16+(k%3),Trump.NO_TRUMP);
      var suit=List.of(Suit.CLUB,Suit.DIAMOND,Suit.HEART).get(k%3);
      var ranks=new ArrayList<>(Arrays.asList(Rank.values()));
      int top=List.of(11,12,13,14).get((k/3)%4);
      ranks.removeIf(r->r.value()>=top);Collections.shuffle(ranks,rng);
      var h=new ArrayList<Card>(List.of(c("SA"),Joker.INSTANCE,new StandardCard(suit,Arrays.stream(Rank.values()).filter(r->r.value()==top).findFirst().orElseThrow())));
      for(int i=0;i<4+(k/12)%3;i++)h.add(new StandardCard(suit,ranks.get(i)));
      var pool=new ArrayList<>(DeckFactory.create());pool.removeAll(h);Collections.shuffle(pool,rng);
      while(h.size()<13)h.add(pool.remove(0));
      var v=new DiscardView(new Seat(0),nt,h);
      var ex=new DiscardPlanExplorer();var opts=ex.sampledCandidates(v,nt);
      var base=opts.stream().filter(x->!x.requiresPairedRecovery()&&x.plan().publicReturn().isEmpty()).min(DiscardPlanExplorer.preference(v)).orElse(null);
      if(opts.stream().anyMatch(x->NoTrumpFriendRecovery.isCandidate(x)||NoTrumpNamedAceAlternatives.isCandidate(x)))newarms++;
      if(base==null)continue;
      boolean r=NoTrumpRebidRisk.requiresFastFallback(nt,h,base.plan())||NoTrumpRebidRisk.requiresMidrangeConfirmation(nt,h,base.plan());
      if(r)risk++;
      var selected=ex.sampled(v,opts);
      if(opts.stream().anyMatch(x->x.plan().equals(selected)&&(NoTrumpFriendRecovery.isCandidate(x)||NoTrumpNamedAceAlternatives.isCandidate(x))))
        {System.out.println("HIT "+k+" "+h+" "+nt+" risk="+r+" base="+base+" selected="+selected);return;}
    }
    System.out.println("n=128 risk="+risk+" newarms="+newarms+" no hit");
  }
}
