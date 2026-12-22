package mighty.ai.preparation;

import static mighty.ai.preparation.S06Replay.*;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.CardFriend;
import mighty.game.round.*;
import mighty.model.Card;

/** New hands, uniform legal hidden allocations, fixed preparation. No outcome filtering. */
public final class PersonalIntegration {
  static final List<String> FLAGS = List.of("sideAceReturnRecovery","jokerCoveredSingleton",
      "lowSideReturn","shedOnLowReturn");

  public static void main(String[] args) {
    var rng = new Random(371755L);
    var seen = new HashSet<Set<Card>>();
    var ledger = table(CASH.get("equal"),0);
    System.out.println("hand,seed,on,own,points,chips,history");
    for(int h=0;h<32;h++){
      String m=h%2==0?"D":"H", side=m.equals("D")?"H":"D";
      List<Card> own;
      do {
        int low=2+rng.nextInt(4), mid=6+rng.nextInt(3);
        String honor=List.of("9","10","J","Q").get(rng.nextInt(4));
        String club=h%4<2?"C3":"C"+(5+rng.nextInt(5));
        String spade=h%8<6?"SK":"SQ";
        own=CardParser.parseList("SA "+spade+" S"+(2+rng.nextInt(8))+" "+m+"K "+m+honor
            +" "+m+mid+" "+m+low+" "+side+"A "+club+" JK");
      }while(!seen.add(Set.copyOf(own)) || Set.copyOf(own).equals(Set.copyOf(
          CardParser.parseList("SA SK S9 DK D10 D5 D2 HA C3 JK"))));
      var buried=CardParser.parseList("CQ C4 "+side+ (2+rng.nextInt(7)));
      var plan=new PreparationPlan(N16,buried,new CardFriend(card(m+"A")),
          "NAMED_ACE_SIDE",Optional.of(card(side+"A")),Optional.of((mighty.model.StandardCard)own.get(6))).withExactFriend();
      for(int k=0;k<2;k++){
        long seed=371800L+2*h+k;
        var deal=fresh(own,buried,seed);
        for(String on: List.of("baseline","self","all")){
          var r=RoundState.start(ORDER,new BiddingResult(ME,N16),deal.hands(),buried,bids(false));
          r.takeKitty(ME);
          try(var l=ChipEvaluation.bind(ledger,ME);var draw=ChipEvaluation.withDraw(deal.hands(),buried)){
            PreparedRoundEvaluator.applyPreparation(r,plan);
            while(r.result().isEmpty()){
              boolean enable=on.equals("all") || (on.equals("self") && r.currentSeat().orElseThrow().equals(ME));
              for(var flag:FLAGS){
                String key="mighty.experimental."+flag;
                if(enable) System.clearProperty(key); else System.setProperty(key,"false");
              }
              LIVE.advance(r);
            }
            var end=r.result().orElseThrow();
            var plays=new StringJoiner("/");
            for(var t:r.history()){
              var trick=new StringJoiner(" ");
              for(var p:t.cards())trick.add(p.seat().index()+":"+p.action().card().toCode());
              plays.add(trick.toString());
            }
            System.out.println(h+","+seed+","+on+","+own.toString().replace(",","")+" "+
                buried.toString().replace(",","")+","+end.teamPoints()+","+
                ChipEvaluation.projection(end,false,ME).immediate()+","+plays);
          }
        }
      }
    }
  }
}
