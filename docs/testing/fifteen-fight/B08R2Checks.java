package mighty.ai.bidding;

import java.util.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.model.*;
import static mighty.ai.bidding.B08R2Pilot.*;

public class B08R2Checks {
  static void check(Trump first, int points, Trump suit, boolean allow, boolean expected){
    var deck=new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck,new Random(19120920L));
    var state=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),me)
        .submit(new PublicBid(me,bid(15,first))).submit(new PublicBid(rival,bid(points,suit)));
    for(int i=2;i<5;i++) state=state.submit(new PublicBid(seats.get(i),BidPass.INSTANCE));
    var view=new BiddingView(me,deck.subList(0,10),40,state);
    var nt=bid(16,Trump.NO_TRUMP);
    var decision=NoTrumpRebidRevised.priorityResponse(view,state.highestBid().orElseThrow(),
        allow?List.of(nt):List.of());
    if(!decision.equals(expected?Optional.of(nt):Optional.empty()))throw new AssertionError(decision);
  }
  public static void main(String[] args) throws Exception {
    String key=NoTrumpRebidRevised.PRIORITY;
    if(!mighty.ai.PersonalStrategyDefaults.enabled(key))throw new AssertionError("expected personal default ON");
    check(Trump.NO_TRUMP,16,Trump.SPADE,true,true);
    System.setProperty(key,"false");
    check(Trump.NO_TRUMP,16,Trump.SPADE,true,false);
    System.setProperty(key,"true");
    check(Trump.NO_TRUMP,16,Trump.SPADE,true,true);
    check(Trump.NO_TRUMP,16,Trump.SPADE,false,false);
    check(Trump.CLUB,16,Trump.SPADE,true,false);
    check(Trump.NO_TRUMP,16,Trump.NO_TRUMP,true,false);
    check(Trump.NO_TRUMP,17,Trump.SPADE,true,false);
    System.clearProperty(key);
    check(Trump.NO_TRUMP,16,Trump.SPADE,true,true);
    System.out.println("8/8");
    if (args.length > 0) checkPersonalDefaults(java.nio.file.Path.of(args[0]));
  }
  static void checkPersonalDefaults(java.nio.file.Path fixture) throws Exception {
    int count=0;
    for (var line : java.nio.file.Files.readAllLines(fixture)) {
      var f=line.split("\t");
      var deck=new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck,new Random(Long.parseLong(f[1])));
      var suit=Arrays.stream(Trump.values()).filter(t->t.name().startsWith(f[7].substring(2)))
          .findFirst().orElseThrow();
      var state=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),me)
          .submit(new PublicBid(me,bid(15,Trump.NO_TRUMP))).submit(new PublicBid(rival,bid(16,suit)));
      for (int i=2;i<5;i++) state=state.submit(new PublicBid(seats.get(i),BidPass.INSTANCE));
      var view=new BiddingView(me,deck.subList(0,10),40,state);
      var diagnostics=new AuctionDiagnostics();
      BiddingAction choice;
      try (var ledger=mighty.game.round.ChipEvaluation.bind(table,me)) {
        choice=new RuleBiddingPolicy(java.time.Duration.ofSeconds(10)).choose(view,diagnostics);
      }
      if(diagnostics.worker!=null) diagnostics.worker.join(2500);
      if(diagnostics.worker!=null && diagnostics.worker.isAlive()) throw new AssertionError("Worker did not stop");
      var expected=switch(f[8]){
        case "PASS" -> BidPass.INSTANCE;
        case "16:NT" -> bid(16,Trump.NO_TRUMP);
        case "17:D" -> bid(17,Trump.DIAMOND);
        default -> throw new AssertionError(line);
      };
      System.out.printf("%s %s %s%n",f[0],choice,diagnostics.stop);
      if(!choice.equals(expected))throw new AssertionError(f[0]+": "+choice+" expected "+expected);
      count++;
    }
    if(count!=16)throw new AssertionError(count);
    System.out.println("16/16 using packaged personal defaults without flags");
  }
}
