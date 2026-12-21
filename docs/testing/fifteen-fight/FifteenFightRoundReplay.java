package mighty.ai.bidding;
import java.util.*;
import java.util.stream.IntStream;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.*;
import mighty.model.*;

public final class FifteenFightRoundReplay {
  static final List<Seat> SEATS = IntStream.range(0,5).mapToObj(Seat::new).toList();
  static final Seat SELF = SEATS.get(0), RIVAL = SEATS.get(1);
  static final DealParticipants TABLE = new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS);
  static final PlayOrder ORDER = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final ChipEvaluation.Table LEDGER = new ChipEvaluation.Table(SEATS,Map.of(SELF,40,RIVAL,40,
      SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  static final List<Card> HAND = CardParser.parseList("S7 S8 HA HK HQ H10 H9 H7 C4 JK");
  static final List<Card> EXACT_KITTY = CardParser.parseList("SJ H6 SQ");
  static final Bid FIRST = new Bid(15,Trump.NO_TRUMP), THREAT = new Bid(16,Trump.DIAMOND);
  static final List<Bid> AWARDS = List.of(THREAT,new Bid(16,Trump.NO_TRUMP),new Bid(17,Trump.HEART));

  public static void main(String[] args) {
    int first=Integer.parseInt(args[0]), n=Integer.parseInt(args[1]);
    boolean fixedKitty=Boolean.parseBoolean(args[2]);
    boolean forceRevision=args.length>3 && Boolean.parseBoolean(args[3]);
    Random rng=new Random((fixedKitty?710036L:981558739L)+first);
    System.out.println("deal\tarm\tkitty\tnominal\tactual\tdeclarer\tfriend\tbeforeKitty\tfinal\tpoints\tmade\tbackrun\tframe\tms");
    for(int i=0;i<n;i++) {
      var pool=new ArrayList<>(DeckFactory.create());
      pool.removeAll(HAND);
      if(fixedKitty) pool.removeAll(EXACT_KITTY);
      int tries=0;
      do {
        if(++tries>100000) throw new IllegalStateException("No credible 16 diamonds");
        Collections.shuffle(pool,rng);
      } while(!new FirstBidPolicy(BiddingHand.from(pool.subList(0,10))).genuine(THREAT));
      var hands=new LinkedHashMap<Seat,List<Card>>();
      hands.put(SELF,HAND);
      for(int j=1;j<5;j++) hands.put(SEATS.get(j),List.copyOf(pool.subList((j-1)*10,j*10)));
      var kitty=fixedKitty ? EXACT_KITTY : List.copyOf(pool.subList(40,43));
      if (args.length > 4) {
        var deck = new ArrayList<>(DeckFactory.create());
        Collections.shuffle(deck, new Random(Long.parseLong(args[4]) + i));
        for (int seat=0; seat<5; seat++) hands.put(SEATS.get(seat), List.copyOf(deck.subList(10*seat,10*seat+10)));
        kitty=List.copyOf(deck.subList(50,53));
        if (!new HashSet<>(hands.get(SELF)).equals(new HashSet<>(HAND)) || !kitty.equals(EXACT_KITTY))
          throw new IllegalStateException("Archived seed does not match the recorded initial hand and kitty");
      }
      for(var bid:forceRevision ? List.of(AWARDS.get(1)) : AWARDS) {
        var state=BiddingState.start(TABLE,SELF)
          .submit(new PublicBid(SELF,new BidOffer(FIRST)))
          .submit(new PublicBid(RIVAL,new BidOffer(THREAT)));
        for(int j=2;j<5;j++) state=state.submit(new PublicBid(SEATS.get(j),BidPass.INSTANCE));
        if (bid.equals(THREAT)) state=state.submit(new PublicBid(SELF,BidPass.INSTANCE));
        else state=state.submit(new PublicBid(SELF,new BidOffer(bid))).submit(new PublicBid(RIVAL,BidPass.INSTANCE));
        var award=(BiddingResult)state.result().orElseThrow();
        long start=System.nanoTime();
        var round=RoundState.start(ORDER,award,hands,kitty,state.history());
        try(var ignored=ChipEvaluation.bind(LEDGER,award.declarer())) {
          var service=RoundService.strategic();
          if (forceRevision) {
            round.reviseContract(SELF, AWARDS.get(2));
            round.takeKitty(SELF);
          } else service.advance(round);
          Bid before=round.contract();
          var result=service.playToEnd(round);
          var settle=ChipEvaluation.projection(result,round.friendSelection().orElseThrow()==SpecialFriend.NONE,SELF);
          var firstTrick=round.history().isEmpty()?"-":round.history().get(0).toString();
          System.out.printf(Locale.ROOT,"%d\t%s\t%s\t%d\t%d\t%d\t%d\t%s\t%s\t%d\t%b\t%b\t%s\t%.1f%n",
              first+i,bid,kitty,settle.nominal(),settle.immediate(),result.declarer().index(),
              result.friend().map(Seat::index).orElse(-1),before,result.contract(),result.teamPoints(),
              result.succeeded(),result.teamPoints()<=result.contract().points()-10,firstTrick,
              (System.nanoTime()-start)/1e6);
        }
      }
    }
  }
}
