package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.GamePhase;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.BiddingResult;
import mighty.game.bidding.PublicBid;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.game.round.RoundState;
import mighty.game.round.ChipEvaluation;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.Card;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class D08RMightyRotationTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final String FLAG = NoTrumpMightyRotation.OPTION;
  private static final Seat SELF = new Seat(0);
  private static final List<String> L6 = List.of(
      "HQ JK C4 H4 HA SA C9 S9 CA SK", "H10 S10 HK S6 D5 H8 H7 D8 H2 S5",
      "S8 H9 H5 CK D3 CJ DQ D2 C7 C6", "SQ CQ H3 C5 S2 S3 C10 S4 HJ C2",
      "D4 D6 H6 C8 S7 DJ D10 DK D7 DA");

  @Test void d08rM01TakesActualL6MainReturnWithMightyInLiveAndContractTrial() {
    var round = l6();
    var view = round.currentView();
    var play = new RulePlayPolicy();
    var facts = new PlayFacts(view);
    assertTrue(facts.legalActions().contains(p(0,"SA").action()));
    assertTrue(facts.isSecured(p(0,"CA")));
    withRotation(false, () -> {
      assertEquals(card("CA"), play.choose(view).card());
      assertEquals(card("CA"), play.chooseForContractTrial(view).card());
    });
    withRotation(true, () -> {
      assertEquals(card("SA"), play.choose(view).card());
      assertEquals(card("SA"), play.chooseForContractTrial(view).card());
      assertTrue(play.recommend(view).reason().contains("D08-R-M01"));
    });
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void d08rM01KeepsTheActualClubRotationThroughSettlement(boolean yield) {
    var key = NoTrumpFriendWinnerYield.OPTION;
    var previous = System.getProperty(key);
    System.setProperty(key, Boolean.toString(yield));
    try {
      for (boolean trial : List.of(false, true)) {
        withRotation(false, () -> assertOutcome(trial, 8, -32));
        withRotation(true, () -> assertOutcome(trial, 17, 28));
      }
    } finally {
      if (previous == null) System.clearProperty(key);
      else System.setProperty(key, previous);
    }
  }

  private static void assertOutcome(boolean trial,int expectedPoints,int expectedActual) {
    var round=l6();
    var seats=IntStream.range(0,5).mapToObj(Seat::new).toList();
    var table=new ChipEvaluation.Table(seats,Map.of(seats.get(0),40,seats.get(1),40,
        seats.get(2),40,seats.get(3),40,seats.get(4),40),0);
    var play=new RulePlayPolicy();
    try(var ledger=ChipEvaluation.bind(table,SELF)) {
      while(round.phase()==GamePhase.PLAY) {
        var view=round.currentView();
        if (SettingProof.canDeclare(view)) { round.declareSetting(view.self()); break; }
        var action=trial?play.chooseForContractTrial(view):play.choose(view);
        round.play(new PublicPlay(view.self(),action));
      }
      var result=round.result().orElseThrow();
      assertEquals(expectedPoints,result.teamPoints());
      assertEquals(expectedActual,ChipEvaluation.projection(result,false,SELF).immediate());
    }
  }

  @Test void staysOutWhenJokerMissingOrKingAlreadyGone() {
    var first = row(1, NT, p(0,"C3"),p(1,"D5"),p(2,"C7"),p(3,"CQ"),p(4,"C8"));
    var withKingGone = row(1, NT, p(0,"C3"),p(1,"D5"),p(2,"C7"),p(3,"CK"),p(4,"C8"));
    for (var candidate : List.of(synthetic("HQ C4 H4 HA SA C9 S9 CA SK", first, "C10", "H6"),
        synthetic("JK C4 H4 HA SA C9 S9 CA SK", withKingGone, "C10", "H6"),
        synthetic("JK C4 H4 HA SA C9 S9 CA SK", first, "D10", "D6"),
        synthetic("JK C4 H4 HA SA C9 S9 CA SK", first, "CJ", "CK"),
        synthetic("JK C4 H4 HA SA C9 S9 CA SK", first, "C10", "H6", Trump.DIAMOND))) {
      withRotation(true, () -> {
        var facts = new PlayFacts(candidate);
        assertTrue(NoTrumpMightyRotation.choose(candidate,facts,facts.legalActions()).isEmpty());
      });
    }
  }

  private static RoundState l6() {
    var seats = IntStream.range(0,5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,seats),new HashSet<>(seats));
    var hands = new HashMap<Seat,List<Card>>();
    for (int i=0;i<seats.size();i++) hands.put(seats.get(i),CardParser.parseList(L6.get(i)));
    var award = new Bid(16,NT);
    var round = RoundState.start(order,new BiddingResult(SELF,award),hands,CardParser.parseList("D9 C3 SJ"),
        List.of(new PublicBid(SELF,new BidOffer(new Bid(15,NT))),
            new PublicBid(seats.get(1),new BidOffer(new Bid(16,Trump.HEART))),
            new PublicBid(seats.get(2),BidPass.INSTANCE),new PublicBid(seats.get(3),BidPass.INSTANCE),
            new PublicBid(seats.get(4),BidPass.INSTANCE),new PublicBid(SELF,new BidOffer(award)),
            new PublicBid(seats.get(1),BidPass.INSTANCE)));
    round.takeKitty(SELF);
    round.discard(SELF,CardParser.parseList("SJ D9 HQ"));
    round.chooseFriend(SELF,SpecialFriend.FIRST_TRICK);
    List.of(p(0,"C3"),p(1,"D5"),p(2,"C7"),p(3,"CQ"),p(4,"C8"),p(3,"C10"),p(4,"H6"))
        .forEach(round::play);
    return round;
  }

  private static View synthetic(String holding, mighty.game.trick.PublicTrick first, String lead, String second) {
    return synthetic(holding,first,lead,second,NT);
  }

  private static View synthetic(String holding, mighty.game.trick.PublicTrick first, String lead,
                                String second, Trump trump) {
    return view(0,0,trump,16,holding,"SJ D9 DQ",SpecialFriend.FIRST_TRICK,
        new RevealedFriend(new Seat(3)),List.of(first),List.of(p(3,lead),p(4,second)));
  }

  private static void withRotation(boolean enabled,Runnable work) {
    var old=System.getProperty(FLAG);
    try {
      System.setProperty(FLAG,Boolean.toString(enabled));
      work.run();
    } finally {
      if (old==null) System.clearProperty(FLAG); else System.setProperty(FLAG,old);
    }
  }
}
