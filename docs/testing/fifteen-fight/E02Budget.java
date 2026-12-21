package mighty.ai.bidding;

import java.time.Duration;
import java.util.*;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.game.round.ChipEvaluation;
import mighty.model.Trump;

/** E02 scope control: 5-seat bidding input never contains the kitty or unseen hands. */
public final class E02Budget {
  public static void main(String[] args) throws InterruptedException {
    List<Seat> seats = java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
    var me=seats.get(0);
    var ledger=new ChipEvaluation.Table(seats,Map.of(seats.get(0),40,seats.get(1),40,seats.get(2),40,seats.get(3),40,seats.get(4),40),0);
    boolean b08 = args.length == 0 || Boolean.parseBoolean(args[0]);
    System.setProperty("mighty.experimental.noTrumpRebidPaths",Boolean.toString(b08));
    String[] cases = args.length>=2 ? args[1].split(",")
        : new String[]{"17501482:DIAMOND","19120920:SPADE","19122250:HEART","19409727:HEART"};
    System.out.println("seed\tstanding\tb08\te02\tchoice\twall_ms\tstop\tbase_pairs\textra_pairs");
    for(int i=0;i<cases.length;i++){
      var x=cases[i].split(":");long seed=Long.parseLong(x[0]);var suit=Trump.valueOf(x[1]);
      var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(seed));
      var state=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),me);
      state=state.submit(new PublicBid(me,new BidOffer(new Bid(15,Trump.NO_TRUMP))))
          .submit(new PublicBid(seats.get(1),new BidOffer(new Bid(16,suit))));
      for(int s=2;s<5;s++)state=state.submit(new PublicBid(seats.get(s),BidPass.INSTANCE));
      var view=new BiddingView(me,deck.subList(0,10),40,state);
      for(int j=0;j<2;j++){
        boolean e02=(j+i)%2!=0;
        System.setProperty("mighty.experimental.jointContractPlanning",Boolean.toString(e02));
        var d=new AuctionDiagnostics();var policy=new RuleBiddingPolicy(Duration.ofSeconds(10));BiddingAction move;
        long start=System.nanoTime();long ms;
        try(var scope=ChipEvaluation.bind(ledger,me)){
          move=policy.choose(view,d);ms=(System.nanoTime()-start)/1_000_000L;
          if(d.worker!=null){d.worker.join(2000L);if(d.worker.isAlive())throw new IllegalStateException("Worker still active");}
        }
        System.out.printf(Locale.ROOT,"%d\t%s\t%b\t%b\t%s\t%d\t%s\t%d\t%d%n",seed,suit,b08,e02,
            move instanceof BidOffer b ? b.bid().toString():"PASS",ms,d.stop,
            d.counts.get(AuctionDiagnostics.Counter.BASE_PAIRS.ordinal()),
            d.counts.get(AuctionDiagnostics.Counter.EXTRA_PAIRS.ordinal()));
      }
    }
  }
}
