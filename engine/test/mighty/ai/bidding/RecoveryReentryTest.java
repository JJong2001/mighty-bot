package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.observation.BiddingView;
import mighty.game.round.RoundResult;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class RecoveryReentryTest {
  private static final List<Seat> SEATS = IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final Seat SELF = SEATS.get(0);
  private static final String TOSS = "SA JK CA CK CQ CJ C10 H2 D7 D8";
  private static final String SHED = "SA CA CK CQ CJ H2 DA DK D4 S7";
  private static final BidOffer P17NT = new BidOffer(new Bid(17,Trump.NO_TRUMP));
  private static final BidOffer P17C = new BidOffer(new Bid(17,Trump.CLUB));

  @Test void reentryOnlyOffersSameHeightNtAndOneStepGenuineSuit() {
    for(var hand : List.of(TOSS,SHED)) {
      var v = reentry(hand, new Bid(15,Trump.CLUB), new Bid(16,Trump.DIAMOND));
      var offers = candidates(v);
      assertTrue(offers.contains(new BidOffer(new Bid(16,Trump.NO_TRUMP))));
      assertTrue(offers.stream().filter(o -> o.bid().trump() != Trump.NO_TRUMP)
          .allMatch(o -> o.bid().points() == 17));
    }
    var high = reentry(TOSS, new Bid(15,Trump.CLUB), new Bid(17,Trump.DIAMOND));
    assertTrue(candidates(high).contains(P17NT));
    assertTrue(candidates(high).stream().noneMatch(o -> o.bid().points() > 18));
  }

  @Test void doesNotKeepChasingOrTurnAnUnprovenPreviousBidIntoAnNtAggression() {
    var award = new Bid(15,Trump.CLUB);
    assertTrue(candidates(reentry(TOSS, award, new Bid(16,Trump.NO_TRUMP))).isEmpty());
    assertTrue(candidates(reentry(TOSS, award, new Bid(18,Trump.DIAMOND))).isEmpty());
    assertTrue(candidates(reentry(TOSS, new Bid(15,Trump.NO_TRUMP), new Bid(16,Trump.DIAMOND))).isEmpty());
    assertTrue(candidates(reentry(TOSS, new Bid(15,Trump.SPADE), new Bid(16,Trump.DIAMOND))).isEmpty());
    assertTrue(candidates(reentry("SA JK C2 C3 C4 C5 HA H6 D8 S7",
        award, new Bid(16,Trump.DIAMOND))).isEmpty());
    var repeated = reentry(TOSS, award, new Bid(16,Trump.DIAMOND)).bidding();
    repeated = repeated.submit(new PublicBid(SELF,new BidOffer(new Bid(16,Trump.NO_TRUMP))))
        .submit(new PublicBid(SEATS.get(1),new BidOffer(new Bid(17,Trump.DIAMOND))));
    assertTrue(candidates(new BiddingView(SELF,CardParser.parseList(TOSS),40,repeated)).isEmpty());
  }

  @Test void requiresCompletePairEvidenceAndNtMustOutearnTheBestCredibleSuit() {
    var thin = totals(new double[]{0,0,0,0,0}, new double[]{8,8,8,8,8},
        new double[]{20,20,20,20,20});
    assertEquals(BidPass.INSTANCE, ContestedSuitAuction.confirmedRecoveryReentry(thin));
    var safer = totals(new double[6], new double[]{8,8,8,8,8,8},
        new double[]{20,20,20,6,6,6});
    assertEquals(P17C, ContestedSuitAuction.confirmedRecoveryReentry(safer));
    var gain = totals(new double[6], new double[]{8,8,8,8,8,8},
        new double[]{18,18,18,18,18,18});
    assertEquals(P17NT, ContestedSuitAuction.confirmedRecoveryReentry(gain));
  }

  private static Map<BiddingAction,ContestedSuitAuction.Estimate> totals(double[] pass, double[] suit, double[] nt) {
    var map = new LinkedHashMap<BiddingAction,ContestedSuitAuction.Estimate>();
    var result = new RoundResult(SELF,P17NT.bid(),java.util.Optional.of(SEATS.get(1)),
        Map.of(SELF,12,SEATS.get(1),6,SEATS.get(2),1,SEATS.get(3),1,SEATS.get(4),0),0);
    for (var action : List.of(BidPass.INSTANCE,P17C,P17NT)) {
      var estimate = new ContestedSuitAuction.Estimate();
      var series = action == BidPass.INSTANCE ? pass : action.equals(P17C) ? suit : nt;
      for (var chips : series) estimate.add(result,chips,false);
      map.put(action,estimate);
    }
    return map;
  }

  private static List<BidOffer> candidates(BiddingView v) {
    return RuleBiddingPolicy.recoveryReentryOffers(v,LegalBiddingActions.bidAndPassActions(v.bidding())
        .stream().filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList());
  }

  private static BiddingView reentry(String hand,Bid own,Bid rival) {
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),SELF)
        .submit(new PublicBid(SELF,new BidOffer(own)))
        .submit(new PublicBid(SEATS.get(1),new BidOffer(rival)));
    for(int i=2;i<5;i++) state=state.submit(new PublicBid(SEATS.get(i),BidPass.INSTANCE));
    return new BiddingView(SELF,CardParser.parseList(hand),40,state);
  }
}
