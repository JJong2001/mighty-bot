package mighty.benchmark;

import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.play.*;
import mighty.ai.preparation.*;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Single-threaded, isolated benchmark. Only the scorer sees the deal. */
public final class WeightReplay {
  private static int mode;
  public static double weight(int id, double original) {
    return mode == id ? (id == 1 ? 0 : 1) : original;
  }

  static double error(Map<Seat, Double> p, int owner) {
    double sum = 0, loss = 0;
    for (int i = 0; i < 6; i++) {
      double v = i == 5 ? 1 - sum : p.getOrDefault(new Seat(i), 0.0);
      sum += v;
      loss += Math.pow(v - (i == owner ? 1 : 0), 2);
    }
    return loss;
  }

  public static void main(String[] args) {
    if (!Boolean.getBoolean("audit.isolated")) throw new IllegalStateException("Use weight-review.ps1");
    System.out.println("seed,mode,n,brierSum,first,points,chips,back");
    var me = new Seat(0);
    var chips = new HashMap<Seat,Integer>();
    for (int i = 0; i < 5; i++) chips.put(new Seat(i), 40);
    for (int offset : List.of(0, 10000)) for (int j = 0; j < Integer.parseInt(args[0]); j++) {
      int seed = offset + j;
      for (boolean nt : List.of(false,true)) {
        var deck = new ArrayList<>(DeckFactory.create());
        var random = new Random(130000L + seed);
        var trump = nt ? Trump.NO_TRUMP : Trump.values()[seed % 4];
        do Collections.shuffle(deck, random);
        while (!nt && TrumpDiscardAudit.count(deck.subList(0,10), trump) < 5);
        var bid = new Bid(15 + seed / 4 % 3, trump);
        mode = 0;
        var setup = PreparedRoundEvaluator.createRound(deck.subList(0,10), bid,
            deck.subList(10,13), deck.subList(13,53));
        setup.takeKitty(me);
        var buried = new RuleDiscardPolicy().choose(setup.discardView(me));
        setup.discard(me, buried);
        var friend = new RuleFriendPolicy().choose(setup.friendView(me));
        var line = new ArrayList<PublicPlay>();
        var losses = new double[7];
        int n = 0;
        for (int id : nt ? new int[]{0,6} : new int[]{0,1,2,3,4,5}) {
          var round = PreparedRoundEvaluator.createRound(deck.subList(0,10), bid,
              deck.subList(10,13), deck.subList(13,53));
          round.takeKitty(me);
          round.discard(me, buried);
          round.chooseFriend(me, friend);
          var policy = new RulePlayPolicy();
          int first = 0;
          for (int t = 0; t < 50; t++) {
            var view = round.currentView();
            if (id == 0 && !view.self().equals(me) && (t / 5 + 1) % 3 == 0) {
              var facts = new PlayFacts(view);
              List<? extends Card> cards = nt ? List.of(Joker.INSTANCE) : facts.cards().trumps().outside();
              for (var card : cards) {
                if (facts.locations().possibleHolders(card).size() < 2) continue;
                int index = deck.indexOf(card);
                int owner = buried.contains(card) ? 5 : index < 13 ? 0 : 1 + (index-13)/10;
                for (int k = 0; k <= 6; k++) {
                  if (k != 0 && (k == 6) != nt) continue;
                  mode = k;
                  var f = new PlayFacts(view);
                  var p = nt ? new HashMap<>(f.joker().relativeWeights())
                      : f.cards().trumps().ownerProbabilities((StandardCard) card, f);
                  double sum = p.values().stream().mapToDouble(Double::doubleValue).sum();
                  if (nt && sum > 0) p.replaceAll((s,v) -> v/sum);
                  losses[k] += error(p,owner);
                }
                n++;
                mode = 0;
              }
            }
            mode = id;
            var play = new PublicPlay(view.self(), policy.choose(view));
            if (id == 0) line.add(play);
            else if (first == 0 && !line.get(t).equals(play)) first = t + 1;
            round.play(play);
          }
          var r = round.result().orElseThrow();
          int net = RoundSettlement.settle(r,false,chips,0,new Random(seed)).ordinary().get(me);
          System.out.println((nt ? "N" : "T") + seed + "," + id + "," + n + "," + losses[id]
              + "," + first + "," + r.teamPoints() + "," + net + "," + (r.teamPoints() <= bid.points()-10));
        }
      }
    }
  }
}
