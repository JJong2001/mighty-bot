package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.observation.BiddingView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NamedKingCounterOfferTest {
  private static final Seat OPP = new Seat(0);
  private static final Seat SELF = new Seat(1);
  private static final List<Seat> SEATS =
      java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final String J_HIGH = "HJ H10 H8 H5 SA JK DA D5 C8 S7";
  private static final String SMALL = "C2 C3 C4 C5 SA JK HA H6 D8 S7";

  @Test void firstSuitSixteenCanBeAnsweredWithEitherQualifiedFourCardShape() {
    assertEquals(new Bid(17,Trump.HEART), candidate(J_HIGH, new Bid(16,Trump.DIAMOND)).orElseThrow().bid());
    assertEquals(new Bid(17,Trump.CLUB), candidate(SMALL, new Bid(16,Trump.DIAMOND)).orElseThrow().bid());
  }

  @Test void noNewCandidateWithoutControlsOrSideEntryAndNoNtCounter() {
    assertTrue(candidate(J_HIGH.replace("JK","C7"), new Bid(16,Trump.DIAMOND)).isEmpty());
    assertTrue(candidate(J_HIGH.replace("DA","D8"), new Bid(16,Trump.DIAMOND)).isEmpty());
    assertTrue(candidate(J_HIGH.replace("H5","C2"), new Bid(16,Trump.DIAMOND)).isEmpty());
    assertTrue(candidate(J_HIGH, new Bid(16,Trump.NO_TRUMP)).isEmpty());
    assertTrue(candidate(J_HIGH, new Bid(15,Trump.DIAMOND)).isEmpty());
  }

  @Test void doesNotDuplicateAnExistingGenuineOffer() {
    var top = new Bid(16,Trump.DIAMOND);
    var view = view(J_HIGH,top);
    assertTrue(RuleBiddingPolicy.namedKingCounterOffer(view, view.bidding().highestBid().orElseThrow(),
        legal(view), List.of(new BidOffer(new Bid(17,Trump.HEART)))).isEmpty());
  }

  private static java.util.Optional<BidOffer> candidate(String cards, Bid top) {
    var view = view(cards,top);
    return RuleBiddingPolicy.namedKingCounterOffer(view,view.bidding().highestBid().orElseThrow(),
        legal(view),List.of());
  }

  private static BiddingView view(String cards, Bid top) {
    var b = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS), OPP)
        .submit(new PublicBid(OPP,new BidOffer(top)));
    return new BiddingView(SELF,CardParser.parseList(cards),40,b);
  }

  private static List<BidOffer> legal(BiddingView view) {
    return LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
        .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
  }
}