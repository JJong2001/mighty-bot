package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.game.Seat;
import mighty.game.action.JokerFollow;
import mighty.game.action.JokerLead;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.Suit;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class D08R2MightyJokerRotationTest {
  private static final Seat SELF = new Seat(0);
  private static final String FLAG = NoTrumpMightyJokerRotation.OPTION;
  private static final Bid NT = new Bid(16, Trump.NO_TRUMP);

  @Test void actualSeedRecoversWithMightyThenDirectsJokerInBothModes() {
    for (boolean trial : List.of(false, true)) {
      var baseline = seed();
      withFlag(false, () -> assertInstanceOf(JokerFollow.class, choose(baseline, trial)));
      withFlag(true, () -> {
        var round = seed();
        var mighty = choose(round, trial);
        assertEquals(card("SA"), mighty.card());
        round.play(new PublicPlay(SELF, mighty));
        assertEquals(new JokerLead(Suit.CLUB), choose(round, trial));
      });
    }
  }

  @Test void doesNotForceJokerIfNoBlockerOrNoJokerAvailable() {
    withFlag(true, () -> {
      var first = row(1, Trump.NO_TRUMP, p(0,"C4"), p(1,"CA"), p(2,"CK"), p(3,"C2"), p(4,"C7"));
      var finish = row(2, Trump.NO_TRUMP, p(1,"H3"),p(2,"H8"),p(3,"H2"),p(4,"HA"),p(0,"SA"));
      var promoted = view(0,0,Trump.NO_TRUMP,16,"JK CQ C10 C9 C8 C6 C5 D6","H10 H4 H5",
          SpecialFriend.FIRST_TRICK,new mighty.game.friend.RevealedFriend(new Seat(1)),
          List.of(first,finish),List.of());
      var facts = new PlayFacts(promoted);
      assertTrue(NoTrumpMightyJokerRotation.choose(promoted, facts, facts.legalActions()).isEmpty());

      var redundant = new PlayDecision(new JokerLead(Suit.CLUB), "obsolete development plan");
      var cash = NoTrumpMightyJokerRotation.preserveAfterPromotion(
          promoted, facts, facts.legalActions(), redundant);
      assertEquals(card("CQ"), cash.orElseThrow().action().card());
      var absent = view(0,0,Trump.NO_TRUMP,16,"D7 CQ C10 C9 C8 C6 C5 D6","H10 H4 H5",
          SpecialFriend.FIRST_TRICK,new mighty.game.friend.RevealedFriend(new Seat(1)),
          List.of(first,finish),List.of());
      facts = new PlayFacts(absent);
      assertTrue(NoTrumpMightyJokerRotation.choose(absent, facts, facts.legalActions()).isEmpty());
    });
  }

  static RoundState seed() {
    var deck = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck, new Random(2076122314L));
    var r = PreparedRoundEvaluator.createRound(deck.subList(0,10),NT,deck.subList(10,13),
        deck.subList(13,53),List.of(new PublicBid(SELF,new BidOffer(NT))));
    r.takeKitty(SELF);
    r.discard(SELF, mighty.data.CardParser.parseList("H10 H4 H5"));
    r.chooseFriend(SELF, SpecialFriend.FIRST_TRICK);
    List.of(p(0,"C4"),p(1,"CA"),p(2,"C3"),p(3,"C2"),p(4,"C7"),
        p(1,"H3"),p(2,"H8"),p(3,"H2"),p(4,"HA")).forEach(r::play);
    return r;
  }

  private static mighty.game.action.Action choose(RoundState round, boolean trial) {
    var policy = new RulePlayPolicy();
    return trial ? policy.chooseForContractTrial(round.currentView()) : policy.choose(round.currentView());
  }

  private static void withFlag(boolean enabled, Runnable assertions) {
    var old = System.getProperty(FLAG);
    try {
      System.setProperty(FLAG, Boolean.toString(enabled));
      assertions.run();
    } finally {
      if (old == null) System.clearProperty(FLAG); else System.setProperty(FLAG, old);
    }
  }
}
