package mighty.benchmark;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.*;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Offline audit. Ground truth is used only for scoring and fixture construction. */
public class OwnershipCalibration {
  public static void main(String[] args) {
    boolean exportBurial = Arrays.asList(args).contains("burial");
    boolean control = Arrays.asList(args).contains("control");
    if (exportBurial) System.out.println("seed,card");
    else System.out.println("seed,group,trump,trick,observer,card,kind,p,hit,guaranteed,leader");
    int n = Integer.parseInt(args[0]);
    for (int seed = 0; seed < n; seed++) {
      var trump = Trump.values()[control ? seed % 4 : (seed / 2) % 5];
      boolean selected = control || seed % 2 == 1;
      var deck = new ArrayList<>(DeckFactory.create());
      var random = new Random((control ? 90000L : 70000L) + seed);
      do {
        Collections.shuffle(deck, random);
      } while ((selected && !strong(deck.subList(0, 10), trump))
          || (control && deck.subList(50, 53).stream()
              .anyMatch(c -> c instanceof StandardCard s && trump.matches(s.suit()))));
      var kitty = deck.subList(50, 53);
      if (exportBurial) {
        for (var card : kitty) System.out.println(seed + "," + card.toCode());
        continue;
      }
      var round = PreparedRoundEvaluator.createRound(deck.subList(0, 10),
          new Bid(16, trump), kitty, deck.subList(10, 50));
      var me = new Seat(0);
      round.takeKitty(me);
      round.discard(me, kitty);
      round.chooseFriend(me, new CardFriend(deck.get(10)));
      var policy = new RulePlayPolicy();
      for (int turn = 0; turn < 50; turn++) {
        var v = round.currentView();
        int trick = turn / 5 + 1;
        if (trick == 3 || trick == 6 || trick == 9) {
          var facts = new PlayFacts(v);
          String prefix = seed + "," + (control ? "control" : selected ? "selected" : "random") + "," + trump
              + "," + trick + "," + v.self().index() + ",";
          for (var card : facts.cards().trumps().outside())
            score(prefix, deck, card, facts.cards().trumps().ownerProbabilities(card, facts), facts, "trump");
          if (!v.hand().contains(Joker.INSTANCE) && !v.publicCardHistory().hasBeenPlayed(Joker.INSTANCE)) {
            var belief = facts.joker();
            // Relative weights have no burial bucket. Score only conditional on a live joker.
            if (!kitty.contains(Joker.INSTANCE))
              score(prefix, deck, Joker.INSTANCE, belief.relativeWeights(), facts,
                  belief.normalNoTrumpAssumption() ? "jokerNT" : "joker");
          }
        }
        round.play(new PublicPlay(v.self(), policy.choose(v)));
      }
      if (round.result().isEmpty()) throw new AssertionError(seed);
    }
  }

  static boolean strong(List<Card> hand, Trump trump) {
    if (trump == Trump.NO_TRUMP)
      return hand.contains(Joker.INSTANCE) && hand.stream()
          .filter(c -> c instanceof StandardCard s && s.rank() == Rank.ACE).count() >= 2;
    return hand.stream().filter(c -> c instanceof StandardCard s && trump.matches(s.suit())).count() >= 5;
  }

  static void score(String prefix, List<Card> deck, Card card, Map<Seat,Double> weights,
      PlayFacts facts, String kind) {
    if (weights.isEmpty()) return;
    double scale = kind.equals("trump") ? 1 : weights.values().stream().mapToDouble(x -> x).sum();
    double best = Collections.max(weights.values());
    if (best <= 0 || scale <= 0) throw new AssertionError(prefix);
    // Keep every tied maximum, scoring each seat separately.
    for (var e : weights.entrySet()) {
      if (e.getValue() != best) continue;
      var seat = e.getKey();
      boolean certain = facts.locations().guaranteedInHand(seat, card);
      int hit = deck.indexOf(card) / 10 == seat.index() ? 1 : 0;
      if (certain && hit == 0) throw new AssertionError(prefix + card);
      System.out.println(prefix + card.toCode() + "," + kind + "," + best / scale + ","
          + hit + "," + certain + "," + seat.index());
    }
  }
}
