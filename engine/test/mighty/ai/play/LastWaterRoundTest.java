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

class LastWaterRoundTest {
  private final RulePlayPolicy policy = new RulePlayPolicy();

  // 합성 배분. 나머지 자리의 카드는 RoundState에만 넘긴다.
  private static RoundState start(boolean announced) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var hands = new LinkedHashMap<Seat, List<Card>>();
    var rows = announced ? List.of("SA S7 D2 DK C3 C4 CQ CK CA JK", "DA SK CJ C5 C6 C7 C8 S2 S3 H2",
        "C9 D4 SQ DJ D3 H7 S9 S5 HJ H8", "C2 H9 SJ D5 D9 DT D7 HT H6 DQ",
        "CT HA ST D6 S8 D8 S6 HK H5 S4")
        : List.of("SA S7 D2 DK C3 C4 CQ CK CA JK", "DA SK CJ C5 C6 C7 H6 S2 S3 H2",
            "C8 D4 H8 C9 S9 D3 S5 DJ SQ HK", "D7 HJ C2 D5 D9 DT SJ H7 H9 HT",
            "D8 HA CT H5 S6 S4 S8 ST D6 DQ");
    for (var seat : seats) hands.put(seat, CardParser.parseList(rows.get(seat.index())));
    var bid = new Bid(20, announced ? Trump.CLUB : Trump.NO_TRUMP);
    var first = seats.get(0);
    var buried = CardParser.parseList("H3 H4 HQ");
    var round = RoundState.start(order, new BiddingResult(first, bid), hands, buried,
        List.of(new PublicBid(first, new BidOffer(bid))));
    round.takeKitty(first);
    if (announced) round.reviseContract(first, new Bid(20, Trump.NO_TRUMP));
    round.discard(first, buried);
    round.chooseFriend(first, new CardFriend(CardParser.parse("DA")));
    return round;
  }

  @Test
  void jokerLeadLeavesPartnerAnEntryForTheLastTrick() {
    var round = start(true);
    for (int i = 0; i < 50; i++) {
      var view = round.currentView();
      var decision = policy.recommend(view);
      if (i == 41) {
        assertEquals(new Seat(1), view.self());
        assertEquals(CardParser.parse("S2"), decision.action().card());
        assertEquals(decision.action(), policy.chooseForContractTrial(view));
        assertTrue(decision.reason().contains("마지막 구"));
      }
      round.play(new PublicPlay(view.self(), decision.action()));
    }
    assertEquals(20, round.result().orElseThrow().teamPoints());
  }

  @Test
  void afterSpendingBothSpecialsCashWinnersBeforeLastWater() {
    var round = start(true);
    for (int i = 0; i < 40; i++) {
      var view = round.currentView();
      Action action = policy.choose(view);
      if (i == 9) action = new StandardPlay((StandardCard) CardParser.parse("SA"), false);
      if (i == 25) action = new JokerLead(Suit.CLUB);
      round.play(new PublicPlay(view.self(), action));
    }
    var view = round.currentView();
    assertEquals(new Seat(0), view.self());
    assertTrue(view.hand().contains(CardParser.parse("S7")));
    assertFalse(view.hand().contains(Joker.INSTANCE));
    assertNotEquals(CardParser.parse("S7"), policy.choose(view).card());
    assertNotEquals(CardParser.parse("S7"), policy.chooseForContractTrial(view).card());
  }

  @Test
  void keepingWaterDoesNotReorderAnAlreadyWinningLead() {
    var round = start(false);
    for (int i = 0; i < 30; i++) {
      var view = round.currentView();
      round.play(new PublicPlay(view.self(), policy.choose(view)));
    }
    var view = round.currentView();
    assertEquals(new Seat(0), view.self());
    var lead = policy.choose(view);
    assertTrue(new PlayFacts(view).isMasterLead(lead));
    assertEquals(Suit.CLUB, ((StandardCard) lead.card()).suit());
  }
}
