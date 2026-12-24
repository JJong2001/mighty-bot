package mighty.ai.play;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class TrumpSignalReplayTest {
  private static StandardCard card(String code) {
    return (StandardCard) CardParser.parse(code);
  }

  private static void play(RoundState round, String code) {
    Action action = code.equals("JK") ? new JokerFollow() : new StandardPlay(card(code), false);
    round.play(new PublicPlay(round.currentView().self(), action));
  }

  // 제보한 공개 수순. 바닥과 주공의 마지막 두 장은 재현용 가정이다.
  private static RoundState replay() {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var bid = new Bid(15, Trump.DIAMOND);
    var declarer = seats.get(0);
    var hands = new LinkedHashMap<Seat, List<Card>>();
    var auction = new ArrayList<PublicBid>();
    var codes = List.of(
        "S3 JK D3 C9 H3 S2 D4 D9 D7 DT",
        "SQ DJ DQ C4 H4 C3 H6 C6 C8 CK",
        "S4 D6 HT H9 H8 S7 S6 S9 HQ HK",
        "S5 D2 D8 C7 DK SJ ST CQ CJ DA",
        "SK D5 SA CA HA S8 H5 H7 C5 CT");
    for (var seat : seats) {
      hands.put(seat, CardParser.parseList(codes.get(seat.index())));
      auction.add(new PublicBid(seat, seat.equals(declarer) ? new BidOffer(bid) : BidPass.INSTANCE));
    }
    var kitty = CardParser.parseList("H2 HJ C2");
    var round = RoundState.start(order, new BiddingResult(declarer, bid), hands, kitty, auction);
    round.takeKitty(declarer);
    round.discard(declarer, kitty);
    round.chooseFriend(declarer, new CardFriend(card("SA")));
    String line = "S3 SQ S4 S5 SK D5 JK DJ D6 D2 D3 DQ HT D8 SA CA C9 C4 H9 C7 "
        + "HA H3 H4 H8 DK SJ S8 S2 C3 S7 ST H5 D4 H6 S6 D9";
    for (var code : line.split(" ")) play(round, code);
    return round;
  }

  @Test
  void exposedLooseSideRemovesBurialDiscountWithoutForcingAnOwner() {
    var view = replay().currentView();
    var facts = new PlayFacts(view);
    var ace = card("DA");
    var owners = facts.cards().trumps().ownerProbabilities(ace, facts);
    assertEquals(1.0, owners.values().stream().mapToDouble(Double::doubleValue).sum(), 1e-9);
    assertTrue(owners.size() > 1);
    assertEquals(facts.locations().possibleHolders(ace), owners.keySet());
  }
}
