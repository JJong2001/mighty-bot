package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.action.JokerLead;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class JokerFriendVisibleReturnTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final CardFriend JF = new CardFriend(Joker.INSTANCE);
  private static final Seat FRIEND = new Seat(3);
  private final RulePlayPolicy policy = new RulePlayPolicy();

  private static mighty.game.trick.PublicTrick opening() {
    return row(1, NT, p(0,"S6"), p(1,"S10"), p(2,"S3"), p(3,"SK"), p(4,"SQ"));
  }

  private static mighty.game.trick.PublicTrick clubJoker() {
    return row(2, NT, new PublicPlay(FRIEND,new JokerLead(Suit.CLUB)),
        p(4,"C2"),p(0,"C5"),p(1,"C3"),p(2,"C4"));
  }

  @Test
  void returnsTheOpenedSuitAfterTheOrdinaryHonorsFallWithoutSpendingJoker() {
    var view = view(3,0,NT,16,"S9 D8 DK H6 HK C6 C7 CQ JK","",JF,
        UnrevealedFriend.INSTANCE,List.of(opening()),List.of());
    assertEquals(card("S9"),policy.choose(view).card());
  }

  @Test
  void compulsoryClubFollowDoesNotTurnOurOwnJokerGuessIntoAClubRequest() {
    var view = view(3,0,NT,16,"S9 D8 DK H6 HK C6 C7 CQ","",JF,
        new RevealedFriend(FRIEND),List.of(opening(),clubJoker()),List.of());
    assertEquals(card("S9"),policy.choose(view).card());
  }

  @Test
  void supportedClubReturnUsesTheHighestClub() {
    var view = withPriorContract(view(3,0,NT,17,"S9 D8 DK H6 HK C6 C7 CQ","",JF,
        new RevealedFriend(FRIEND),List.of(opening(),clubJoker()),List.of()), new Bid(16,Trump.CLUB));
    assertEquals(card("CQ"),policy.choose(view).card());
  }
}
