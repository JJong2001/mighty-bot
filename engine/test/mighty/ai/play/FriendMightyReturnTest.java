package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.play.friend.FriendStrategy;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.model.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FriendMightyReturnTest {

  @ParameterizedTest
  @ValueSource(ints = {17, 20})
  void singleTrumpFriendLeavesMightyTimingToDeclarer(int points) {
    var v = view(1, 0, Trump.SPADE, points, "D2 D7 D8 H3 H6 HK C3 CQ", "",
        new CardFriend(card("SA")), new RevealedFriend(new Seat(1)),
        List.of(row(1, Trump.SPADE, p(0, "DK"), p(1, "D3"), p(2, "D4"), p(3, "D5"), p(4, "D6")),
            row(2, Trump.SPADE, p(0, "S3"), p(1, "SA"), p(2, "S5"), p(3, "S6"), p(4, "S7"))),
        List.of());
    var facts = new PlayFacts(v);
    var choices = FriendStrategy.leadCandidates(v, facts, facts.legalActions());
    assertFalse(choices.isEmpty());
    assertTrue(choices.stream().noneMatch(a -> ((StandardCard) a.card()).suit() == Suit.DIAMOND));
    assertTrue(choices.contains(new RulePlayPolicy().choose(v)));
  }
}
