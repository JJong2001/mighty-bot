package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.BidPass;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.ObservationFactory;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class LiveNoTrumpJokerCallTest {
  private static final Seat DECLARER = new Seat(0);
  private static final Bid CONTRACT = new Bid(17, Trump.NO_TRUMP);
  private final RulePlayPolicy policy = new RulePlayPolicy();

  @Test
  void keepsMightyUntilJokerCanBeUsedInTheOpen() {
    var round = round(11);
    advanceTo(round, 3, 0);
    var view = round.currentView();
    assertTrue(new PlayFacts(view).cards().outsideCards().contains(card("C3")));
    assertEquals(card("DK"), policy.choose(view).card());
    assertEquals(card("DK"), policy.chooseForContractTrial(view).card());
    advanceTo(round, 7, 0);
    assertEquals(card("JK"), policy.choose(round.currentView()).card());
  }

  @Test
  void stillPermitsMightyFirstWhenTheCallCardIsBuried() {
    var round = round(11);
    advanceTo(round, 3, 0);
    var view = round.currentView();
    var safe = ObservationFactory.create(view.self(),
        new DeclarerInfo(view.hand(), CardParser.parseList("C3 C9 H9")),
        view.contract(), view.friendSelection(), view.context(), view.trick());
    assertEquals(card("SA"), policy.choose(safe).card());
  }

  @Test
  void oppositionKeepsTheCallWhenClubSixHasTheSameTrickResult() {
    var round = round(18);
    advanceTo(round, 2, 3);
    var traces = new ArrayList<TurnTrace>();
    assertEquals(card("C6"), policy.recommend(round.currentView(), traces::add).action().card());
    assertTrue(traces.get(0).revisions().stream().anyMatch(r ->
        r.before().card().equals(card("C3")) && r.after().card().equals(card("C6"))));
  }

  private void advanceTo(RoundState round, int trick, int seat) {
    while (round.phase() == GamePhase.PLAY) {
      var view = round.currentView();
      if (view.trickNumber().value() == trick && view.self().index() == seat) return;
      round.play(new PublicPlay(view.self(), policy.choose(view)));
    }
    fail("재현 중 요청한 차례에 도달하지 못했습니다.");
  }

  private static RoundState round(long seed) {
    var hand = CardParser.parseList("D2 D7 D10 DJ DK HA S7 S9 SA JK");
    var buried = CardParser.parseList("H9 C7 C9");
    var pool = new ArrayList<>(DeckFactory.create());
    pool.removeAll(hand);
    pool.removeAll(buried);
    Collections.shuffle(pool, new Random(seed));
    var bids = new ArrayList<PublicBid>();
    bids.add(new PublicBid(DECLARER, new BidOffer(CONTRACT)));
    for (int i = 1; i < 5; i++) bids.add(new PublicBid(new Seat(i), BidPass.INSTANCE));
    var round = PreparedRoundEvaluator.createRound(hand, CONTRACT, buried, pool, List.copyOf(bids));
    round.takeKitty(DECLARER);
    round.discard(DECLARER, buried);
    round.chooseFriend(DECLARER, new CardFriend(card("DA")));
    return round;
  }
}
