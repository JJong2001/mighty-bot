package mighty.ai.play.opposition;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.CardFriend;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

import org.junit.jupiter.api.Test;

class D07OppositionTest {
  @Test void contractSetOutranksAdditionalPoints() {
    assertTrue(D07Opposition.compare(4,3,4)>0);
    assertTrue(D07Opposition.compare(4,6,4)<0);
  }

  @Test void aRealLastWinnerCanMakeTheJokerRouteNecessary() {
    assertTrue(D07Opposition.compare(2,5,4)<0);
  }

  @Test void afterSetTheComparisonIsExplicitlyOnAdditionalPoints() {
    assertTrue(D07Opposition.compare(2,3,0)<0);
    assertTrue(D07Opposition.compare(3,2,0)>0);
    assertEquals(0,D07Opposition.compare(3,3,0));
  }
  @Test void fixedLegalNoTrumpReplayKeepsTheOnlyLastOrdinaryWinner() {
    java.util.function.Supplier<RoundState> round = () -> position(Trump.NO_TRUMP, "C5", "S3 C6 DQ", "SJ H2 C3",
        List.of("SJ H2 C3 S6 H3 CK S7 D8 H6 C7", "C5 C8 H5 H8 SA C2 S4 S10 C4 DK",
            "S8 SQ D2 CJ HJ D4 CQ JK D3 D10", "H10 D6 H4 CA S9 C9 HK SK HQ S5",
            "D7 HA DA D9 D5 S2 DJ C10 H7 H9"),
        "DQ DK D2 D6 D5 C4 CQ C9 C10 CK C6 C2 CJ CA D9 HQ H7 H3 H8 HJ H10 HA H6 H5 D4 DA D8 SA D10 S5 C5 D3 SK D7 C7 S6 S4 S8 S9 S2 HK H9 S3 C8");
    assertEquals(new Seat(2),round.get().currentView().self());
    assertSwitch(round,normal("SQ"),new JokerFollow());
  }

  @Test void fixedLegalSuitedReplayDoesNotTradeLastWinnerForEarlierPoints() {
    java.util.function.Supplier<RoundState> round = () -> position(Trump.DIAMOND, "SA", "C8 DQ C3", "CQ H7 S4",
        List.of("CQ H7 S4 D2 D9 S2 C10 S10 H3 S3","SA H8 HK CJ DJ DK CA S7 D5 D6",
            "HJ D4 H5 SQ S8 H6 HA DA S5 C4","H9 H4 S9 C2 H2 SJ S6 SK C5 C9",
            "H10 CK C7 D3 JK D8 D10 D7 HQ C6"),
        "C3 SA C4 C2 CK DJ D4 S6 D8 D9 DK DA C5 D3 D2 H6 H9 HQ H3 H8 C7 C10 CJ S8 C9 HK H5 H4 H10 C8 CA SQ SJ C6 S10 D6 HA S9 D7 DQ S2 S7 S5 SK");
    assertEquals(new Seat(4),round.get().currentView().self());
    assertSwitch(round,new JokerFollow(),new JokerFollow());
    var keep=replayLast(round.get(),new JokerFollow());
    var load=replayLast(round.get(),normal("D10"));
    assertTrue(keep[0] < load[0]);
    assertTrue(keep[1] >= load[1]);
    System.out.println("DIAMOND legal alternatives: Joker now vs D10 now: teamPoints "
        +keep[0]+" / "+load[0]+", oppositionActual "+keep[1]+" / "+load[1]);
  }

  private static RoundState position(Trump trump,String friend,String kitty,
      String bury,List<String> hands,String prefix) {
    var seats=IntStream.range(0,5).mapToObj(Seat::new).toList();
    var chief=seats.get(0);
    var order=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,seats),Set.copyOf(seats));
    BiddingState auction=BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,seats),chief);
    if (trump==Trump.NO_TRUMP) {
      auction=auction.submit(new PublicBid(chief,new BidOffer(new Bid(15,Trump.NO_TRUMP))));
      auction=auction.submit(new PublicBid(seats.get(1),new BidOffer(new Bid(16,Trump.DIAMOND))));
      for(int i=2;i<5;i++) auction=auction.submit(new PublicBid(seats.get(i),BidPass.INSTANCE));
      auction=auction.submit(new PublicBid(chief,new BidOffer(new Bid(16,Trump.NO_TRUMP))));
      auction=auction.submit(new PublicBid(seats.get(1),BidPass.INSTANCE));
    } else {
      auction=auction.submit(new PublicBid(chief,new BidOffer(new Bid(16,trump))));
      for(int i=1;i<5;i++) auction=auction.submit(new PublicBid(seats.get(i),BidPass.INSTANCE));
    }
    var bySeat=new LinkedHashMap<Seat,List<Card>>();
    for(int i=0;i<5;i++) bySeat.put(seats.get(i),CardParser.parseList(hands.get(i)));
    var r=RoundState.start(order,(BiddingResult)auction.result().orElseThrow(),bySeat,
        CardParser.parseList(kitty),auction.history());
    r.takeKitty(chief);r.discard(chief,CardParser.parseList(bury));
    r.chooseFriend(chief,new CardFriend(CardParser.parse(friend)));
    for(var code:prefix.split(" "))r.play(new PublicPlay(r.currentView().self(),normal(code)));
    var v=r.currentView();
    assertEquals(Role.OPPOSITION,v.role());
    assertEquals(9,v.trickNumber().value());
    assertEquals(4,v.trick().size());
    return r;
  }

  private static StandardPlay normal(String code) { return new StandardPlay((StandardCard)CardParser.parse(code),false); }
  private static void assertSwitch(java.util.function.Supplier<RoundState> round,Action off,Action on) {
    var v=round.get().currentView();
    var key=D07Opposition.OPTION;String original=System.getProperty(key);
    var policy=new RulePlayPolicy();
    try {
      System.setProperty(key,"false");
      assertEquals(off,policy.choose(v));
      assertEquals(off,policy.chooseForContractTrial(v));
      System.setProperty(key,"true");
      assertEquals(on,policy.choose(v));
      assertEquals(on,policy.chooseForContractTrial(v));
      var before=replayLast(round.get(),off);
      var after=replayLast(round.get(),on);
      System.out.println(v.contract()+" teamPoints "+before[0]+" -> "+after[0]
          +" oppositionActual "+before[1]+" -> "+after[1]);
    } finally {
      if(original==null)System.clearProperty(key);else System.setProperty(key,original);
    }
  }

  private static int[] replayLast(RoundState r,Action first) {
    var actor=r.currentView().self();
    var order=r.currentView().context().playOrder().seats();
    var balances=new LinkedHashMap<Seat,Integer>();
    order.forEach(s->balances.put(s,40));
    var frame=new mighty.game.round.ChipEvaluation.Table(order,balances,0);
    try(var scope=mighty.game.round.ChipEvaluation.bind(frame,actor)){
      r.play(new PublicPlay(actor,first));
      var result=mighty.application.round.RoundService.strategic().playToEnd(r);
      return new int[]{result.teamPoints(),mighty.game.round.ChipEvaluation.projection(result,false,actor).immediate()};
    }
  }
}
