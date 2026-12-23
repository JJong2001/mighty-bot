package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.View;
import mighty.game.round.RoundState;
import mighty.model.Card;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OrderedFullReturnTest {
  private static final String FLAG = "mighty.experimental.friendOrderedFullReturn";
  private static final String D09 = "mighty.experimental.noTrumpJokerReturnSignal";
  private static final String F03 = "mighty.experimental.friendFullAwardReturn";
  private static final Bid SIXTEEN = new Bid(16, Trump.NO_TRUMP);
  private static final Bid H = new Bid(20, Trump.HEART);
  private static final Bid S = new Bid(20, Trump.SPADE);
  private static final Bid D = new Bid(20, Trump.DIAMOND);
  private static final Bid C = new Bid(20, Trump.CLUB);
  private static final Bid NT = new Bid(20, Trump.NO_TRUMP);
  private static final Seat DECLARER = new Seat(0);

  @Test
  void interpretsOnlyFullSuitDeclarationsInFirstOccurrenceOrder() {
    var lower = new Bid(16, Trump.HEART);
    assertEquals(List.of(Suit.HEART), PublicContractHistory.explicitFullNoTrumpReturns(List.of(H,NT)));
    assertEquals(List.of(Suit.HEART,Suit.SPADE), PublicContractHistory.explicitFullNoTrumpReturns(List.of(H,S,NT)));
    assertEquals(List.of(Suit.HEART,Suit.SPADE,Suit.DIAMOND), PublicContractHistory.explicitFullNoTrumpReturns(List.of(H,S,D,NT)));
    assertEquals(List.of(Suit.SPADE), PublicContractHistory.explicitFullNoTrumpReturns(List.of(lower,S,NT)));
    assertEquals(List.of(Suit.HEART,Suit.SPADE), PublicContractHistory.explicitFullNoTrumpReturns(List.of(lower,H,S,NT)));
    assertEquals(List.of(Suit.HEART,Suit.SPADE), PublicContractHistory.explicitFullNoTrumpReturns(List.of(H,S,H,NT)));
    assertTrue(PublicContractHistory.explicitFullNoTrumpReturns(List.of(lower,NT)).isEmpty());
    assertTrue(PublicContractHistory.explicitFullNoTrumpReturns(List.of(H,S,C)).isEmpty());
  }

  @Test
  void d14s01OriginalL2StillHasHeartsAndUsesThemBeforeSpades() {
    withFlags(false, false, true, () -> {
      returns(l2(), "S8"); // Explicit legacy behavior; F03 remains on.
    });
    withFlags(true, false, true, () -> returns(l2(), "H7"));
    withFlags(true, true, false, () -> returns(l2(), "H7"));
    withFlags(true, true, true, () -> returns(l2(), "H7"));
  }

  @Test
  void triesSecondThenThirdAndExcludesKnownVoid() {
    withFlags(true, true, true, () -> {
      returns(synthetic("C6 C7 SQ S9 S8 D9 D8 D7 D6", List.of(H,S,D,NT), false), "SQ");
      returns(synthetic("C6 C7 D9 D8 D7 D6 D4 D3 D2", List.of(H,S,D,NT), false), "D9");
      returns(synthetic("C6 C7 HK H9 H8 D9 D8 D7 D6", List.of(H,D,S,NT), true), "D9");
    });
  }

  @Test void cashLowerPrioritySideAceWithoutForgettingSpades() {
    withFlags(true, true, true, () -> {
      var v = synthetic("S4 DA D9 D7 D5 C6 C7 C8 CQ", List.of(H,S,D,NT), false);
      returns(v, "DA");
      var h = new ArrayList<>(v.context().history());
      h.add(row(2,Trump.NO_TRUMP,p(1,"DA"),p(2,"D4"),p(3,"D6"),p(4,"D2"),p(0,"S9")));
      var after = view(1,0,Trump.NO_TRUMP,20,"S4 D9 D7 D5 C6 C7 C8 CQ","",new CardFriend(card("CA")),
          new RevealedFriend(new Seat(1)),h,List.of());
      var c = after.context();
      returns(new View(after.self(),after.privateInfo(),after.role(),NT,after.friendSelection(),
          new Context(c.playOrder(),c.declarer(),c.friendStatus(),h,List.of(H,S,D,NT),List.of()),
          after.trick()), "S4");
    });
  }

  private static View l2() {
    var seats = IntStream.range(0,5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,seats),Set.copyOf(seats));
    var dealt = new HashMap<Seat,List<Card>>();
    var source = List.of(
        "HQ JK C4 H4 HA SA C9 S9 CA SK",
        "D6 S3 H5 H6 C3 H7 S8 H3 D9 HK",
        "S4 C5 C2 DJ H10 CQ S7 D5 H9 DA",
        "H2 S10 D10 S2 C8 C7 S6 D2 D3 D8",
        "CK S5 C10 SQ D4 CJ SJ D7 C6 DK");
    for (int i=0;i<5;i++) dealt.put(seats.get(i),CardParser.parseList(source.get(i)));
    var round = RoundState.start(order,new BiddingResult(DECLARER,SIXTEEN),dealt,
        CardParser.parseList("DQ HJ H8"),List.of(
            new PublicBid(DECLARER,new BidOffer(new Bid(15,Trump.NO_TRUMP))),
            new PublicBid(seats.get(1),new BidOffer(new Bid(16,Trump.HEART))),
            new PublicBid(DECLARER,new BidOffer(SIXTEEN))));
    round.takeKitty(DECLARER);
    for (var bid : List.of(H,S,NT)) round.reviseContract(DECLARER,bid);
    round.discard(DECLARER,CardParser.parseList("DQ C9 C4"));
    round.chooseFriend(DECLARER,new CardFriend(card("HK")));
    var policy = new RulePlayPolicy();
    round.play(p(0,"CA"));
    for (int i=1;i<5;i++)
      round.play(new mighty.game.trick.PublicPlay(round.currentSeat().orElseThrow(),policy.choose(round.currentView())));
    round.play(p(0,"H4"));
    for (int i=1;i<5;i++)
      round.play(new mighty.game.trick.PublicPlay(round.currentSeat().orElseThrow(),policy.choose(round.currentView())));
    assertEquals(seats.get(1),round.currentSeat().orElseThrow());
    return round.currentView();
  }

  private static View synthetic(String owned, List<Bid> bids, boolean voidHeart) {
    var history = new ArrayList<mighty.game.trick.PublicTrick>();
    if (voidHeart) {
      // Publicly observed failure to follow a heart round before the hand-off.
      history.add(row(1,Trump.NO_TRUMP,p(0,"D2"),p(1,"D3"),p(2,"DA"),p(3,"D4"),p(4,"D5")));
      history.add(row(2,Trump.NO_TRUMP,p(2,"H3"),p(3,"H4"),p(4,"H5"),p(0,"S2"),p(1,"H6")));
      // Seat 1's own previous lead loses to seat 0's club, then club hand-off below.
      history.add(row(3,Trump.NO_TRUMP,p(1,"C8"),p(2,"C9"),p(3,"C10"),p(4,"CJ"),p(0,"CQ")));
    }
    history.add(row(history.size()+1,Trump.NO_TRUMP,p(0,"C2"),p(1,"CA"),p(2,"C3"),p(3,"C4"),p(4,"C5")));
    var actual = voidHeart ? "C6 C7 HK H9 D9 D8" : owned;
    var base = view(1,0,Trump.NO_TRUMP,20,actual,"",new CardFriend(card("CA")),
        new RevealedFriend(new Seat(1)),history,List.of());
    var context = base.context();
    return new View(base.self(),base.privateInfo(),base.role(),NT,base.friendSelection(),
        new Context(context.playOrder(),context.declarer(),context.friendStatus(),history,bids,List.of()),
        base.trick());
  }

  private static void returns(View view, String expected) {
    var policy = new RulePlayPolicy();
    assertEquals(card(expected), policy.choose(view).card(), "live");
    assertEquals(card(expected), policy.chooseForContractTrial(view).card(), "trial");
  }

  private static void withFlags(Boolean ordered, boolean d09, boolean f03, Runnable task) {
    var flags = List.of(FLAG,D09,F03);
    var previous = flags.stream().map(System::getProperty).toList();
    try {
      if (ordered == null) System.clearProperty(FLAG);
      else System.setProperty(FLAG,ordered.toString());
      System.setProperty(D09,Boolean.toString(d09));
      System.setProperty(F03,Boolean.toString(f03));
      task.run();
    } finally {
      for (int i=0;i<flags.size();i++) {
        if (previous.get(i) == null) System.clearProperty(flags.get(i));
        else System.setProperty(flags.get(i),previous.get(i));
      }
    }
  }
}
