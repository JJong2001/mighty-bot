package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.ai.play.friend.TrumpJokerFriendHandoff;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.StandardPlay;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class TrumpJokerFriendHandoffTest {
  static final Trump TRUMP = Trump.DIAMOND;
  static final FriendSelection JOKER = new CardFriend(card("JK"));
  static final PublicTrick OPEN = row(1, TRUMP, p(0,"C2"), p(1,"C6"), p(2,"C4"), p(3,"C5"), p(4,"CA"));
  static final PublicTrick RECOVERY = row(2, TRUMP, p(4,"HA"), p(0,"SA"), p(1,"HK"), p(2,"HQ"), p(3,"H2"));
  static final PublicTrick ENTRY = row(3, TRUMP, p(0,"D2"), p(1,"DQ"), p(2,"D4"), p(3,"JK"), p(4,"DK"));
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test void oppositionHighPointLeadDoesNotSpendJokerEvenWhenItWins() {
    var v = make("JK D10 D3 H2 C7 S2 S3 D5 H3", List.of(OPEN),
        List.of(p(4,"HA"),p(0,"HJ"),p(1,"HK"),p(2,"HQ")));
    assertTrue(new PlayFacts(v).trickPoints() >= 4);
    assertCard(v,"H2");
    var old=System.getProperty(PersonalStrategyDefaults.F01);
    try {
      System.setProperty(PersonalStrategyDefaults.F01,"false");
      assertEquals(card("JK"),policy.choose(v).card());
      assertEquals(card("JK"),policy.chooseForContractTrial(v).card());
    } finally {
      if (old==null) System.clearProperty(PersonalStrategyDefaults.F01);
      else System.setProperty(PersonalStrategyDefaults.F01,old);
    }
  }

  @Test void mightyRecaptureAndLowTrumpCallTriggersJokerInBothPaths() {
    var v=make("JK D10 D3 C7 S2 S3 H3 H4", List.of(OPEN,RECOVERY),
        List.of(p(0,"D2"),p(1,"DQ"),p(2,"D4")));
    assertCard(v,"JK");
  }

  @Test void ordinaryTopAfterRecaptureDoesNotRequestJoker() {
    var v=make("JK D10 D3 C7 S2 S3 H3 H4",List.of(OPEN,RECOVERY),
        List.of(p(0,"SK"),p(1,"S4"),p(2,"S5")));
    assertNotEquals(card("JK"),policy.choose(v).card());
    assertNotEquals(card("JK"),policy.chooseForContractTrial(v).card());
  }

  @Test void declarerCanRequestHelpInNonTrumpSuit() {
    var v=make("JK D10 D3 C7 S2 S3 H3 H4",List.of(OPEN,RECOVERY),
        List.of(p(0,"S4"),p(1,"SQ"),p(2,"S5")));
    assertCard(v,"JK");
  }

  @Test void alreadyRegainedLeadDoesNotAuthorizeAnUnrelatedOpponentLead() {
    var lost=row(3,TRUMP,p(0,"C8"),p(1,"CK"),p(2,"C10"),p(3,"C7"),p(4,"C9"));
    var v=make("JK D10 D3 S2 S3 H3 H4",List.of(OPEN,RECOVERY,lost),
        List.of(p(1,"HJ"),p(2,"H10")));
    assertNotEquals(card("JK"),policy.choose(v).card());
    assertNotEquals(card("JK"),policy.chooseForContractTrial(v).card());
  }

  @Test void returnsHighestTrumpAfterTheRequestedJokerWin() {
    var v=make("D10 D3 C7 S2 S3 H3 H4",List.of(OPEN,RECOVERY,ENTRY),List.of());
    assertCard(v,"D10");
  }

  @Test void canCashASafeSideAceThenReturnsTrump() {
    var opening=row(1,TRUMP,p(0,"H3"),p(1,"H4"),p(2,"H5"),p(3,"H6"),p(4,"HK"));
    var recovery=row(2,TRUMP,p(4,"HQ"),p(0,"SA"),p(1,"HJ"),p(2,"H10"),p(3,"H2"));
    var exposed=make("CA D10 D3 C7 S2 S3 C9",List.of(opening,recovery,ENTRY),List.of());
    assertCard(exposed,"CA");
    var cash=row(4,TRUMP,p(3,"CA"),p(4,"C10"),p(0,"C2"),p(1,"C6"),p(2,"C4"));
    assertCard(make("D10 D3 C7 S2 S3 C9",List.of(opening,recovery,ENTRY,cash),List.of()),"D10");
  }

  @Test void realJokerCallRemainsLegalAndOverridesWaiting() {
    var gun=new PublicPlay(new Seat(4),new StandardPlay((StandardCard)card("C3"),true));
    var v=make("JK D10 D3 H2 C7 S2 S3 D5 H3",List.of(OPEN),
        List.of(gun,p(0,"C8"),p(1,"C9"),p(2,"C10")));
    assertEquals(1,new PlayFacts(v).legalActions().size());
    assertCard(v,"JK");
  }

  @Test void earlyLeadWonByDeclarerKeepsTheExistingPolicy() {
    var kept=row(1,TRUMP,p(0,"CA"),p(1,"C6"),p(2,"C4"),p(3,"C5"),p(4,"C2"));
    var v=make("JK D10 D3 H2 C7 S2 S3 D5 H3",List.of(kept),
        List.of(p(0,"D2"),p(1,"DQ"),p(2,"D4")));
    var facts=new PlayFacts(v);
    var base=new PlayDecision(facts.legalActions().stream().filter(a->a.card().equals(card("D3")))
        .findFirst().orElseThrow(),"existing policy");
    assertSame(base,TrumpJokerFriendHandoff.apply(v,facts,()->base));
  }

  @Test void doesNotOverrideTheNinthTrickExpiryPath() {
    var used=new HashSet<Card>();
    OPEN.cards().forEach(p->used.add(p.action().card()));
    var known=List.of(card("JK"),card("D2"));
    var pool=DeckFactory.create().stream().filter(c->!used.contains(c)&&!known.contains(c)).toList();
    var history=new ArrayList<PublicTrick>();
    history.add(OPEN);
    // Construct public winners and seating; the expiry gate returns before any tactical inference.
    for(int i=0;i<7;i++) {
      int leader=history.get(history.size()-1).winner().index();
      var plays=new PublicPlay[5];
      for(int j=0;j<5;j++)
        plays[j]=new PublicPlay(new Seat((leader+j)%5),new StandardPlay((StandardCard)pool.get(i*5+j),false));
      history.add(row(i+2,TRUMP,plays));
    }
    int leader=history.get(7).winner().index();
    var current=new ArrayList<PublicPlay>();
    for(int i=0;(leader+i)%5!=3;i++)
      current.add(new PublicPlay(new Seat((leader+i)%5),new StandardPlay((StandardCard)pool.get(35+i),false)));
    var v=make("JK D2",history,current);
    assertEquals(new TrickNumber(9),v.trickNumber());
    var facts=new PlayFacts(v);
    var base=new PlayDecision(facts.legalActions().stream().filter(a->a.card()==Joker.INSTANCE).findFirst().orElseThrow(),"expiry");
    assertSame(base,TrumpJokerFriendHandoff.apply(v,facts,()->base));
  }

  private void assertCard(View v,String code) {
    var facts=new PlayFacts(v);
    var live=policy.choose(v);
    var lightweight=policy.chooseForContractTrial(v);
    assertTrue(facts.legalActions().contains(live));
    assertTrue(facts.legalActions().contains(lightweight));
    assertEquals(card(code),live.card());
    assertEquals(card(code),lightweight.card());
  }

  private static View make(String hand,List<PublicTrick> history,List<PublicPlay> trick){
    return view(3,0,TRUMP,16,hand,"",JOKER,
        hand.contains("JK")?UnrevealedFriend.INSTANCE:new RevealedFriend(new Seat(3)),history,trick);
  }
}
