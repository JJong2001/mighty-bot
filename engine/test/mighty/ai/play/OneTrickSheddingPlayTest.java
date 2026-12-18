package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class OneTrickSheddingPlayTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final CardFriend JOKER = new CardFriend(card("JK"));
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test void jokerFriendWinsEntryThenCashesTheLinkedTopAheadOfAnUnrelatedAce() {
    var entry = view(2, 0, NT, 17, "JK DA HA H4 D8 C8 S8 S9 S10", "",
        JOKER, UnrevealedFriend.INSTANCE, List.of(mightyOpening()),
        List.of(p(0, "H2"), p(1, "HJ")));
    assertEquals(card("JK"), policy.choose(entry).card());
    assertEquals(card("JK"), policy.chooseForContractTrial(entry).card());

    var friendOnLead = afterEntry(mightyOpening(), "DA HA H4 D8 C8 S8 S9 S10");
    assertEquals(card("HA"), policy.choose(friendOnLead).card());
    assertEquals(card("HA"), policy.chooseForContractTrial(friendOnLead).card());
  }

  @Test void declarerShedsARealLoserOnTheSecuredExtraTrick() {
    var position = view(0, 0, NT, 17, "CA CK CQ CJ C10 SK SQ D2", "D3 D4 C2",
        JOKER, new RevealedFriend(new Seat(2)), List.of(mightyOpening(), jokerEntry()),
        List.of(p(2, "HA"), p(3, "H6"), p(4, "H7")));
    assertEquals(card("D2"), policy.choose(position).card());
    assertEquals(card("D2"), policy.chooseForContractTrial(position).card());
  }

  @Test void doesNotCashEntrySuitWithAnOrdinaryBlockerOutstanding() {
    var friendOnLead = afterEntry(mightyOpening(), "DA H8 H4 D8 C8 S8 S9 S10");
    assertEquals(card("DA"), policy.choose(friendOnLead).card());
  }

  @Test void ordinaryAceOpeningDoesNotTriggerTheSpecialEntrySequence() {
    var opening = row(1, NT, p(0, "CA"), p(1, "C2"), p(2, "C3"),
        p(3, "C4"), p(4, "C5"));
    var friendOnLead = afterEntry(opening, "DA HA H4 D8 C8 S8 S9 S10");
    assertEquals(card("DA"), policy.choose(friendOnLead).card());
  }

  @Test void prefersAPromotedTopInAProvenVoidWithoutTreatingAnAceLeadAsProof() {
    assertEquals(card("CQ"), policy.choose(publicVoidOnClub(true)).card());
    assertEquals(card("HA"), policy.choose(publicVoidOnClub(false)).card());
  }

  private static mighty.game.observation.View publicVoidOnClub(boolean voidClub) {
    var first = row(1, NT, p(0, "CA"), p(1, "C6"), p(2, "C3"), p(3, "C4"), p(4, "C5"));
    var request = row(2, NT, p(0, "S2"), p(1, "SA"), p(2, "JK"), p(3, "S4"), p(4, "S5"));
    var promotion = row(3, NT, p(1, "C2"), p(2, "CK"), p(3, "C7"), p(4, "C8"),
        p(0, voidClub ? "S3" : "C9"));
    var regain = row(4, NT, p(2, "D2"), p(3, "D3"), p(4, "D4"), p(0, "D5"), p(1, "DA"));
    return view(1, 0, NT, 17, "CQ HA D6 D7 H6 H5", "",
        new CardFriend(card("SA")), new RevealedFriend(new Seat(1)),
        List.of(first, request, promotion, regain), List.of());
  }


  private static PublicTrick jokerEntry() {
    return row(2, NT, p(0, "H2"), p(1, "HJ"), p(2, "JK"), p(3, "H3"), p(4, "H5"));
  }

  private static PublicTrick mightyOpening() {
    return row(1, NT, p(0, "SA"), p(1, "S2"), p(2, "S3"), p(3, "S4"), p(4, "S5"));
  }

  private static mighty.game.observation.View afterEntry(PublicTrick opening, String own) {
    return view(2, 0, NT, 17, own, "", JOKER, new RevealedFriend(new Seat(2)),
        List.of(opening, jokerEntry()), List.of());
  }
}
