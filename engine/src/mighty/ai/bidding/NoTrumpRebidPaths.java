package mighty.ai.bidding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.ContractChangeRules;
import mighty.game.bidding.PublicBid;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Rank;
import mighty.model.Suit;
import mighty.model.Trump;

/** An opt-in 16NT auction route. Entering the comparison does not commit to taking the bid. */
public final class NoTrumpRebidPaths {
  public static final String PROPERTY = "mighty.experimental.noTrumpRebidPaths";
  static final Bid SIXTEEN = new Bid(16, Trump.NO_TRUMP);

  private NoTrumpRebidPaths() {}

  public static boolean enabled() {
    return Boolean.getBoolean(PROPERTY);
  }

  static boolean eligible(BiddingHand hand) {
    if (!hand.hasMighty(Trump.NO_TRUMP)) return false;
    if (!hand.hasJoker()) return main(hand).isPresent();
    if (java.util.Arrays.stream(Suit.values()).anyMatch(suit -> {
      var holding = hand.ordinaryHolding(suit, Trump.NO_TRUMP);
      return holding.size() >= 3 && holding.contains(Rank.ACE);
    })) return true;
    // A spade conversion moves Mighty to diamonds, turning our spade ace
    // into a normal trump. Do not count both roles under the same contract.
    var spades = hand.ordinaryHolding(Suit.SPADE, Trump.SPADE);
    return hand.hasMighty(Trump.SPADE) && spades.contains(Rank.ACE) && spades.size() >= 3;
  }

  private static Optional<Suit> main(BiddingHand hand) {
    return java.util.Arrays.stream(Suit.values())
        .filter(suit -> {
          var holding = hand.ordinaryHolding(suit, Trump.NO_TRUMP);
          return holding.size() >= 5 && holding.contains(Rank.ACE);
        })
        .max(Comparator.comparingInt((Suit suit) -> hand.ordinaryTopRunLength(suit, Trump.NO_TRUMP))
            .thenComparingInt(suit -> hand.ordinaryHolding(suit, Trump.NO_TRUMP).size()));
  }

  static List<BidOffer> offers(BiddingHand hand, List<BidOffer> legal, List<BidOffer> established) {
    if (!eligible(hand)) return established;
    var options = new java.util.LinkedHashSet<>(established);
    var nt = new BidOffer(SIXTEEN);
    if (legal.contains(nt)) options.add(nt);
    main(hand).map(suit -> new BidOffer(new Bid(17, Trump.valueOf(suit.name()))))
        .filter(legal::contains).ifPresent(options::add);
    return List.copyOf(options);
  }

  public static boolean matchesAward(Bid awarded, Seat self, List<PublicBid> history) {
    if (!SIXTEEN.equals(awarded)) return false;
    int stage = 0;
    for (var entry : history) {
      if (!(entry.action() instanceof BidOffer offer)) continue;
      var bid = offer.bid();
      if (stage == 0 && entry.seat().equals(self) && bid.equals(new Bid(15, Trump.NO_TRUMP))) {
        stage = 1;
      } else if (stage == 1 && !entry.seat().equals(self) && bid.points() == 16
          && bid.trump() != Trump.NO_TRUMP) {
        stage = 2;
      } else if (stage == 2 && entry.seat().equals(self) && bid.equals(SIXTEEN)) {
        return true;
      }
    }
    return false;
  }

  public static Optional<Bid> beforeKitty(List<Card> cards, Bid awarded, Bid current, Seat self,
      List<PublicBid> publicHistory, List<PublicBid> relativeHistory, Optional<Bid> established) {
    if (!enabled() || cards.size() != 10 || !current.equals(awarded)
        || !matchesAward(awarded, self, publicHistory)) return Optional.empty();
    var hand = BiddingHand.from(cards);
    // Include an established conversion, even if it does not match the new
    // entry shapes. The bank is generated from the same ten and auction for
    // every route, not from the round's actual kitty.
    var options = new ArrayList<Bid>();
    options.add(current);
    established.filter(bid -> !current.equals(bid))
        .filter(bid -> ContractChangeRules.canChange(awarded, current, bid, GamePhase.BEFORE_KITTY))
        .ifPresent(options::add);
    if (eligible(hand)) {
      main(hand).map(suit -> new Bid(17, Trump.valueOf(suit.name())))
          .filter(bid -> !options.contains(bid))
          .filter(bid -> ContractChangeRules.canChange(awarded, current, bid, GamePhase.BEFORE_KITTY))
          .ifPresent(options::add);
    }
    if (options.size() == 1) return Optional.of(current);
    return Optional.of(BidExpectedScoreEvaluator.bestRebidConversion(hand, awarded,
        options, relativeHistory));
  }
}
