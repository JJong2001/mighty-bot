package mighty.ai.play.opposition;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import mighty.ai.play.PlayFacts;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.Bid;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.rule.Rules;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class OppositionDefenseOpportunityTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final List<Seat> SEATS = IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),
      Set.copyOf(SEATS));

  @Test void mightyCountsOnlyForSpadeAndLeadingItDoesNotImplyAnOrdinaryFollowUp() {
    var v=counterexample();
    var f=new PlayFacts(v);
    var spade=OppositionDefenseOpportunity.assess(v,f,Suit.SPADE,false,true);
    var heart=OppositionDefenseOpportunity.assess(v,f,Suit.HEART,false,true);
    assertEquals(2, spade.rounds());
    assertEquals(1, spade.forcingRounds());
    assertEquals(0, heart.forcingRounds());
    assertEquals(OppositionDefenseOpportunity.Access.POSSIBLE,spade.access());
    assertEquals(OppositionDefenseOpportunity.Access.POSSIBLE,heart.access());
    assertTrue(spade.scoringRoundSurvives());
    assertTrue(heart.scoringRoundSurvives());
  }

  @Test void twoForcingRoundsCanLeaveNoSeparateScoringTrick() {
    var v=counterexample();
    var f=new PlayFacts(v);
    assertFalse(OppositionDefenseOpportunity.assess(v,f,Suit.SPADE,true,true).scoringRoundSurvives());
    assertTrue(OppositionDefenseOpportunity.assess(v,f,Suit.HEART,true,true).scoringRoundSurvives());
    assertFalse(OppositionDefenseOpportunity.assess(v,f,Suit.CLUB,false,false).ordinaryEnemyRoute());
  }

  private static View counterexample() {
    var rows=List.of("0:DA 1:D2 2:D6 3:DT 4:D3","0:C4 1:C7 2:C5 3:CA 4:CK",
        "3:D4 4:D7 0:JK 1:D5 2:DQ","0:CQ 1:C2 2:C6 3:HT 4:H3",
        "0:CJ 1:C3 2:H6 3:H5 4:S7","0:CT 1:D9 2:H9 3:S6 4:S8",
        "0:C9 1:S5 2:S3 3:HJ 4:HQ");
    var history=new ArrayList<PublicTrick>();
    for(var row:rows){
      var cards=plays(row);
      var number=new TrickNumber(history.size()+1);
      history.add(new PublicTrick(number,cards,Rules.currentWinner(NT,number,cards).orElseThrow().seat()));
    }
    return ObservationFactory.create(SEATS.get(4),new NonDeclarerInfo(CardParser.parseList("SK S9 HA")),
        new Bid(20,NT),new CardFriend(CardParser.parse("CA")),
        new Context(ORDER,SEATS.get(0),new RevealedFriend(SEATS.get(3)),history,
            List.of(new Bid(16,NT),new Bid(20,Trump.CLUB),new Bid(20,NT))),
        plays("0:C8 1:ST 2:S2 3:H2"));
  }

  private static List<PublicPlay> plays(String row) {
    return List.of(row.split(" ")).stream().map(x -> new PublicPlay(SEATS.get(x.charAt(0)-'0'),
        x.endsWith("JK")?new JokerFollow():new StandardPlay(
            (StandardCard)CardParser.parse(x.substring(2).replace("T","10")),false))).toList();
  }
}
