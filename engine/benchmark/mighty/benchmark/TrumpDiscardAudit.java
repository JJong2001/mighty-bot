package mighty.benchmark;

import java.util.*;
import mighty.ai.preparation.*;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.observation.DiscardView;
import mighty.model.*;

public class TrumpDiscardAudit {
  static long count(List<Card> hand, Trump trump) {
    return hand.stream().filter(c -> c instanceof StandardCard s && trump.matches(s.suit())).count();
  }

  public static void main(String[] args) {
    boolean live = args[0].equals("live") || args[0].equals("exceptions");
    boolean repeat = args[0].equals("repeat");
    boolean recheck = args[0].equals("recheck");
    boolean full = args[0].equals("full") || repeat || recheck;
    int[] cases = {291, 446, 828, 1495, 115, 134, 154};
    System.out.println("seed,bid,finalBid,before,afterKitty,originalBuried,finalBuried,hand,discard");
    for (int run = 0; run < Integer.parseInt(args[1]); run++) {
      int i = repeat ? 8 : recheck ? cases[run] : run;
      boolean longSuit = args[0].equals("long") || args[0].equals("exceptions") || (recheck && run >= 4);
      if (args[0].equals("exceptions") && !Set.of(115, 134, 154).contains(i)) continue;
      var deck = new ArrayList<>(DeckFactory.create());
      var random = new Random((longSuit ? 150000L : full && !recheck ? 160000L : 130000L) + i);
      var trump = Trump.values()[i % 4];
      do {
        Collections.shuffle(deck, random);
      } while (count(deck.subList(0, 10), trump) < (longSuit ? 8 : 5));
      var bid = new Bid(15 + (i / 4) % 3, trump);
      var hand = deck.subList(0, 13);
      var view = new DiscardView(new Seat(0), bid, hand);
      var plan = live ? new PreparationPlanner().choose(view) : null;
      var end = live ? plan.contract() : bid;
      var discarded = live ? plan.discarded() : full ? List.<Card>of() : new RuleDiscardPolicy().choose(view);
      if (repeat) System.err.println("fixed " + codes(new RuleDiscardPolicy().choose(view)));
      if (full) {
        var round = mighty.ai.evaluation.PreparedRoundEvaluator.createRound(
            hand.subList(0, 10), bid, hand.subList(10, 13), deck.subList(13, 53));
        var prep = new mighty.application.round.RoundPreparation(
            new PreparationPlanner(), new RuleFriendPolicy());
        var me = new Seat(0);
        prep.beforeKitty(round, b -> round.reviseContract(me, b));
        round.takeKitty(me);
        prep.discard(round, b -> round.reviseContract(me, b), cards -> round.discard(me, cards));
        discarded = round.friendView(me).discardedCards();
        prep.chooseFriend(round, b -> round.reviseContract(me, b), f -> round.chooseFriend(me, f));
        end = round.contract();
        if (repeat || recheck) System.err.println(round.contractHistory() + " " + round.currentView().friendSelection());
      }
      System.out.println(i + "," + bid.points() + trump.name() + "," + end.points() + end.trump().name()
          + "," + count(hand.subList(0, 10), trump) + "," + count(hand, trump)
          + "," + count(discarded, trump) + "," + count(discarded, end.trump())
          + "," + codes(hand) + "," + codes(discarded));
    }
  }

  static String codes(List<Card> hand) {
    return String.join(" ", hand.stream().map(Card::toCode).toList());
  }
}
