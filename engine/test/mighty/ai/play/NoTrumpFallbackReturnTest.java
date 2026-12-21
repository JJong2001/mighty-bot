package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.preparation.PreparationPlan;
import mighty.ai.play.friend.FriendStrategy;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.round.RoundSettlement;
import mighty.model.*;
import org.junit.jupiter.api.Test;

class NoTrumpFallbackReturnTest {
  private static final Trump NT = Trump.NO_TRUMP;
  private static final Bid CONTRACT = new Bid(17, NT);
  private static final Seat DECLARER = new Seat(0);
  private static final Seat FRIEND = new Seat(1);
  private static final CardFriend MIGHTY = new CardFriend(card("SA"));

  @Test void returnsAnUnopenedSuitWhenTheCallSuitIsVoidAndTheOldSuitIsBlocked() {
    var v = afterFriendWin(false);
    var facts = new PlayFacts(v);
    assertEquals(card("D6"), new FriendStrategy().choose(v, facts, facts.legalActions()).action().card());
  }

  @Test void doesNotDiscardTheFriendsActualPromotedClubWinner() {
    var v = afterFriendWin(true);
    var facts = new PlayFacts(v);
    assertEquals(card("CJ"), new FriendStrategy().choose(v, facts, facts.legalActions()).action().card());
  }

  @Test void recoversOnTheActualBoardWithoutSpendingTheDeclarersJokerOnClubs() {
    var own = parsed("S5 DA DK H2 H8 HA C4 CK CA JK");
    var kitty = parsed("H5 H9 D3");
    var opponents = parsed("SA SK S4 S6 D6 CJ C9 C7 C3 C2 S8 S10 D2 D5 D7 H4 H10 HQ C5 C8 "
        + "S7 S9 D4 DQ H6 H7 HJ C6 C10 CQ S2 S3 SJ SQ D8 D9 D10 DJ H3 HK");
    var round = PreparedRoundEvaluator.createRound(own, CONTRACT, kitty, opponents,
        List.of(new PublicBid(FRIEND, new BidOffer(new Bid(17, Trump.CLUB))),
            new PublicBid(DECLARER, new BidOffer(CONTRACT))));
    round.takeKitty(DECLARER);
    var plan = new PreparationPlan(CONTRACT, parsed("C4 D3 S5"), MIGHTY, "diagnostic candidate",
        Optional.of((StandardCard) card("CA")), Optional.empty(), Optional.empty(), Optional.of(Suit.HEART));
    PreparedRoundEvaluator.applyPreparation(round, plan);
    var result = RoundService.strategic().playToEnd(round);
    var returned = round.history().get(4);
    assertEquals(FRIEND, returned.leader());
    assertEquals(card("D6"), returned.cards().get(0).action().card());
    assertEquals(DECLARER, returned.winner());
    assertTrue(returned.cards().stream().noneMatch(p -> p.action().card() == Joker.INSTANCE));
    assertEquals(20, result.teamPoints());
    var balances = new HashMap<Seat, Integer>();
    for (int seat = 0; seat < 5; seat++) balances.put(new Seat(seat), 40);
    assertEquals(44, RoundSettlement.settle(result, false, balances, 0, new Random(123)).net(DECLARER));
  }

  private static View afterFriendWin(boolean queenGone) {
    var history = List.of(
        row(1, NT, p(0,"CA"), p(1,"C9"), p(2,"C5"), p(3,"C6"), p(4,"S3")),
        row(2, NT, p(0,"CK"), p(1,"C7"), p(2,"C8"), p(3,queenGone?"CQ":"C10"), p(4,"S2")),
        row(3, NT, p(0,"H2"), p(1,"SA"), p(2,"H4"), p(3,"H6"), p(4,"H3")),
        row(4, NT, p(1,"SK"), p(2,"S8"), p(3,"S7"), p(4,"SJ"), p(0,"H5")));
    return view(1, 0, NT, 17, "S4 S6 D6 CJ C2 C3", "", MIGHTY,
        new RevealedFriend(FRIEND), history, List.of());
  }

  private static List<Card> parsed(String x) {
    return Arrays.stream(x.split(" ")).map(PlayTestFixture::card).map(c -> (Card)c).toList();
  }
}
