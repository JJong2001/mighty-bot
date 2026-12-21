package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundState;
import mighty.game.rule.Rules;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class MightyRebindingPreparationTest {
  @Test void spadeConversionTurnsOwnSpadeAceIntoTrumpAndCallsDiamondAce() {
    exercise(Trump.HEART,Trump.SPADE,"SA","DA","SA SK S9 S5 H3 H5 HK D3 D5 C5");
  }

  @Test void movingAwayFromSpadesTurnsDiamondAceIntoOrdinaryAndCallsSpadeAce() {
    exercise(Trump.SPADE,Trump.HEART,"DA","SA","DA DK D9 D5 H3 H5 HK S3 S5 C5");
  }

  private static void exercise(Trump original,Trump next,String ownAce,String externalAce,String hand) {
    var seats=IntStream.range(0,5).mapToObj(Seat::new).toList();
    var dec=seats.get(0);
    var award=new Bid(20,original);
    var conversion=new Bid(20,next);
    var own=CardParser.parseList(hand);
    var kitty=CardParser.parseList("C2 C3 C4");
    var rest=new ArrayList<>(DeckFactory.create());rest.removeAll(own);rest.removeAll(kitty);
    var bySeat=new LinkedHashMap<Seat,List<Card>>();bySeat.put(dec,own);
    for(int i=1;i<5;i++)bySeat.put(seats.get(i),List.copyOf(rest.subList((i-1)*10,i*10)));
    var order=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,seats),Set.copyOf(seats));
    var r=RoundState.start(order,new BiddingResult(dec,award),bySeat,kitty,
        List.of(new PublicBid(dec,new BidOffer(award))));
    assertEquals(CardParser.parse(ownAce),Rules.mighty(original));
    r.takeKitty(dec);
    r.reviseContract(dec,conversion);
    r.discard(dec,kitty);
    var pick=new RuleFriendPolicy().choose(r.friendView(dec));
    assertEquals(new CardFriend(CardParser.parse(externalAce)),pick);
    r.chooseFriend(dec,pick);
    var view=r.currentView();
    assertEquals(List.of(award,conversion),view.context().contractHistory());
    assertEquals(conversion,view.contract());
    var lead=new StandardPlay((StandardCard)CardParser.parse("C5"),false);
    var conditions=Rules.conditionsFor(next,view.trickNumber(),lead);
    assertTrue(Rules.strength(CardParser.parse(externalAce),conditions)
        > Rules.strength(CardParser.parse(ownAce),conditions));
    assertTrue(view.hand().contains(CardParser.parse(ownAce)));
  }
}
