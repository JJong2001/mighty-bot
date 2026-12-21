package mighty.ai.preparation;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Set;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.model.Trump;
import org.junit.jupiter.api.Test;

class NamedAcePromotionCandidateTest {
  private static final String FLAG = "mighty.experimental.noTrumpNamedAcePromotion";

  @Test
  void addsTheTwoBlockerNamedAceCandidateOnlyWhenEnabled() {
    var prior = System.getProperty(FLAG);
    var contract = new Bid(16, Trump.NO_TRUMP);
    var view = new DiscardView(new Seat(0), contract,
        CardParser.parseList("SA SJ DA HK H5 H4 CQ C8 C4 JK CJ C10 D8"));
    try {
      System.setProperty(FLAG, "false");
      assertFalse(hasCandidate(view, contract));
      System.setProperty(FLAG, "true");
      assertTrue(hasCandidate(view, contract));
    } finally {
      if (prior == null) System.clearProperty(FLAG);
      else System.setProperty(FLAG, prior);
    }
  }


  @Test
  void acceptedPromotionUsesMightyAndDoesNotSpendJokerAfterKingFalls() {
    var prior = System.getProperty(FLAG);
    try {
      System.setProperty(FLAG, "true");
      var seats = List.of(new Seat(0), new Seat(1), new Seat(2), new Seat(3), new Seat(4));
      var actor = seats.get(0);
      var order = mighty.game.PlayOrder.from(
          new mighty.game.TableLayout(mighty.game.GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
      var deck = new java.util.ArrayList<>(mighty.game.deal.DeckFactory.create());
      java.util.Collections.shuffle(deck, new java.util.Random(17501482L));
      var hands = new java.util.LinkedHashMap<Seat, List<mighty.model.Card>>();
      for (int i = 0; i < 5; i++) hands.put(seats.get(i), List.copyOf(deck.subList(i * 10, i * 10 + 10)));
      var contract = new Bid(16, Trump.NO_TRUMP);
      var round = mighty.game.round.RoundState.start(order,
          new mighty.game.bidding.BiddingResult(actor, contract), hands, List.copyOf(deck.subList(50, 53)), List.of());
      round.takeKitty(actor);
      var plan = new PreparationPlan(contract, CardParser.parseList("SJ D8 H4"), new CardFriend(CardParser.parse("CA")),
          "test accepted promotion", java.util.Optional.of((mighty.model.StandardCard) CardParser.parse("DA")),
          java.util.Optional.of((mighty.model.StandardCard) CardParser.parse("C4")));
      mighty.ai.evaluation.PreparedRoundEvaluator.applyPreparation(round, plan);
      var service = mighty.application.round.RoundService.strategic();
      while (round.history().size() < 3) service.advance(round);
      var third = round.history().get(2);
      assertTrue(third.cards().stream().anyMatch(p -> p.seat().equals(actor) && p.action().card().equals(CardParser.parse("SA"))), third::toString);
      assertTrue(third.cards().stream().anyMatch(p -> p.action().card().equals(CardParser.parse("CK"))));
      var next = new mighty.ai.play.RulePlayPolicy().chooseForContractTrial(round.currentView());
      assertNotEquals(mighty.model.Joker.INSTANCE, next.card());
    } finally {
      if (prior == null) System.clearProperty(FLAG);
      else System.setProperty(FLAG, prior);
    }
  }
  private static boolean hasCandidate(DiscardView view, Bid contract) {
    return new DiscardPlanExplorer().candidatesForContract(view, contract, contract).stream()
        .map(DiscardPlanExplorer.Candidate::plan)
        .anyMatch(p -> p.friend().equals(new CardFriend(CardParser.parse("CA")))
            && p.openingLead().filter(CardParser.parse("DA")::equals).isPresent()
            && p.secondLead().filter(CardParser.parse("C4")::equals).isPresent()
            && Set.copyOf(p.discarded()).equals(Set.copyOf(CardParser.parseList("SJ D8 H4"))));
  }
}
