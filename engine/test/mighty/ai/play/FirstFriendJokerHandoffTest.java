package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.View;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class FirstFriendJokerHandoffTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void leavesTheClubQueenWithFirstFriendInsteadOfSpendingJoker() {
    var view = declarerOnSecond();
    var decision = policy.recommend(view);
    assertEquals(card("C10"), decision.action().card(), decision.reason());
    assertEquals(card("C10"), policy.chooseForContractTrial(view).card());
  }

  @Test
  void firstFriendReturnsSpadesImmediatelyAfterWinningTheClubAce() {
    var position = friendJustWonOpening("SK S3 CQ D3 D4 D5 H3 H4 H5");
    var facts = new PlayFacts(position);
    assertFalse(facts.isSuitTop(card("CQ")));
    var decision = policy.recommend(position);
    assertEquals(card("SK"), decision.action().card(), decision.reason());
    assertEquals(card("SK"), policy.chooseForContractTrial(position).card());
  }

  @Test
  void firstFriendReturnsTheAnnouncedSuitBeforeAnUnrequestedSideAce() {
    var position = friendJustWonOpening("SK S3 CQ D3 D4 D5 HA H4 H5");
    var decision = policy.recommend(position);
    assertEquals(card("SK"), decision.action().card(), decision.reason());
  }

  private static View friendJustWonOpening(String hand) {
    return withPriorContract(
        view(1, 0, NT, 16, hand, "", SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
            List.of(row(1, NT, p(0, "C9"), p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4"))),
            List.of()), new Bid(15, Trump.SPADE));
  }

  @Test
  void friendReturnsThePubliclyAnnouncedSpadesAfterCashingQueen() {
    var position = withPriorContract(
        view(1, 0, NT, 16, "SK S3 D3 D4 D5 H3 H4 H5", "",
            SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
            List.of(row(1, NT, p(0, "C9"), p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4")),
                    row(2, NT, p(1, "CQ"), p(2, "C5"), p(3, "C6"), p(4, "C7"), p(0, "C10"))),
            List.of()), new Bid(15, Trump.SPADE));
    var decision = policy.recommend(position);
    assertEquals(card("SK"), decision.action().card(), decision.reason());
  }

  @Test
  void spendsJokerOnTheSpadeReturnWhenTheMainSuitHasOutsideHonors() {
    var position = withPriorContract(
        view(0, 0, NT, 16, "SA SJ S2 S5 S8 JK DA CK", "D2 H2 C8",
            SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
            List.of(row(1, NT, p(0, "C9"), p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4")),
                    row(2, NT, p(1, "CQ"), p(2, "C5"), p(3, "C6"), p(4, "C7"), p(0, "C10"))),
            List.of(p(1, "SK"), p(2, "SQ"), p(3, "S10"), p(4, "S9"))),
        new Bid(15, Trump.SPADE));
    var decision = policy.recommend(position);
    assertEquals(Joker.INSTANCE, decision.action().card(), decision.reason());
    assertEquals(Joker.INSTANCE, policy.chooseForContractTrial(position).card());
  }

  private static View declarerOnSecond() {
    return withPriorContract(
        view(0, 0, NT, 16, "SA SJ S2 S5 S8 JK DA C10 CK", "D2 H2 C8",
            SpecialFriend.FIRST_TRICK, new RevealedFriend(new Seat(1)),
            List.of(row(1, NT, p(0, "C9"), p(1, "CA"), p(2, "C2"), p(3, "C3"), p(4, "C4"))),
            List.of(p(1, "CQ"), p(2, "C5"), p(3, "C6"), p(4, "C7"))),
        new Bid(15, Trump.SPADE));
  }
}
