package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class NoTrumpMainFirstMightyCallTest {
  private final CardFriend friend = new CardFriend(card("SA"));
  private static final Trump NT = Trump.NO_TRUMP;
  private void on(Runnable test) {
    String old=System.getProperty(NoTrumpMainFirstMightyCall.OPTION);
    try {System.setProperty(NoTrumpMainFirstMightyCall.OPTION,"true");test.run();}
    finally {
      if(old==null) System.clearProperty(NoTrumpMainFirstMightyCall.OPTION);
      else System.setProperty(NoTrumpMainFirstMightyCall.OPTION, old);
    }
  }
  @ParameterizedTest
  @ValueSource(strings={
    "DA DK DQ D9 D7 D5 D2 C5 C3 JK",
    "DA DK DQ DJ DT D8 D4 C5 C3 JK",
    "DA DK DQ D8 D6 D4 D3 CT C9 JK",
    "DA DK DQ D9 D7 D5 D2 CK C3 JK"})
  void mainFirstCandidateExistsForAllFourExamples(String cards) {
    on(()->{
      var v=withPriorContract(view(0,0,NT,17,cards,"H2 H3 H4",friend,
          UnrevealedFriend.INSTANCE,List.of(),List.of()),new Bid(15,Trump.DIAMOND));
      var decision=NoTrumpMainFirstMightyCall.choose(v,new PlayFacts(v)).orElseThrow();
      assertEquals(card("DA"),decision.action().card());
      assertEquals(card("DA"),new RulePlayPolicy().choose(v).card());
      assertEquals(card("DA"),new RulePlayPolicy().chooseForContractTrial(v).card());
    });
  }
  @Test void absentNaturalTopRunOrHigherContractRejectsTheRoute() {
    on(()->{
      var weak=view(0,0,NT,17,"DK DJ DT D9 D8 D7 D4 C5 C3 JK","H2 H3 H4",friend,
          UnrevealedFriend.INSTANCE,List.of(),List.of());
      var tooHigh=view(0,0,NT,19,"DA DK DQ DJ DT D8 D4 C5 C3 JK","H2 H3 H4",friend,
          UnrevealedFriend.INSTANCE,List.of(),List.of());
      assertTrue(NoTrumpMainFirstMightyCall.choose(weak,new PlayFacts(weak)).isEmpty());
      assertTrue(NoTrumpMainFirstMightyCall.choose(tooHigh,new PlayFacts(tooHigh)).isEmpty());
    });
  }
  @Test void lateCallUsesHighPointCardAndLeavesCheapLastLoserInARealDeal() {
    on(()->{
      List<PublicTrick> history=new ArrayList<>(List.of(
          row(1,NT,p(0,"DA"),p(1,"D2"),p(2,"D3"),p(3,"D5"),p(4,"D6")),
          row(2,NT,p(0,"DK"),p(1,"D7"),p(2,"D9"),p(3,"H2"),p(4,"H3")),
          row(3,NT,p(0,"DQ"),p(1,"H4"),p(2,"H5"),p(3,"H6"),p(4,"H7")),
          row(4,NT,p(0,"DJ"),p(1,"H8"),p(2,"H9"),p(3,"HT"),p(4,"HJ")),
          row(5,NT,p(0,"DT"),p(1,"HQ"),p(2,"HK"),p(3,"HA"),p(4,"S2")),
          row(6,NT,p(0,"D8"),p(1,"S3"),p(2,"S4"),p(3,"S5"),p(4,"S6")),
          row(7,NT,p(0,"D4"),p(1,"S7"),p(2,"S8"),p(3,"S9"),p(4,"ST"))));
      var hands=List.of("DA DK DQ DJ DT D8 D4 JK CT C3",
          "D2 D7 H4 H8 HQ S3 S7 SJ SA C8",
          "D3 D9 H5 H9 HK S4 S8 SQ C9 C5",
          "D5 H2 H6 HT HA S5 S9 SK CJ CQ",
          "D6 H3 H7 HJ S2 S6 ST C2 CK CA");
      var v=replay(new Bid(15,Trump.DIAMOND),new Bid(17,NT),friend,hands,"C4 C6 C7",history);
      var a=NoTrumpMainFirstMightyCall.choose(v,new PlayFacts(v)).orElseThrow().action();
      assertEquals(new JokerLead(Suit.DIAMOND),a);
      history.add(row(8,NT,new PublicPlay(new Seat(0),a),p(1,"SJ"),p(2,"SQ"),p(3,"SK"),p(4,"C2")));
      v=replay(new Bid(15,Trump.DIAMOND),new Bid(17,NT),friend,hands,"C4 C6 C7",history);
      assertEquals(card("CT"),new RulePlayPolicy().choose(v).card());
      assertEquals(card("CT"),new RulePlayPolicy().chooseForContractTrial(v).card());
    });
  }
}
