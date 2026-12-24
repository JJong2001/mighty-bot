package mighty.benchmark;

import static mighty.benchmark.ReturnCallReplay.*;

import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** 풀노 준비 이후의 합성 대국. 주공과 프렌드의 수를 강제하지 않는다. */
public final class LastWaterReplay {
  private LastWaterReplay() {}

  static RoundState start(boolean longClub, boolean signal, boolean king, int seed) {
    var buried = CardParser.parseList("H3 H4 HQ");
    var hands = new LinkedHashMap<Seat, List<Card>>();
    hands.put(me, CardParser.parseList("SA S7 D2 DK C3 C4 CQ CK CA JK"));
    hands.put(seats.get(1), CardParser.parseList("DA " + (king ? "SK" : "S9")
        + " CJ C5 C6 C7 " + (longClub ? "C8" : "H6") + " S2 S3 H2"));
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(buried);
    hands.values().forEach(pool::removeAll);
    Collections.shuffle(pool, new Random(seed));
    for (int i = 2; i < 5; i++) hands.put(seats.get(i), new ArrayList<>());
    // 끌을 먼저 나눠 야당 한 자리에만 몰리지 않게 한다. 자연 분포 표본이 아니다.
    for (var card : List.copyOf(pool)) {
      if (card instanceof StandardCard c && c.suit() == Suit.CLUB) {
        hands.get(seats.get(2 + pool.size() % 3)).add(card);
        pool.remove(card);
      }
    }
    for (int i = 2; i < 5; i++) {
      var hand = hands.get(seats.get(i));
      while (hand.size() < 10) hand.add(pool.remove(0));
    }
    var bid = new Bid(20, signal ? Trump.CLUB : Trump.NO_TRUMP);
    var round = RoundState.start(order, new BiddingResult(me, bid), hands, buried,
        List.of(new PublicBid(me, new BidOffer(bid))));
    round.takeKitty(me);
    if (signal) round.reviseContract(me, new Bid(20, Trump.NO_TRUMP));
    round.discard(me, buried);
    round.chooseFriend(me, new CardFriend(CardParser.parse("DA")));
    return round;
  }

  public static void main(String[] args) {
    int count = Integer.parseInt(args[0]);
    for (int mask = 7; mask >= 0; mask--) {
      for (int seed = 0; seed < count; seed++) {
        var round = start((mask & 4) != 0, (mask & 2) != 0, (mask & 1) != 0, seed);
        var line = new StringJoiner(" ");
        long start = System.nanoTime();
        while (round.result().isEmpty()) {
          var view = round.currentView();
          var action = policy.choose(view);
          line.add(view.self().index() + ":" + action.toString().replace(',', '/'));
          round.play(new PublicPlay(view.self(), action));
        }
        System.out.printf("%d,%d,%d,%d,%s%n", mask, seed,
            round.result().orElseThrow().teamPoints(), System.nanoTime() - start, line);
      }
    }
  }
}
