package mighty.ai.bidding;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ContextualAuctionEvidenceTest {
  private static final Seat SELF = new Seat(0);
  private static final Seat RIVAL = new Seat(1);
  private static final PublicBid OPEN = bid(SELF, 15, Trump.HEART);
  private static final PublicBid RAISE = bid(RIVAL, 16, Trump.HEART);
  private static PublicBid bid(Seat seat, int points, Trump trump) {
    return new PublicBid(seat, new BidOffer(new Bid(points, trump)));
  }

  @Test void sameSuitPressureIsNotASuitSwitchOrARaiseOverOneself() {
    assertTrue(AuctionDealWeights.sameSuitChallenge(OPEN, RAISE));
    assertFalse(AuctionDealWeights.sameSuitChallenge(null, RAISE));
    assertFalse(AuctionDealWeights.sameSuitChallenge(bid(RIVAL, 15, Trump.HEART), RAISE));
    var different = bid(RIVAL, 16, Trump.CLUB);
    assertFalse(AuctionDealWeights.sameSuitChallenge(OPEN, different));
    assertTrue(AuctionDealWeights.suitedChallenge(OPEN, different));
  }

  @Test void sameSuitPressureFavorsAPlayableLineWithoutMakingJokerOrMightyCertain() {
    var hand = BiddingHand.from(CardParser.parseList("HQ HJ H10 H8 H7 DA D7 S6 C2 C3"));
    var shortHand = BiddingHand.from(CardParser.parseList("HQ H8 H7 D2 D4 D7 S6 C2 C3 C9"));
    var offer = ((BidOffer)RAISE.action()).bid();
    assertTrue(AuctionDealWeights.contestedSuitControl(hand, offer));
    assertFalse(AuctionDealWeights.contestedSuitControl(shortHand, offer));
    var strong = AuctionDealWeights.competitiveAcceptance(hand, offer, true);
    var weak = AuctionDealWeights.competitiveAcceptance(shortHand, offer, true);
    assertTrue(strong > weak && weak > 0);
    assertFalse(hand.hasJoker());
    assertFalse(hand.hasMighty(Trump.HEART));
  }

  @Test void repeatingAnOpponentOfferDoesNotMultiplyTheLastSignal() {
    var holdings = Map.of(RIVAL, CardParser.parseList("HQ HJ H10 H8 H7 DA D7 S6 C2 C3"));
    var plain = AuctionDealWeights.hybridFrom(List.of(OPEN, RAISE), SELF);
    var earlier = bid(RIVAL, 14, Trump.HEART);
    var repeated = AuctionDealWeights.hybridFrom(List.of(earlier, OPEN, RAISE), SELF);
    assertEquals(plain.weight(holdings), repeated.weight(holdings), 1e-12);
  }

  @Test void knownMightyIsSuitSpecificAndNeverInsertedInOpponentsSample() {
    var own = CardParser.parseList("SA SK S5 S3 D10 HA HK H3 H2 CK");
    var hand = BiddingHand.from(own);
    for(var suit:List.of(Trump.HEART,Trump.CLUB,Trump.DIAMOND)) assertTrue(hand.hasMighty(suit));
    assertFalse(hand.hasMighty(Trump.SPADE));
    var unknown = DeckFactory.create().stream().filter(c->!own.contains(c)).toList();
    assertFalse(unknown.contains(mighty.game.rule.Rules.mighty(Trump.HEART)));
    assertTrue(unknown.contains(mighty.game.rule.Rules.mighty(Trump.SPADE)));
  }
}
