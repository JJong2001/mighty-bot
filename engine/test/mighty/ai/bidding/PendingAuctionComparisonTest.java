package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlanner;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.BiddingView;
import mighty.game.round.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

/** Compares archived bid alternatives on the same board, not on separate random deals. */
class PendingAuctionComparisonTest {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final Map<Seat,Integer> CHIPS = new LinkedHashMap<>();
  static { SEATS.forEach(seat -> CHIPS.put(seat,40)); }
  private static final Bid CLUB15 = new Bid(15, Trump.CLUB);
  private static final Bid NO15 = new Bid(15, Trump.NO_TRUMP);
  private static final Bid HEART15 = new Bid(15, Trump.HEART);
  private static final int SAMPLES = 16;

  @Test
  void comparesOpeningAndBeforeKittyStagesWithoutTreatingThemAsTheSameBid() {
    compare(13,"SQ S3 HJ H10 H9 CA CK CJ C2 JK",null, new BidOffer(NO15), new BidOffer(CLUB15),false);
    compare(16,"SK S3 HJ H10 H9 CA CK CJ C2 JK",null, new BidOffer(NO15), new BidOffer(CLUB15),false);
    compare(18,"S4 SK D10 C5 H2 H3 H5 H7 H9 HK",null, new BidOffer(new Bid(16,Trump.HEART)),new BidOffer(HEART15),false);
    compare(11,"SA SJ S8 S3 DJ D5 D4 D2 H10 C4",null, new BidOffer(new Bid(15,Trump.DIAMOND)),
        new BidOffer(new Bid(15,Trump.SPADE)),false);
    compare(106,"SK S3 HJ H10 H9 CA CK CJ C2 JK",null,new BidOffer(NO15),
        new BidOffer(new Bid(16,Trump.CLUB)),true);
  }

  @Test
  void comparesSameSuitRaisesWithPassAfterAStandingBid() {
    var diamonds15 = new Bid(15, Trump.DIAMOND);
    var diamonds16 = new BidOffer(new Bid(16, Trump.DIAMOND));
    compare(4,"SK S9 S5 DK DJ D7 D2 CA CQ CJ",diamonds15,diamonds16,BidPass.INSTANCE,false);
    compare(5,"D9 D8 D3 D2 HA HK H3 C9 C6 JK",diamonds15,diamonds16,BidPass.INSTANCE,false);
    compare(6,"SA SJ S8 S3 DJ D5 D4 D2 H10 C4",diamonds15,diamonds16,BidPass.INSTANCE,false);
    compare(7,"SA S10 S7 S4 DQ DJ D9 H8 C6 C3",new Bid(15,Trump.SPADE),
        new BidOffer(new Bid(16,Trump.SPADE)),BidPass.INSTANCE,false);
    compare(9,"SA S10 S9 S6 D3 H2 CJ C8 C4 C2",new Bid(13,Trump.DIAMOND),
        new BidOffer(CLUB15),BidPass.INSTANCE,false);
  }


  @Test
  void comparesPassAndRaisesAgainstAStandingBidderWithAQualifyingHand() {
    var d15 = new Bid(15, Trump.DIAMOND);
    var d16 = new BidOffer(new Bid(16, Trump.DIAMOND));
    compare(4,"SK S9 S5 DK DJ D7 D2 CA CQ CJ",d15,d16,BidPass.INSTANCE,false,true);
    compare(5,"D9 D8 D3 D2 HA HK H3 C9 C6 JK",d15,d16,BidPass.INSTANCE,false,true);
    compare(6,"SA SJ S8 S3 DJ D5 D4 D2 H10 C4",d15,d16,BidPass.INSTANCE,false,true);
    compare(7,"SA S10 S7 S4 DQ DJ D9 H8 C6 C3",new Bid(15,Trump.SPADE),
        new BidOffer(new Bid(16,Trump.SPADE)),BidPass.INSTANCE,false,true);
    compare(9,"SA S10 S9 S6 D3 H2 CJ C8 C4 C2",new Bid(13,Trump.DIAMOND),
        new BidOffer(CLUB15),BidPass.INSTANCE,false,true);
  }

  @Test
  void comparesTheUnresolvedNoTrumpCompetitionAndOpeningChoices() {
    var s15 = new BidOffer(new Bid(15, Trump.SPADE));
    var nt15 = new BidOffer(NO15);
    compare(14,"SA SK SJ S3 CA CK C7 HA H3 JK",null,nt15,s15,false);
    compare(15,"SA SK SJ S3 DA DK D7 HA H3 JK",null,nt15,s15,false);
    compare(20,"SA SK S5 S3 D10 HA HK H3 H2 CK",CLUB15,new BidOffer(new Bid(16,Trump.NO_TRUMP)),BidPass.INSTANCE,false,true);
    compare(22,"JK SK S5 S3 D10 HA HK HQ H2 CK",new Bid(17,Trump.CLUB),
        new BidOffer(new Bid(18,Trump.NO_TRUMP)),new BidOffer(new Bid(18,Trump.HEART)),false,true);
  }

  @Test
  void comparesHigherStandingAndIndependentOpeningCases() {
    var nt15 = new BidOffer(NO15);
    var s15 = new BidOffer(new Bid(15, Trump.SPADE));
    compare(23,"JK SK S5 S3 D10 HA HK HQ H2 CK",new Bid(18,Trump.CLUB),BidPass.INSTANCE,
        new BidOffer(new Bid(18,Trump.NO_TRUMP)),false,true);
    compare(24,"SA SK S5 S3 D10 HA HK HQ H2 JK",CLUB15,new BidOffer(new Bid(16,Trump.HEART)),nt15,false,true);
    compare(27,"S2 SQ SK SA CA C7 H4 H10 HQ JK",null,new BidOffer(new Bid(16,Trump.NO_TRUMP)),s15,false);
    compare(28,"S8 SJ SA D3 D10 DA C8 CK CA JK",null,new BidOffer(new Bid(13,Trump.SPADE)),nt15,false);
    compare(30,"S2 SJ SA DJ DQ DK DA CA CQ H10",null,new BidOffer(new Bid(16,Trump.NO_TRUMP)),
        new BidOffer(new Bid(15,Trump.DIAMOND)),false);
  }

  private record Deal(Map<Seat,List<Card>> hands,List<Card> kitty) {}
  private record Paid(int chips,boolean declares,boolean achieved) {}

  private static void compare(int id,String cards,Bid standing,BiddingAction left,BiddingAction right,boolean fixedAward) {
    compare(id,cards,standing,left,right,fixedAward,false);
  }

  private static void compare(int id,String cards,Bid standing,BiddingAction left,BiddingAction right,
      boolean fixedAward, boolean qualifyRival) {
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS),SEATS.get(0));
    if (standing != null) state = state.submit(new PublicBid(SEATS.get(0),new BidOffer(standing)));
    var actor = state.currentSeat().orElseThrow();
    var hand = CardParser.parseList(cards);
    var view = new BiddingView(actor,hand,40,state);
    if (!fixedAward) {
      var legal = LegalBiddingActions.bidAndPassActions(state);
      assertTrue(legal.contains(left));
      assertTrue(legal.contains(right));
    }
    var service = RoundService.strategic();
    int better=0,tie=0,worse=0,delta=0,leftAward=0,rightAward=0,leftWin=0,rightWin=0;
    int sample=0, attempts=0;
    var evaluator=new BiddingHandEvaluator();
    for (;sample<SAMPLES && attempts<8_000;attempts++) {
      Deal deal = deal(actor,hand,(id == 106 ? 16 : id)*10_000L+attempts+(qualifyRival ? 67_400_000L : 0));
      if (qualifyRival && standing.points() > Bid.MIN_POINTS
          && evaluator.assess(BiddingHand.from(deal.hands().get(SEATS.get(0)))).stream()
              .noneMatch(a -> a.trump().equals(standing.trump()) && a.canCompete()
                  && a.ceilingPoints() >= standing.points())) continue;
      sample++;
      var a = run(view,left,deal,service,fixedAward);
      var b = run(view,right,deal,service,fixedAward);
      int change = a.chips()-b.chips();
      if(change>0)better++;else if(change<0)worse++;else tie++;
      delta+=change;
      if(a.declares()){leftAward++;if(a.achieved())leftWin++;}
      if(b.declares()){rightAward++;if(b.achieved())rightWin++;}
    }
        if (sample < SAMPLES) {
      System.out.printf("BID_INSUFFICIENT row=%d matches=%d attempts=%d target=%d%n",
          id,sample,attempts,SAMPLES);
      return; // Scarce qualified holdings are a sampling limit, not a strategy result.
    }
    System.out.printf("BID_PAIR row=%d qualified=%s attempts=%d left=%s right=%s n=%d better=%d tie=%d worse=%d delta=%d declares=%d/%d ownWins=%d/%d%n",
        id,qualifyRival,attempts,left,right,sample,better,tie,worse,delta,leftAward,rightAward,leftWin,rightWin);
  }

  private static Deal deal(Seat actor,List<Card> hand,long seed) {
    var deck = new ArrayList<>(DeckFactory.create());
    deck.removeAll(hand);
    assertEquals(43,deck.size());
    Collections.shuffle(deck,new Random(seed));
    var hands = new LinkedHashMap<Seat,List<Card>>();
    int offset=0;
    for (var s:SEATS) {
      if(s.equals(actor))hands.put(s,hand);
      else {hands.put(s,List.copyOf(deck.subList(offset,offset+10)));offset+=10;}
    }
    return new Deal(hands,List.copyOf(deck.subList(40,43)));
  }

  private static Paid run(BiddingView view,BiddingAction action,Deal deal,RoundService service,boolean fixedAward) {
    var auction = fixedAward ? AuctionContinuation.allPass(view,new BidOffer(NO15))
        : AuctionContinuation.finish(view,action,deal.hands(),AuctionContinuation.lightPolicy(view.self()));
    var actor = auction.award().declarer();
    var round = RoundState.start(ORDER,auction.award(),deal.hands(),deal.kitty(),auction.bidding().history());
    // As in the engine's quick auction trial, don't start another timed bidding simulator per deal.
    // The actual card-play policy and collected chip settlement are still used end-to-end.
    var offered = auction.award().contract();
    var before = fixedAward ? ((BidOffer) action).bid()
        : PreparationPlanner.beforePublicBid(BiddingHand.from(deal.hands().get(actor)),
            offered, offered, actor, round.publicBids()).orElse(offered);
    if(!before.equals(offered)) round.reviseContract(actor,before);
    round.takeKitty(actor);
    try (var ledger=ChipEvaluation.bind(new ChipEvaluation.Table(SEATS,CHIPS,0),actor);
         var draw=ChipEvaluation.withDraw(deal.hands(),deal.kitty());
         var immediate=ChipEvaluation.roundOnly()) {
      var plan = new PreparationPlanner().chooseSampled(round.discardView(actor),round.contractHistory());
      PreparedRoundEvaluator.applyPreparation(round,plan);
      var result=service.playToEnd(round);
      assertEquals(GamePhase.FINISHED,round.phase());
      var solo=round.friendSelection().orElseThrow()==SpecialFriend.NONE;
      return new Paid(RoundSettlement.settle(result,solo,CHIPS,0,new Random(2026)).net(view.self()),
          actor.equals(view.self()),result.succeeded());
    }
  }
}
