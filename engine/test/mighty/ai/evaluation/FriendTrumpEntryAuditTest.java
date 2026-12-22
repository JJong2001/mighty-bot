package mighty.ai.evaluation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.round.RoundResult;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FriendTrumpEntryAuditTest {
  private static final Seat SELF=new Seat(0), FRIEND=new Seat(1), ENEMY=new Seat(2);
  private static final RoundResult RESULT=new RoundResult(SELF,new Bid(16,Trump.HEART),
      Optional.of(FRIEND),Map.of(SELF,12,FRIEND,4,ENEMY,4,new Seat(3),0,new Seat(4),0),0);

  @Test
  void recordsMightyAndTheVeryNextTrickRatherThanJustFriendIdentity() {
    var first=trick(1,0,1,"D5 DA D7 D8 D9");
    var returned=trick(2,1,0,"H3 H5 H6 H7 SA");
    assertEquals(FriendTrumpEntryAudit.Stage.MIGHTY_ENTRY_NO_FOLLOWUP,
        FriendTrumpEntryAudit.observe(RESULT,List.of(first,returned)).orElseThrow());
    var kept=trick(3,0,0,"HA H9 H10 HJ HQ");
    assertEquals(FriendTrumpEntryAudit.Stage.MIGHTY_ENTRY_FOLLOWUP_WON,
        FriendTrumpEntryAudit.observe(RESULT,List.of(first,returned,kept)).orElseThrow());
    var lost=trick(3,0,2,"H8 H9 HK HJ HQ");
    assertEquals(FriendTrumpEntryAudit.Stage.MIGHTY_ENTRY_FOLLOWUP_LOST,
        FriendTrumpEntryAudit.observe(RESULT,List.of(first,returned,lost)).orElseThrow());
  }

  @Test
  void distinguishesOtherLeadAndTrumpReturnThatDidNotGiveDeclarerTheLead() {
    var first=trick(1,0,1,"D5 DA D7 D8 D9");
    var other=trick(2,1,0,"C3 C5 C6 C7 CA");
    assertEquals(FriendTrumpEntryAudit.Stage.FRIEND_LED_OTHER,
        FriendTrumpEntryAudit.observe(RESULT,List.of(first,other)).orElseThrow());
    var stolen=trick(2,1,2,"H3 HK H6 H7 H4");
    assertEquals(FriendTrumpEntryAudit.Stage.TRUMP_RETURN_NO_DECLARER_ENTRY,
        FriendTrumpEntryAudit.observe(RESULT,List.of(first,stolen)).orElseThrow());
  }

  @Test
  void doesNotTreatShortHistoryOrNoTrumpAsAFailedReturn() {
    var noLead=trick(1,0,2,"D5 D3 DA D8 D9");
    assertEquals(Optional.empty(),FriendTrumpEntryAudit.observe(RESULT,List.of(noLead)));
    var nt=new RoundResult(SELF,new Bid(15,Trump.NO_TRUMP),RESULT.friend(),RESULT.captured(),0);
    var first = trick(1, 0, 1, "D5 DA D7 D8 D9");
    var returned = trick(2, 1, 0, "H3 H5 H6 H7 SA");
    assertEquals(Optional.empty(), FriendTrumpEntryAudit.observe(nt, List.of(first, returned)));
  }

  @Test
  void jokerLeadUsesItsDeclaredSuitAndDoesNotAssumeDeclarerWon() {
    var opening = trick(1,0,1,"D5 DA D7 D8 D9");
    var jokerTrump = jokerLead(mighty.model.Suit.HEART, FRIEND, "H5 H6 H7 H8");
    assertEquals(FriendTrumpEntryAudit.Stage.TRUMP_RETURN_NO_DECLARER_ENTRY,
        FriendTrumpEntryAudit.observe(RESULT,List.of(opening,jokerTrump)).orElseThrow());
    var jokerTrumpToMighty = jokerLead(mighty.model.Suit.HEART, SELF, "H5 H6 H7 SA");
    var followup = trick(3,0,0,"HA H9 H10 HJ HQ");
    assertEquals(FriendTrumpEntryAudit.Stage.MIGHTY_ENTRY_FOLLOWUP_WON,
        FriendTrumpEntryAudit.observe(RESULT,List.of(opening,jokerTrumpToMighty,followup)).orElseThrow());
    var jokerSide = jokerLead(mighty.model.Suit.CLUB, FRIEND, "C5 C6 C7 C8");
    assertEquals(FriendTrumpEntryAudit.Stage.FRIEND_LED_OTHER,
        FriendTrumpEntryAudit.observe(RESULT,List.of(opening,jokerSide)).orElseThrow());
  }

  private static PublicTrick jokerLead(mighty.model.Suit suit, Seat winner, String responses) {
    var cards = CardParser.parseList(responses);
    var plays = new java.util.ArrayList<PublicPlay>();
    plays.add(new PublicPlay(FRIEND,new mighty.game.action.JokerLead(suit)));
    for(int i=0;i<4;i++) {
      plays.add(new PublicPlay(new Seat((i+2)%5),new StandardPlay((StandardCard)cards.get(i),false)));
    }
    return new PublicTrick(new TrickNumber(2), plays, winner);
  }

  private static PublicTrick trick(int n,int lead,int winning,String codes) {
    var cards=CardParser.parseList(codes);
    return new PublicTrick(new TrickNumber(n),java.util.stream.IntStream.range(0,5)
        .mapToObj(i->new PublicPlay(new Seat((lead+i)%5),new StandardPlay((StandardCard)cards.get(i),false)))
        .toList(),new Seat(winning));
  }
}
