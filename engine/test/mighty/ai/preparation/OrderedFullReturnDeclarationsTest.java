package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.StandardCard;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

final class OrderedFullReturnDeclarationsTest {
  private static final Bid AWARD = new Bid(16, Trump.NO_TRUMP);
  private static final Bid FULL = new Bid(20, Trump.NO_TRUMP);
  private static final Bid HEART = new Bid(20, Trump.HEART);
  private static final Bid SPADE = new Bid(20, Trump.SPADE);
  private static final Seat SELF = new Seat(0);
  private static final String FLAG = OrderedFullReturnDeclarations.PROPERTY;

  private static StandardCard card(String text) {
    return (StandardCard) CardParser.parse(text);
  }

  private static PreparationPlan plan(Bid contract, String entry) {
    return new PreparationPlan(contract, CardParser.parseList("DQ C9 C4"),
        new CardFriend(card("HK")), "D14",
        Optional.of(card("CA")), Optional.of(card(entry))).withExactFriend();
  }

  private static DiscardView view(Bid bid) {
    return new DiscardView(SELF, bid, CardParser.parseList("SA SK S9 HA HQ H4 CA C9 C4 JK DQ HJ H8"));
  }

  private static void withFlag(boolean enabled, Runnable task) {
    var old = System.getProperty(FLAG);
    try {
      System.setProperty(FLAG, Boolean.toString(enabled));
      task.run();
    } finally {
      if (old == null) System.clearProperty(FLAG);
      else System.setProperty(FLAG, old);
    }
  }

  @Test void d14L2PublishesThePrimaryBeforeTheFallbackInTheLiveAndTrialPreparationPath() {
    withFlag(true, () -> {
      var v = view(AWARD);
      var p = plan(FULL, "H4");
      assertEquals(List.of(HEART, SPADE, FULL),
          PreparationDeclarations.discardDeclarations(v, AWARD, List.of(AWARD), p));
      var first = CardParser.parseList("SA SK S9 HA HQ H4 CA C9 C4 JK");
      var kitty = CardParser.parseList("DQ HJ H8");
      var pool = DeckFactory.create().stream().filter(c -> !first.contains(c) && !kitty.contains(c)).toList();
      var round = PreparedRoundEvaluator.createRound(first, AWARD, kitty, pool);
      round.takeKitty(SELF);
      var resolved = PreparedRoundEvaluator.resolvePreparation(round, p);
      assertEquals(List.of(HEART, SPADE, FULL), resolved.beforeDiscard());
      assertEquals(List.of(), resolved.afterDiscard());
      assertEquals(List.of(AWARD, HEART, SPADE, FULL), round.contractHistory());
      assertEquals(p.friend(), round.friendSelection().orElseThrow());
    });
  }

  @Test void keepsPriorDifferentPublicRequestAndDoesNotSignalBelowFull() {
    withFlag(true, () -> {
      var declarations = PreparationDeclarations.discardDeclarations(view(SPADE), AWARD, List.of(AWARD, SPADE),
          plan(FULL, "H4"));
      assertFalse(declarations.contains(HEART));
      var nt17 = new Bid(17, Trump.NO_TRUMP);
      assertEquals(List.of(nt17), PreparationDeclarations.discardDeclarations(
          view(AWARD), AWARD, List.of(AWARD), plan(nt17, "H4")));
    });
  }

  @Test void neitherOffNorUnrelatedEntryCreatesNewOrderedSignal() {
    withFlag(false, () -> assertNotEquals(List.of(HEART, SPADE, FULL),
        PreparationDeclarations.discardDeclarations(view(AWARD), AWARD, List.of(AWARD), plan(FULL, "H4"))));
    withFlag(true, () -> assertNotEquals(List.of(HEART, SPADE, FULL),
        PreparationDeclarations.discardDeclarations(view(AWARD), AWARD, List.of(AWARD), plan(FULL, "S9"))));
  }
}
