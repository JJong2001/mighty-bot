package mighty.ai.evaluation;

import java.util.*;
import java.util.logging.*;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.friend.*;
import mighty.game.round.ChipEvaluation;
import mighty.model.*;

/** Fixed common-bank parity check. Bind a real ledger and disable only memo lookups in the control. */
public final class E03FixedParity {
  private static final Seat SELF=new Seat(0);
  private static final Bid NT=new Bid(16,Trump.NO_TRUMP);
  private static final List<Card> SEEN=CardParser.parseList("SJ CQ DA JK C9 HK H4 C4 SA C8 C10 D8 CJ");
  private static StandardCard card(String c) {return (StandardCard)CardParser.parse(c);}
  private static final List<PreparationPlan> PLANS=List.of(
      new PreparationPlan(NT,CardParser.parseList("H4 HK SJ"),SpecialFriend.FIRST_TRICK,"first",
          Optional.of(card("C4"))),
      new PreparationPlan(NT,CardParser.parseList("D8 H4 SJ"),new CardFriend(card("CA")),"club",
          Optional.of(card("DA")),Optional.of(card("C4"))),
      new PreparationPlan(NT,CardParser.parseList("D8 HK SJ"),new CardFriend(card("HA")),"heart",
          Optional.of(card("H4"))));
  private static final List<Seat> SEATS=List.of(SELF,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  private static final List<PublicBid> AUCTION=List.of();

  public static void main(String[] args) {
    System.setProperty(PreparationReplayMemo.TRACE_SAMPLES,"true");
    System.clearProperty(PreparationReplayMemo.ORIGINAL_BANK);
    var logger=Logger.getLogger("mighty.ai.contract");
    logger.setLevel(Level.FINE);
    logger.setUseParentHandlers(false);
    var evidence=new ArrayList<String>();
    var counters=new ArrayList<String>();
    var h=new Handler(){
      @Override public void publish(LogRecord r){
        var line=r.getMessage();
        if(line.startsWith("E03 sample") || line.startsWith("E02 screen pairs=")
            || line.startsWith("E02 selected pairs=")) evidence.add(line);
        if(line.startsWith("E03 memo")) counters.add(line);
      }
      @Override public void flush(){}
      @Override public void close(){}
    };
    logger.addHandler(h);
    try(var frame=ChipEvaluation.bind(new ChipEvaluation.Table(SEATS,Map.of(SELF,40,
          SEATS.get(1),5,SEATS.get(2),12,SEATS.get(3),80,SEATS.get(4),63),0),SELF)){
      List<String> reference=null;
      PreparedRoundEvaluator.JointChoice selected=null;
      for(boolean bypass:List.of(true,false)){
        evidence.clear();
        System.setProperty(PreparationReplayMemo.BYPASS,Boolean.toString(bypass));
        long start=System.nanoTime();
        var actual=new PreparedRoundEvaluator(()->0L).chooseJointDiscard(List.of(NT),SEEN,PLANS,PLANS,AUCTION,
            java.util.function.UnaryOperator.identity());
        if(reference==null){reference=List.copyOf(evidence);selected=actual;}
        else if(!reference.equals(evidence)||!selected.equals(actual))
          throw new AssertionError("replay changed paired evidence or final plan");
        System.out.printf(Locale.ROOT,"FIXED\tbypass=%b\tevidence=%d\twinner=%s\tms=%.3f\t%s%n",
            bypass,evidence.size(),actual,(System.nanoTime()-start)/1e6,counters.get(counters.size()-1));
        evidence.stream().filter(l->l.startsWith("E02")).forEach(System.out::println);
      }
    }
  }
}
