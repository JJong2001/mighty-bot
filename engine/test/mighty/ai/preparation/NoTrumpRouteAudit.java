package mighty.ai.preparation;

import java.util.*;
import mighty.ai.bidding.BiddingHand;
import mighty.ai.planning.NoTrumpOpeningPlanner;
import mighty.ai.planning.distribution.*;
import mighty.data.CardParser;
import mighty.game.friend.*;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.model.*;

/** Reproducible long-suit examples. The last three removed cards are fixed across cases. */
public final class NoTrumpRouteAudit {
  public static void main(String[] args) {
    var buried = CardParser.parseList("C2 C4 H2");
    String[] lines = "AK8752 AQ8752 AJT752 KQ8752 KJ8752 QJT752 Q98752 KT852 KT98752 AQ852 AT98752 KT9872 KT9872 KT9872 KT9872 KT9872".split(" ");
    for (int i = 0; i < lines.length; i++) {
      char id = (char) ('A' + i);
      var cards = new ArrayList<Card>();
      for (char rank : lines[i].toCharArray()) cards.add(CardParser.parse("D" + rank));
      boolean weak = args.length > 3 && args[3].equals("weak");
      if (weak && "ABCDEFGL".indexOf(id) < 0) continue;
      cards.addAll(CardParser.parseList(weak ? "SA HA H4 C6" : switch (id) {
        case 'H','J' -> "SA HA HK CA CK";
        case 'I','K' -> "SA HA CA";
        case 'M' -> "JK HA HK CA";
        case 'N','O','P' -> "SA JK HA CA";
        default -> "SA HA HK CA";
      }));
      var hand = BiddingHand.from(cards);
      Card friend = CardParser.parse(switch (id) {
        case 'M' -> "SA";
        case 'N' -> "DA";
        case 'P' -> "DK";
        default -> "JK";
      });
      var plan = NoTrumpOpeningPlanner.forCandidate(hand, buried, friend, 0, List.of());
      var dist = id == 'O' ? NoTrumpDistributionEvaluator.evaluateSolo(hand, buried)
          : NoTrumpDistributionEvaluator.evaluate(hand, buried, friend);
      var selection = id == 'O' ? SpecialFriend.NONE : plan.selection();
      System.out.printf("%c %s %d %d %s%n", id, selection, dist.seventeenWins(), dist.twentyWins(),
          dist.lineStats());
      if (args.length == 0 || !args[0].contains(String.valueOf(id))) continue;
      boolean low = args.length > 2 && args[2].equals("15");
      var award = low ? new Bid(15, Trump.NO_TRUMP) : new Bid(16, Trump.DIAMOND);
      var bids = low ? List.of(award, new Bid(17, Trump.DIAMOND))
          : List.of(award, new Bid(17, Trump.NO_TRUMP), new Bid(20, Trump.NO_TRUMP));
      for (var bid : bids) {
        var random = new Random(20261216);
        var results = new ArrayList<LineRiskAudit.Result>();
        boolean direct = id == 'M' || id == 'N' || id == 'P';
        var opening = (StandardCard) CardParser.parse(direct ? "D2" : cards.contains(CardParser.parse("HK")) ? "HK" : "HA");
        var option = new PreparationPlan(bid, buried, selection, "SPECIAL", Optional.of(opening),
            direct || id == 'O' ? Optional.empty() : Optional.of((StandardCard) CardParser.parse("D2")));
        if (bid.trump() == Trump.DIAMOND) {
          var all = new ArrayList<>(cards);
          all.addAll(buried);
          var view = new mighty.game.observation.DiscardView(LineRiskAudit.SELF, award, all);
          var candidate = new DiscardPlanExplorer().explore(view, award).stream()
              .sorted(DiscardPlanExplorer.preference(view))
              .map(DiscardPlanExplorer.Candidate::plan).filter(p -> p.contract().equals(bid))
              .findFirst();
          if (candidate.isEmpty()) System.out.println("Screened out; forced matched plan " + bid);
          option = candidate.orElse(option);
        }
        for (int draw = 0; draw < Integer.parseInt(args[1]); draw++) {
          var pool = new ArrayList<>(DeckFactory.create());
          pool.removeAll(cards);
          pool.removeAll(buried);
          Collections.shuffle(pool, random);
          results.add(LineRiskAudit.play(cards, buried, pool, award, option, Suit.DIAMOND));
        }
        LineRiskAudit.report(id + " " + bid, results);
        System.out.println("backruns=" + results.stream().filter(r -> r.points() <= bid.points() - 10).count());
      }
    }
  }
}
