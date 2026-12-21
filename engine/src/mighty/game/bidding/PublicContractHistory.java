package mighty.game.bidding;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import mighty.game.Seat;
import mighty.model.Suit;
import mighty.model.Trump;

/** 공개 공약에서 기루 선언을 최근 순서로 읽습니다. */
public final class PublicContractHistory {

  private PublicContractHistory() {}

  public static Optional<Suit> latestSuit(List<Bid> history) {
    for (int index = history.size() - 1; index >= 0; index--) {
      var suit = suitOf(history.get(index).trump());
      if (suit.isPresent()) {
        return suit;
      }
    }
    return Optional.empty();
  }

  public static List<Suit> suitsMostRecentFirst(List<Bid> history) {
    var suits = new LinkedHashSet<Suit>();
    for (int index = history.size() - 1; index >= 0; index--) {
      suitOf(history.get(index).trump()).ifPresent(suits::add);
    }
    return List.copyOf(suits);
  }

  /** 풀노 직전 18·20에서 함께 선언한 문양을 우선하고, 마지막 풀 문양을 예비로 둡니다. */
  public static List<Suit> fullNoTrumpReturns(List<Bid> history) {
    var primary = Optional.<Suit>empty();
    var last = Optional.<Suit>empty();
    var atEighteen = new LinkedHashSet<Suit>();
    for (var bid : history) {
      var suit = suitOf(bid.trump());
      if (bid.points() == 18) {
        suit.ifPresent(atEighteen::add);
      } else if (bid.points() == Bid.MAX_POINTS && suit.isPresent()) {
        last = suit;
        if (atEighteen.contains(suit.orElseThrow())) {
          primary = suit;
        }
      }
    }
    var requested = new LinkedHashSet<Suit>();
    primary.ifPresent(requested::add);
    last.ifPresent(requested::add);
    return List.copyOf(requested);
  }

  /**
   * A suited full bid that actually ended the public auction is different from a later
   * suited revision. If the auction is unavailable or inconsistent, do not guess.
   */
  public static Optional<Suit> awardedFullNoTrumpSuit(
      List<Bid> history, List<PublicBid> auction, Seat declarer) {
    if (history.size() < 2
        || !history.get(history.size() - 1).equals(new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP))) {
      return Optional.empty();
    }
    for (int i = auction.size() - 1; i >= 0; i--) {
      var publicBid = auction.get(i);
      if (!(publicBid.action() instanceof BidOffer offer)) continue;
      return publicBid.seat().equals(declarer)
              && offer.bid().points() == Bid.MAX_POINTS
              && offer.bid().equals(history.get(0))
          ? suitOf(offer.bid().trump()) : Optional.empty();
    }
    return Optional.empty();
  }

  /**
   * At full no-trump, explicit full-suit declarations are ordered requests.
   * Repeating a suit emphasizes the request without moving it. Earlier lower
   * bids and unrelated histories are not explicit full-suit declarations.
   */
  public static List<Suit> explicitFullNoTrumpReturns(List<Bid> history) {
    if (history.isEmpty()
        || !history.get(history.size() - 1).equals(new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP))) {
      return List.of();
    }
    var requested = new LinkedHashSet<Suit>();
    for (var bid : history) {
      if (bid.points() == Bid.MAX_POINTS) suitOf(bid.trump()).ifPresent(requested::add);
    }
    return List.copyOf(requested);
  }

  public static Optional<Suit> suitOf(Trump trump) {
    return Arrays.stream(Suit.values()).filter(trump::matches).findFirst();
  }
}
