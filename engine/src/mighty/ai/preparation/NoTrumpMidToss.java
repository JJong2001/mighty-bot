package mighty.ai.preparation;

import java.util.*;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.rule.Rules;
import mighty.model.*;

/** Bounded candidate generation. Structure admits a route to replay, never credits a friend win. */
final class NoTrumpMidToss {
  static final String OPTION = "mighty.experimental.noTrumpMidToss";
  private static final Trump NT = Trump.NO_TRUMP;
  private static final StandardCard MIGHTY = Rules.mighty(NT);
  private static final int MIN_SELF_CONTROLLED_ROUNDS = 2;

  private NoTrumpMidToss() {}

  static boolean isEnabled() {
    return Boolean.parseBoolean(System.getProperty(OPTION, "true"));
  }

  static Optional<PreparationPlan> candidate(DiscardView view) {
    int points = view.contract().points();
    if (view.contract().trump() != NT || points < 16 || points >= Bid.MAX_POINTS
        || view.hand().contains(MIGHTY) || !view.hand().contains(Joker.INSTANCE)) return Optional.empty();

    // Use the last suit offer per seat; it is evidence, not a seat or card assignment.
    var offers = new LinkedHashMap<mighty.game.Seat, Bid>();
    for (var entry : view.auction()) {
      if (!entry.seat().equals(view.self()) && entry.action() instanceof BidOffer offer)
        offers.put(entry.seat(), offer.bid());
    }
    var signals = new EnumMap<Suit, Integer>(Suit.class);
    for (var offer : offers.values()) {
      if (offer.points() < 16 || offer.trump() == NT || !Rules.mighty(offer.trump()).equals(MIGHTY)) continue;
      PublicContractHistory.suitOf(offer.trump())
          .ifPresent(suit -> signals.merge(suit, offer.points(), Math::max));
    }
    if (signals.isEmpty()) return Optional.empty();

    var all = view.hand().stream().sorted(Comparator.comparing(Card::toCode)).toList();
    // Avoid the discard search entirely when the held cards cannot form even a broad outline.
    // An opposing bid says where help could be, not which missing honors it has.
    // Require a real uninterrupted sweep before the discard, not tops created by burying blockers.
    signals.keySet().removeIf(s -> DiscardLine.analyze(s, NT, all, List.of()).tops()
        < MIN_SELF_CONTROLLED_ROUNDS);
    if (signals.isEmpty()
        || Arrays.stream(Suit.values()).noneMatch(s -> recoveryShape(all, s))) return Optional.empty();
    if (Arrays.stream(Suit.values()).anyMatch(s -> DiscardLine.analyze(s, NT, all, List.of()).tops() >= 4))
      return Optional.empty();
    var plans = new ArrayList<Trial>();
    for (int i = 0; i < all.size(); i++) for (int j = i+1; j < all.size(); j++)
      for (int k = j+1; k < all.size(); k++) {
        var buried = List.of(all.get(i), all.get(j), all.get(k));
        if (buried.contains(Joker.INSTANCE) || all.contains(Rules.gun(NT)) && buried.contains(Rules.gun(NT))) continue;
        var held = all.stream().filter(c -> !buried.contains(c)).toList();
        var lines = Arrays.stream(Suit.values()).map(s -> DiscardLine.analyze(s, NT, held, buried)).toList();
        // A self-running long suit remains the baseline, not a mandatory handoff.
        if (lines.stream().anyMatch(l -> l.tops() >= 4 && l.tops() == l.size())) continue;
        for (var line : lines) {
          if (!signals.containsKey(line.suit()) || line.tops() < MIN_SELF_CONTROLLED_ROUNDS
              || line.outside().isEmpty() || line.loose() > 1) continue;
          for (var main : lines) {
            if (main == line || !recoveryShape(held, main.suit())
                || main.size() <= main.tops()) continue;
            int loose = lines.stream().mapToInt(DiscardLine::loose).sum();
            int outsideLoss = lines.stream().filter(l -> l != main && l != line)
                .mapToInt(DiscardLine::loose).sum();
            var plan = new PreparationPlan(view.contract(), buried, new CardFriend(MIGHTY),
                PreparationPlan.MID_TOSS, Optional.of(line.high()), Optional.empty(), Optional.empty(),
                Optional.of(main.suit()));
            plans.add(new Trial(plan, outsideLoss, loose, main.size(),
                Math.min(line.tops(), 3), signals.get(line.suit()),
                buried.stream().mapToInt(Card::points).sum()));
          }
        }
      }
    return plans.stream().min(Comparator.comparingInt(Trial::outsideLoss)
        .thenComparingInt(Trial::loose)
        .thenComparing(Comparator.comparingInt(Trial::prepared).reversed())
        .thenComparing(Comparator.comparingInt(Trial::main).reversed())
        .thenComparing(Comparator.comparingInt(Trial::signal).reversed())
        .thenComparing(Comparator.comparingInt(Trial::buriedPoints).reversed()))
        .map(Trial::plan);
  }

  private static boolean recoveryShape(List<Card> held, Suit suit) {
    var ace = new StandardCard(suit, Rank.ACE);
    return !ace.equals(MIGHTY) && held.contains(ace) && held.stream().anyMatch(c ->
        c instanceof StandardCard s && s.suit() == suit && s.points() == 0
            && !s.equals(Rules.gun(NT)));
  }

  private record Trial(PreparationPlan plan, int outsideLoss, int loose, int main, int prepared,
      int signal, int buriedPoints) {}
}
