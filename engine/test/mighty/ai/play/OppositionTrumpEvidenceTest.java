package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.friend.*;
import mighty.game.trick.PublicPlay;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OppositionTrumpEvidenceTest {
  private static final Trump T = Trump.DIAMOND;

  @Test
  void jokerPlayedLaterDoesNotChangeTheEarlierLowLead() {
    var first = row(1,T,p(0,"SA"),p(1,"S2"),p(2,"S3"),p(3,"S4"),p(4,"S5"));
    var hit = row(2,T,p(0,"D2"),p(1,"D4"),p(2,"D5"),p(3,"D6"),p(4,"DK"));
    var later = row(3,T,p(4,"C4"),p(0,"CA"),p(1,"JK"),p(2,"C6"),p(3,"C7"));
    var v = view(2,0,T,16,"D3 D10 H2 H4 H5 C8 C9","",SpecialFriend.NONE,
        NoFriend.INSTANCE,List.of(first,hit,later),List.of(p(1,"H3")));
    var facts = new PlayFacts(v);
    var ace = (StandardCard) card("DA");
    assertEquals(0, facts.behavior().trumpHonorEvidence(ace));
    var weights = facts.cards().trumps().ownerProbabilities(ace,facts);
    assertTrue(weights.get(new Seat(0)) >= weights.get(new Seat(4)));
  }

  @Test
  void jokerFriendMakesLowLeadEvidenceEvenBeforeJokerIsPlayed() {
    var first = row(1,T,p(0,"SA"),p(1,"S2"),p(2,"S3"),p(3,"S4"),p(4,"S5"));
    var hit = row(2,T,p(0,"D2"),p(1,"D4"),p(2,"D5"),p(3,"D6"),p(4,"DK"));
    var hidden = view(1,0,T,16,"JK H3 H7 H8 H9 S6 S7 C10","",new CardFriend(card("JK")),
        UnrevealedFriend.INSTANCE,List.of(first,hit),List.of(p(4,"C4"),p(0,"CA")));
    var inference = new PlayFacts(hidden).behavior();
    var ace = (StandardCard) card("DA");
    assertEquals(1.0, inference.trumpHonorEvidence(ace));
    assertFalse(inference.declarerPassedTrumpHonor(ace));
    var later = row(3,T,p(4,"C4"),p(0,"CA"),p(1,"JK"),p(2,"C6"),p(3,"C7"));
    var v = view(2,0,T,16,"D3 D10 H2 H4 H5 C8 C9","",new CardFriend(card("JK")),
        new RevealedFriend(new Seat(1)),List.of(first,hit,later),List.of(p(1,"H3")));
    assertTrue(new PlayFacts(v).behavior().declarerPassedTrumpHonor((StandardCard) card("DA")));
  }

  @Test
  void followingAnOpposingKingIsDifferentFromLeadingIntoIt() {
    var opening = row(1,T,p(0,"C2"),p(1,"SA"),p(2,"C4"),p(3,"C7"),p(4,"C9"));
    var returned = row(2,T,p(1,"D3"),p(2,"DK"),p(3,"D4"),p(4,"D2"),p(0,"D5"));
    var v = view(3,0,T,15,"D6 D10 H2 H4 H5 C8 S9 S10","",new CardFriend(card("SA")),
        new RevealedFriend(new Seat(1)),List.of(opening,returned),List.of(p(2,"HJ")));
    var facts = new PlayFacts(v);
    var ace = (StandardCard) card("DA");
    assertTrue(facts.behavior().declarerPassedTrumpHonor(ace));
    double weight = facts.locations().behavioralWeight(new Seat(0), ace);
    assertTrue(weight > 0 && weight < 1, "흘린 A의 보유 가능성은 줄어도 배제할 수 없다");
  }

  @Test
  void controlledLeadDoesNotAssignAllHigherCardsToTheWinner() {
    var first = row(1,T,p(0,"SA"),p(1,"S2"),p(2,"S3"),p(3,"S4"),p(4,"JK"));
    var hit = row(2,T,p(0,"D2"),p(1,"D4"),p(2,"D5"),p(3,"D6"),p(4,"DJ"));
    var v = view(1,0,T,16,"D3 D10 H2 H4 H5 C8 C9 H9","",SpecialFriend.NONE,
        NoFriend.INSTANCE,List.of(first,hit),List.of(p(4,"C4"),p(0,"CA")));
    var inference = new PlayFacts(v).behavior();
    var ace = (StandardCard) card("DA");
    assertEquals(1.0, inference.trumpHonorEvidence(ace));
    assertEquals(0.0, inference.trumpHonorEvidence((StandardCard) card("DK")));
    assertFalse(inference.declarerPassedTrumpHonor(ace));
  }

  @Test
  void cashesShorterSideAfterDefeat() {
    var v = view(1,0,T,18,"H9 C9 H5 H8 CK HK","",new CardFriend(card("SA")),
        new RevealedFriend(new Seat(3)),List.of(
            row(1,T,p(0,"S7"),p(1,"S2"),p(2,"SJ"),p(3,"SA"),p(4,"S8")),
            row(2,T,p(3,"DA"),p(4,"D4"),p(0,"D10"),p(1,"S3"),p(2,"JK")),
            row(3,T,p(2,"CJ"),p(3,"C2"),p(4,"CA"),p(0,"CQ"),p(1,"C10")),
            row(4,T,p(4,"SQ"),p(0,"SK"),p(1,"H7"),p(2,"S5"),p(3,"S6"))),
        List.of(p(0,"D8")));
    assertEquals(card("CK"),new RulePlayPolicy().choose(v).card());
  }

  @Test
  void protectsPromotedJackWhenRequiredToFollowSuit() {
    var v = view(4,0,T,15,"SJ S5 S7 CJ S9","",new CardFriend(card("SA")),
        new RevealedFriend(new Seat(1)),List.of(
            row(1,T,p(0,"C2"),p(1,"SA"),p(2,"C4"),p(3,"C7"),p(4,"C9")),
            row(2,T,p(1,"D3"),p(2,"DK"),p(3,"D4"),p(4,"D2"),p(0,"D5")),
            row(3,T,p(2,"HJ"),p(3,"H2"),p(4,"H6"),p(0,"HQ"),p(1,"H4")),
            row(4,T,p(0,"DA"),p(1,"C5"),p(2,"DQ"),p(3,"D7"),p(4,"D9")),
            row(5,T,new PublicPlay(new Seat(0),new JokerLead(Suit.DIAMOND)),
                p(1,"HK"),p(2,"S4"),p(3,"H7"),p(4,"DJ"))),
        List.of(p(0,"S3"),p(1,"S2"),p(2,"SK"),p(3,"SQ")));
    assertEquals(card("S5"),new RulePlayPolicy().choose(v).card());
  }
}
