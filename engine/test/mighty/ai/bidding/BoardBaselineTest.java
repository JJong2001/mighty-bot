package mighty.ai.bidding;

import mighty.game.deal.DeckFactory;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.*;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class BoardBaselineTest {
  private static final Seat SELF = new Seat(0);
  private static final List<Card> HAND = cards("S7 D2 D5 D7 D8 DJ DA C8 HA JK");
  private static final List<Card> KITTY = cards("S2 S3 H2");
  private static final Bid AWARD = new Bid(17, Trump.NO_TRUMP);

  private static List<Card> cards(String codes) {
    return CardParser.parseList(codes);
  }

  private static RoundState round(List<Card> hand, List<Card> kitty, Bid award, int seed) {
    return round(hand, kitty, award, seed, List.of());
  }

  private static RoundState round(
      List<Card> hand, List<Card> kitty, Bid award, int seed, List<PublicBid> auction) {
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(hand);
    pool.removeAll(kitty);
    Collections.shuffle(pool, new Random(seed));
    return PreparedRoundEvaluator.createRound(hand, award, kitty, pool, auction);
  }

  @Test
  void sampledAndLivePreparationUseSamePlayOrderForSameDeal() {
    // The sampled path here intentionally has no prior opponent bid, unlike the live path.
    // This may affect strategy, but it must not change the seating or play order.
    var auction =
        List.of(
            new PublicBid(new Seat(4), new BidOffer(new Bid(16, Trump.HEART))),
            new PublicBid(SELF, new BidOffer(AWARD)));
    var sampled = round(HAND, KITTY, AWARD, 29);
    var before = BidExpectedScoreEvaluator.sampledBeforeKitty(HAND, AWARD);
    var plan = BidExpectedScoreEvaluator.sampledPreparation(sampled, AWARD, before);
    PreparedRoundEvaluator.applyPreparation(sampled, plan);

    var live = round(HAND, KITTY, AWARD, 29, auction);
    var service = RoundService.strategic();
    service.advance(live);
    service.advance(live);
    service.advance(live);
    assertEquals(sampled.currentView().context().playOrder(), live.currentView().context().playOrder());
    assertEquals(SELF, sampled.currentView().self());
    assertEquals(SELF, live.currentView().self());
  }

  @Test
  void hiddenDealCannotChangeDeclarerInference() {
    var first = fixedPlay(HAND, KITTY, AWARD, "SA", 29);
    var second = fixedPlay(HAND, KITTY, AWARD, "SA", 30);
    compareInference(first, second);
  }

  @Test
  void hiddenDiscardCannotChangeFollowingSeatInference() {
    var kept = new ArrayList<>(HAND);
    var buried = new ArrayList<>(KITTY);
    kept.set(0, buried.set(0, kept.get(0)));
    var first = fixedPlay(HAND, KITTY, AWARD, "SA", 29);
    var second = fixedPlay(kept, buried, AWARD, "SA", 29);
    var lead =
        new PublicPlay(
            SELF,
            new mighty.game.action.StandardPlay((StandardCard) CardParser.parse("DA"), false));
    first.play(lead);
    second.play(lead);
    assertEquals(first.currentView().hand(), second.currentView().hand());
    compareInference(first, second);
  }

  private static void compareInference(RoundState first, RoundState second) {
    var a = new PlayFacts(first.currentView());
    var b = new PlayFacts(second.currentView());
    assertEquals(a.behavior().holdingHints(), b.behavior().holdingHints());
    assertEquals(a.joker().relativeWeights(), b.joker().relativeWeights());
    assertEquals(
        new RulePlayPolicy().choose(first.currentView()),
        new RulePlayPolicy().choose(second.currentView()));
    for (Suit suit : Suit.values()) {
      assertEquals(a.declarerSuits().assess(suit), b.declarerSuits().assess(suit));
      for (Seat seat : first.currentView().context().playOrder().seats()) {
        assertEquals(a.locations().countRange(seat, suit), b.locations().countRange(seat, suit));
      }
    }
    for (Card card : DeckFactory.create()) {
      assertEquals(a.locations().possibleHolders(card), b.locations().possibleHolders(card));
      for (Seat seat : first.currentView().context().playOrder().seats()) {
        assertEquals(
            a.locations().behavioralWeight(seat, card), b.locations().behavioralWeight(seat, card));
      }
    }
  }

  private static RoundState fixedPlay(
      List<Card> hand, List<Card> kitty, Bid bid, String friend, int seed) {
    var round = round(hand, kitty, bid, seed);
    round.takeKitty(SELF);
    round.discard(SELF, kitty);
    round.chooseFriend(SELF, new CardFriend(CardParser.parse(friend)));
    return round;
  }
}
