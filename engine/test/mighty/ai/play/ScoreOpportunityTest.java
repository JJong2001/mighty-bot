package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.game.*;
import mighty.game.friend.*;
import mighty.game.rule.*;
import mighty.game.trick.*;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class ScoreOpportunityTest {
  // 실제 제보의 전체 기록은 없으므로 같은 핵심 조건을 합법적인 8구로 구성합니다.
  static List<PublicTrick> history() {
    return List.of(
      row(1,Trump.HEART,p(3,"DK"),p(4,"D2"),p(0,"D3"),p(1,"D4"),p(2,"D5")),
      row(2,Trump.HEART,p(3,"D6"),p(4,"DA"),p(0,"DQ"),p(1,"DJ"),p(2,"DT")),
      row(3,Trump.HEART,p(4,"S9"),p(0,"ST"),p(1,"SJ"),p(2,"SQ"),p(3,"SK")),
      row(4,Trump.HEART,p(3,"CK"),p(4,"C2"),p(0,"C4"),p(1,"C5"),p(2,"C6")),
      row(5,Trump.HEART,p(3,"CQ"),p(4,"C7"),p(0,"C8"),p(1,"C9"),p(2,"CT")),
      row(6,Trump.HEART,p(3,"HA"),p(4,"H2"),p(0,"H3"),p(1,"H4"),p(2,"H5")),
      row(7,Trump.HEART,p(3,"H7"),p(4,"HK"),p(0,"H8"),p(1,"H9"),p(2,"HT")),
      row(8,Trump.HEART,p(4,"HJ"),p(0,"SA"),p(1,"JK"),p(2,"CJ"),p(3,"HQ")));
  }
  @Test void leadWithUnknownLastTrumpCollectsAce() {
    var v = view(0,3,Trump.HEART,16,"CA C3","",new CardFriend(card("D2")),
        new RevealedFriend(new Seat(4)),history(),List.of());
    var f = new PlayFacts(v);
    assertTrue(f.locations().possibleHolders(card("H6")).size() > 1);
    var selected = new PlayDecision(p(0,"C3").action(),"baseline");
    assertEquals(card("CA"), ScoreOpportunity.compare(v,f,f.legalActions(),selected).action().card());
    assertEquals(card("CA"), new RulePlayPolicy().recommend(v).action().card());
  }
  @Test void representativeHistoryIsLegalAndUsesEachCardOnce() {
    String[] end = {"CA C3","S3 S4","S6 S7","H6 S5","D8 S2"};
    assertLegal(history(),end,3,0);
    assertLegal(earlyHistory(),new String[] {
        "H7 H8 H9 HT HJ S5", "C2 C7 C8 C9 CT CJ", "CK CA S4 S6 S7 S8",
        "D8 D9 DT DJ DQ S9", "DA D3 D4 D5 D6 ST"},0,4);
  }

  private static void assertLegal(List<PublicTrick> rows,String[] end,int declarer,int next) {
    var hands = new HashMap<Seat,List<Card>>();
    var unique = new HashSet<Card>();
    for(int i=0;i<5;i++) {
      var hand = new ArrayList<Card>(mighty.data.CardParser.parseList(end[i]));
      for(var row:rows) for(var p:row.cards()) if(p.seat().index()==i) hand.add(p.action().card());
      assertEquals(10,hand.size());
      for(var c:hand) assertTrue(unique.add(c));
      hands.put(new Seat(i),hand);
    }
    Seat lead = new Seat(declarer);
    for(var row:rows) {
      assertEquals(lead,row.cards().get(0).seat());
      var played = new ArrayList<PublicPlay>();
      for(var p:row.cards()) {
        assertTrue(LegalActions.legalActions(new LegalActionContext(hands.get(p.seat()),Trump.HEART,
            row.number(),played)).contains(p.action()), p.toString());
        hands.get(p.seat()).remove(p.action().card()); played.add(p);
      }
      lead=row.winner();
    }
    assertEquals(new Seat(next),lead);
  }
  static List<PublicTrick> earlyHistory() {
    return List.of(
      row(1,Trump.HEART,p(0,"DK"),p(1,"H2"),p(2,"H3"),p(3,"JK"),p(4,"D2")),
      row(2,Trump.HEART,p(2,"SK"),p(3,"SQ"),p(4,"SJ"),p(0,"S2"),p(1,"H5")),
      row(3,Trump.HEART,p(1,"CQ"),p(2,"C3"),p(3,"C4"),p(4,"C5"),p(0,"H6")),
      row(4,Trump.HEART,p(0,"H4"),p(1,"C6"),p(2,"S3"),p(3,"D7"),p(4,"SA")));
  }

  @Test void fifthAndSixthTrickCountTheRunTheOpponentCanPreserve() {
    var history = new ArrayList<>(earlyHistory());
    for (String owned : List.of("DA D3 D4 D5 D6 ST", "DA D3 D4 D5 D6")) {
      var v = view(4,0,Trump.HEART,16,owned,"",SpecialFriend.NONE,NoFriend.INSTANCE,history,List.of());
      var f = new PlayFacts(v);
      var low = new PlayDecision(p(4,"D3").action(),"보존 후보",true);
      assertTrue(v.trickNumber().value()==5 || v.trickNumber().value()==6);
      assertTrue(f.board().opponentsCanReserveRemainder(v,low.action()),f.locations().countRange(new Seat(0),Suit.HEART).toString());
      assertEquals(card("DA"),ScoreOpportunity.compare(v,f,f.legalActions(),low).action().card());
      assertEquals(1,new RulePlayPolicy().recommend(v).action().card().points());
      if(history.size()==4) history.add(row(5,Trump.HEART,p(4,"ST"),p(0,"S5"),p(1,"C7"),p(2,"S6"),p(3,"S9")));
    }
  }



  @Test void currentTrumpLeadConsumesOneControlInsteadOfAssumingItCanBeSaved() {
    var h=new ArrayList<>(earlyHistory());
    h.add(row(5,Trump.HEART,p(4,"ST"),p(0,"S5"),p(1,"C7"),p(2,"S6"),p(3,"S9")));
    var v = view(4,0,Trump.HEART,16,"DA D3 D4 D5 H7","",SpecialFriend.NONE,
        NoFriend.INSTANCE,h,List.of());
    var f = new PlayFacts(v);
    assertEquals(4,f.locations().countRange(new Seat(0),Suit.HEART).minimum());
    assertTrue(f.board().forcedTrumpRunAfter(v,p(4,"H7").action()).isEmpty());
  }

  @Test void mightySubmissionDoesNotProveThatAnotherSeatHasNoTrump() {
    var v=view(1,0,Trump.HEART,16,"CA C2 C7 C8 C9 CT","",SpecialFriend.NONE,
        NoFriend.INSTANCE,earlyHistory(),List.of(p(4,"CJ"),p(0,"S5")));
    var f=new PlayFacts(v);
    var low=new PlayDecision(p(1,"C2").action(),"보존",true);
    assertTrue(f.locations().possibleHolders(card("H7")).contains(new Seat(4)));
    assertEquals(low,ScoreOpportunity.compare(v,f,f.legalActions(),low));
  }
  @Test void followPositionAlsoUsesTheRemainingControlCount() {
    var h = new ArrayList<>(earlyHistory());
    h.add(row(5,Trump.HEART,p(4,"D6"),p(0,"S5"),p(1,"C9"),p(2,"CT"),p(3,"DQ")));
    var v = view(4,0,Trump.HEART,16,"DA D3 D4 D5 ST","",SpecialFriend.NONE,NoFriend.INSTANCE,
        h,List.of(p(3,"DJ")));
    var f=new PlayFacts(v);
    var low=new PlayDecision(p(4,"D3").action(),"추종 보존",true);
    assertEquals(card("DA"),ScoreOpportunity.compare(v,f,f.legalActions(),low).action().card());
    assertEquals(card("DA"),new RulePlayPolicy().recommend(v).action().card());
  }

  @Test void noTrumpAndLiveSpecialCardDoNotUseTheUncertainTrumpShortcut() {
    var v=view(0,3,Trump.NO_TRUMP,16,"CA C3","",new CardFriend(card("D2")),
        new RevealedFriend(new Seat(4)),history(),List.of());
    var f=new PlayFacts(v);
    var low=new PlayDecision(p(0,"C3").action(),"보존");
    assertEquals(low,ScoreOpportunity.compare(v,f,f.legalActions(),low));
    var h = new ArrayList<>(history());
    h.set(7,row(8,Trump.HEART,p(4,"HJ"),p(0,"S8"),p(1,"JK"),p(2,"CJ"),p(3,"HQ")));
    v=view(1,3,Trump.HEART,16,"CA C3","",new CardFriend(card("D2")),
        new RevealedFriend(new Seat(4)),h,List.of());
    f=new PlayFacts(v);
    assertEquals(low,ScoreOpportunity.compare(v,f,f.legalActions(),low));
  }
  @Test void alliedLastTrumpIsAlsoAReasonToCollectTheCurrentPoint() {
    var h=new ArrayList<>(history());
    h.set(0,row(1,Trump.HEART,p(2,"D5"),p(3,"DK"),p(4,"D2"),p(0,"D3"),p(1,"D4")));
    var v=view(0,2,Trump.HEART,16,"CA C3","",SpecialFriend.NONE,NoFriend.INSTANCE,h,List.of());
    var f=new PlayFacts(v);
    var holders=f.locations().possibleHolders(card("H6"));
    assertFalse(holders.isEmpty());
    assertTrue(holders.stream().allMatch(f.teams()::isAlly));
    var low=new PlayDecision(p(0,"C3").action(),"동료의 다음 구 통제 보존");
    assertEquals(card("CA"),ScoreOpportunity.compare(v,f,f.legalActions(),low).action().card());
    assertEquals(card("CA"),new RulePlayPolicy().recommend(v).action().card());
  }
}