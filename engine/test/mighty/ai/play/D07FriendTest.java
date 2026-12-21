package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.ai.play.friend.D07Friend;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.model.Joker;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class D07FriendTest {
  @Test
  void keepsJokerWhenDeclarerAlreadyHasTheSecureTrick() {
    var history = List.of(row(1, Trump.NO_TRUMP, p(0,"DA"), p(1,"D3"), p(2,"D4"),
        p(3,"D5"), p(4,"D6")));
    var v = view(4, 0, Trump.NO_TRUMP, 17, "JK H3 S5 S8 D7 D8 S9 DJ DQ", "",
        new CardFriend(card("D6")), new RevealedFriend(new Seat(4)), history,
        List.of(p(0,"HA"), p(1,"H6"), p(2,"H7"), p(3,"H8")));
    var facts = new PlayFacts(v);
    var ordinary = facts.legalActions().stream().filter(a -> a.card() == Joker.INSTANCE)
        .findFirst().orElseThrow();
    var provisional = new PlayDecision(ordinary, "existing joker");
    var prior = System.getProperty(D07Friend.FLAG);
    try {
      System.clearProperty(D07Friend.FLAG);
      assertSame(provisional, D07Friend.adjust(v, facts, facts.legalActions(), provisional));
      System.setProperty(D07Friend.FLAG, "true");
      assertEquals(card("H3"), D07Friend.adjust(v, facts, facts.legalActions(), provisional)
          .action().card());
    } finally {
      if (prior == null) System.clearProperty(D07Friend.FLAG);
      else System.setProperty(D07Friend.FLAG, prior);
    }
  }

  @Test
  void penultimateJokerConfirmsContractThroughTheRealPolicy() {
    var history = List.of(
        row(1, Trump.NO_TRUMP, p(0,"SA"), p(1,"S4"), p(2,"S5"), p(3,"S6"), p(4,"S7")),
        row(2, Trump.NO_TRUMP, p(0,"SK"), p(1,"S8"), p(2,"S9"), p(3,"SJ"), p(4,"SQ")),
        row(3, Trump.NO_TRUMP, p(0,"DA"), p(1,"D4"), p(2,"D5"), p(3,"D6"), p(4,"D7")),
        row(4, Trump.NO_TRUMP, p(0,"DK"), p(1,"D8"), p(2,"D9"), p(3,"DJ"), p(4,"DQ")),
        row(5, Trump.NO_TRUMP, p(0,"CA"), p(1,"C4"), p(2,"C5"), p(3,"C6"), p(4,"C7")),
        row(6, Trump.NO_TRUMP, p(0,"CK"), p(1,"C8"), p(2,"C9"), p(3,"CJ"), p(4,"CQ")),
        row(7, Trump.NO_TRUMP, p(0,"HA"), p(1,"H3"), p(2,"H4"), p(3,"H5"), p(4,"H6")),
        row(8, Trump.NO_TRUMP, p(0,"HK"), p(1,"H7"), p(2,"H8"), p(3,"H9"), p(4,"HQ")));
    var hands = List.of("SA SK DA DK CA CK HA HK H2 S3",
        "S4 S8 D4 D8 C4 C8 H3 H7 HJ S10", "S5 S9 D5 D9 C5 C9 H4 H8 H10 D3",
        "S6 SJ D6 DJ C6 CJ H5 H9 S2 C2", "S7 SQ D7 DQ C7 CQ H6 HQ JK D2");
    var current = List.of(p(0,"H2"), p(1,"HJ"), p(2,"H10"), p(3,"S2"));
    var prior = System.getProperty(D07Friend.FLAG);
    try {
      System.setProperty(D07Friend.FLAG, "true");
      for (int points : List.of(17,18)) {
        var bid = new mighty.game.bidding.Bid(points, Trump.NO_TRUMP);
        var v = replay(bid, bid, new CardFriend(card("S7")), hands, "D10 C3 C10",
            history, current);
        var facts = new PlayFacts(v);
        assertTrue(facts.winningActions().stream().noneMatch(a -> a.card() != Joker.INSTANCE));
        assertEquals(15, v.context().captured(v.context().declarer()));
        var pass = facts.legalActions().stream().filter(a -> a.card().equals(card("D2")))
            .findFirst().orElseThrow();
        var baseline = new PlayDecision(pass, "baseline");
        if (points == 17) {
          assertEquals(Joker.INSTANCE, D07Friend.adjust(v, facts, facts.legalActions(), baseline)
              .action().card());
          var policy = new RulePlayPolicy();
          assertEquals(Joker.INSTANCE, policy.choose(v).card());
          assertEquals(Joker.INSTANCE, policy.chooseForContractTrial(v).card());
        } else {
          assertSame(baseline, D07Friend.adjust(v, facts, facts.legalActions(), baseline));
        }
      }
    } finally {
      if (prior == null) System.clearProperty(D07Friend.FLAG);
      else System.setProperty(D07Friend.FLAG, prior);
    }
  }

}
