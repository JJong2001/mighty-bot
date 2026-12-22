package mighty.ai.preparation;

import static mighty.ai.preparation.S06Replay.*;
import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.CardFriend;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;

/** Conditional experiment. Reimpose only the public first five tricks;
 * shuffling uses the known deal in the harness, never in the policies. */
public final class LowReturnReplay {
  static final String[] PLAYED = {"HA D2 SA DK C3","H6 D3 DQ S7 C6","H10 DJ D7 D9 C2",
      "H3 D6 D8 H8 C8","H9 DA D4 C10 CJ"};
  static final String[] KEPT = {"SK S9 D10 D5 JK","HK CK S5 S10 SQ","CA C7 HQ S6 C5",
      "S4 SJ S8 S2 C9","H4 H7 HJ H5 S3"};

  public static void main(String[] args) {
    var ledger=table(CASH.get("equal"),0);
    var burial=CardParser.parseList("C4 CQ H2");
    var plan=new PreparationPlan(N16,burial,new CardFriend(card("DA")),
        "NAMED_ACE_SIDE",Optional.of(card("HA")),Optional.of(card("D2"))).withExactFriend();
    System.out.println("seed,fixedDeclarer,low,shed,lead,reply,points,chips");
    for(boolean fixed:List.of(true,false)) for(int i=0;i<Integer.parseInt(args[0]);i++) {
      var pool=new ArrayList<Card>();
      for(int s=fixed?1:0;s<4;s++) pool.addAll(CardParser.parseList(KEPT[s]));
      long seed=(fixed?368000L:369000L)+i;
      // Seats 1 and 3 publicly showed out of diamonds on trick four.
      var random=new Random(seed);
      do {
        Collections.shuffle(pool,random);
      } while (!fixed && java.util.stream.Stream.concat(pool.subList(0,5).stream(),
          pool.subList(10,15).stream()).anyMatch(c -> c instanceof mighty.model.StandardCard s
              && s.suit()==mighty.model.Suit.DIAMOND));
      var hands=new LinkedHashMap<mighty.game.Seat,List<Card>>();
      for(int s=0;s<5;s++){
        var hand=new ArrayList<>(CardParser.parseList(PLAYED[s]));
        if(s==4 || (s==0 && fixed)) hand.addAll(CardParser.parseList(KEPT[s]));
        else for(int k=0;k<5;k++) hand.add(pool.remove(pool.size()-1));
        hands.put(SEATS.get(s),List.copyOf(hand));
      }
      for(boolean low:List.of(false,true)) for(boolean shed:List.of(false,true)){
        System.setProperty("mighty.experimental.lowSideReturn",""+low);
        System.setProperty("mighty.experimental.shedOnLowReturn",""+shed);
        var r=RoundState.start(ORDER,new BiddingResult(ME,N16),hands,burial,bids(true));
        r.takeKitty(ME);
        try(var l=ChipEvaluation.bind(ledger,ME);var draw=ChipEvaluation.withDraw(hands,burial)){
          PreparedRoundEvaluator.applyPreparation(r,plan);
          while(r.history().size()<5){
            var self=r.currentView().self();
            var c=PLAYED[self.index()].split(" ")[r.history().size()];
            r.play(new PublicPlay(self,new StandardPlay(card(c),false)));
          }
          LIVE.playToEnd(r);
          var six=r.history().get(5).cards();
          var end=r.result().orElseThrow();
          System.out.println(seed+","+fixed+","+low+","+shed+","+six.get(0).action().card().toCode()
              +","+six.get(1).action().card().toCode()+","+end.teamPoints()+","
              +ChipEvaluation.projection(end,false,ME).immediate());
        }
      }
    }
  }
}
