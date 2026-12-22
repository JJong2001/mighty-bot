package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.PublicBid;
import mighty.game.bidding.BidOffer;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.Context;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class JokerConversionDirectReturnTest {
  private static final Trump NT=Trump.NO_TRUMP;
  private static final CardFriend JF=new CardFriend(Joker.INSTANCE);
  private final RulePlayPolicy policy=new RulePlayPolicy();

  private View fixture(int old,int now,boolean priorCashed,boolean holdDiamond,boolean auctionOnly) {
    var opening=priorCashed
        ? row(1,NT,p(0,"HA"),p(1,"H3"),p(2,"H4"),p(3,"H5"),p(4,"H6"))
        : row(1,NT,p(0,"CA"),p(1,"C3"),p(2,"C4"),p(3,"C5"),p(4,"C6"));
    var call=row(2,NT,p(0,"D2"),p(1,"JK"),p(2,"D4"),p(3,"D5"),p(4,"D6"));
    var hand=holdDiamond?"HK H9 D10 D9 S2 S3 H8 C9":"HK H9 S4 S5 S2 S3 H8 C9";
    var v=view(1,0,NT,now,hand,"",JF,new RevealedFriend(new Seat(1)),List.of(opening,call),List.of());
    var prior=new Bid(old,Trump.HEART);
    if(!auctionOnly)return withPriorContract(v,prior);
    var c=v.context();
    return new View(v.self(),v.privateInfo(),v.role(),v.contract(),v.friendSelection(),
        new Context(c.playOrder(),c.declarer(),c.friendStatus(),c.history(),List.of(v.contract()),
            List.of(new PublicBid(c.declarer(),new BidOffer(prior)))),v.trick());
  }

  @ParameterizedTest
  @CsvSource({"16,17","16,18","16,19","17,18","18,19"})
  void directSideCallAfterOnePublicMasterOverridesOldDenomination(int old,int now) {
    for(boolean auctionOnly:List.of(false,true)){
      var v=fixture(old,now,true,true,auctionOnly);
      assertEquals(card("D10"),policy.choose(v).card());
      assertEquals(card("D10"),policy.chooseForContractTrial(v).card());
      assertEquals(Suit.DIAMOND,NoTrumpExtraSupport.jokerReturn(v,Suit.DIAMOND,1));
      assertEquals(List.of(Suit.DIAMOND),NoTrumpExtraSupport.returnSuits(v,v.context().history().get(1)));
    }
  }

  @Test void untouchedOldDenominationRemainsACandidateAndAbsentReturnIsLegalFallback() {
    var untouched=fixture(16,18,false,true,false);
    assertEquals(card("HK"),policy.choose(untouched).card());
    var noReturn=fixture(16,18,true,false,false);
    var decision=policy.choose(noReturn);
    assertTrue(new PlayFacts(noReturn).legalActions().contains(decision));
    assertNotEquals(Suit.DIAMOND,((StandardCard)decision.card()).suit());
  }

  @Test void sameInferenceWorksAcrossSuitsAndAfterIndependentFriendCash() {
    var history=List.of(row(1,NT,p(0,"DA"),p(1,"D3"),p(2,"D4"),p(3,"D5"),p(4,"D6")),
        row(2,NT,p(0,"C2"),p(1,"JK"),p(2,"C4"),p(3,"C5"),p(4,"C6")));
    var other=withPriorContract(view(1,0,NT,18,"DK D9 C10 C9 S2 S3 H8 H9","",JF,
        new RevealedFriend(new Seat(1)),history,List.of()),new Bid(16,Trump.DIAMOND));
    assertEquals(card("C10"),policy.choose(other).card());

    var called=fixture(16,18,true,true,false);
    var more=new ArrayList<PublicTrick>(called.context().history());
    more.add(row(3,NT,p(1,"CA"),p(2,"C2"),p(3,"C3"),p(4,"C4"),p(0,"C5")));
    var cash=withPriorContract(view(1,0,NT,18,"HK H9 D10 D9 S2 S3 C9","",JF,
        new RevealedFriend(new Seat(1)),more,List.of()),new Bid(16,Trump.HEART));
    assertEquals(card("D10"),policy.choose(cash).card());
  }
}
