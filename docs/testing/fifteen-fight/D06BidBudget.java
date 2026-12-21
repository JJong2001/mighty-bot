package mighty.ai.bidding;

import java.util.*;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.observation.BiddingView;
import mighty.game.round.ChipEvaluation;
import mighty.model.Trump;

/** Short D06 live-clock auction control, no downstream deals or strategy changes. */
public final class D06BidBudget {
  private static final List<Seat> SEATS = List.of(new Seat(0),new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  private static final Seat ME = SEATS.get(0);
  private static final ChipEvaluation.Table LEDGER = new ChipEvaluation.Table(SEATS,
      Map.of(ME,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);

  public static void main(String[] args) throws InterruptedException {
    String[] cases = {"19101360:SPADE","19135779:CLUB","19409727:HEART","19414277:DIAMOND"};
    System.out.println("seed\topponent\td06\taction\twall_ms\tstop\tchoice\tbase_pairs\textra_pairs");
    for (int i = 0; i < cases.length; i++) {
      var scenario = cases[i].split(":");
      var deck = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck,new Random(Long.parseLong(scenario[0])));
      var rival = Trump.valueOf(scenario[1]);
      var auction = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),ME)
          .submit(new PublicBid(ME,new BidOffer(new Bid(15,Trump.NO_TRUMP))))
          .submit(new PublicBid(SEATS.get(1),new BidOffer(new Bid(16,rival))));
      for(int s=2;s<5;s++) auction=auction.submit(new PublicBid(SEATS.get(s),BidPass.INSTANCE));
      var view = new BiddingView(ME,List.copyOf(deck.subList(0,10)),40,auction);
      for (int arm = 0; arm < 2; arm++) {
        boolean d06 = (i+arm)%2!=0;
        System.setProperty(mighty.ai.preparation.PreparationPlanner.FRIEND_ENTRY_PLANNING,Boolean.toString(d06));
        var diagnostic = new AuctionDiagnostics();
        try (var ledger=ChipEvaluation.bind(LEDGER,ME)) {
          long start=System.nanoTime();
          var move=new RuleBiddingPolicy(java.time.Duration.ofSeconds(10)).choose(view,diagnostic);
          double ms=(System.nanoTime()-start)/1e6;
          if(diagnostic.worker!=null) {
            diagnostic.worker.join(2_000);
            if(diagnostic.worker.isAlive())throw new IllegalStateException("bidding worker still active");
          }
          System.out.printf(Locale.ROOT,"%s\t%s\t%b\t%s\t%.3f\t%s\t%s\t%d\t%d%n",
              scenario[0],rival,d06,move instanceof BidOffer b?b.bid().toString():"PASS",ms,
              diagnostic.stop,diagnostic.choice,
              diagnostic.counts.get(AuctionDiagnostics.Counter.BASE_PAIRS.ordinal()),
              diagnostic.counts.get(AuctionDiagnostics.Counter.EXTRA_PAIRS.ordinal()));
        }
      }
    }
  }
}