package mighty.ai.preparation;

import java.util.*;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.rule.Rules;
import mighty.model.*;

/** D13: a transfer to a named missing honor, not an assumed extra card in our hand. */
final class DeficitHonorFriend {
  static final String OPTION = "mighty.experimental.noTrumpDeficitHonorFriend";
  static final String REASON = "NO_TRUMP_DEFICIT_HONOR_FRIEND";
  private static final Trump NT = Trump.NO_TRUMP;
  private static final StandardCard MIGHTY = Rules.mighty(NT);

  private DeficitHonorFriend() {}

  static List<PreparationPlan> candidates(DiscardView view, PreparationPlan base) {
    var current = view.contract();
    var seen = view.hand();
    if (current.trump() != NT || current.points() < 16 || seen.size() != 13
        || !seen.contains(MIGHTY) || !seen.contains(Joker.INSTANCE)) return List.of();

    // Do not create a contract upgrade. Only compare staying or a no-trump
    // contract already approved by the ordinary preparation pipeline.
    var targets = new LinkedHashSet<Bid>();
    targets.add(current);
    // A different full-contract plan must not inherit another plan's
    // 20-point safety proof. D13 can compete at 20 only once 20NT is current.
    if (base.contract().trump() == NT && base.contract().points() < Bid.MAX_POINTS)
      targets.add(base.contract());
    var suitsByLongest = Arrays.stream(Suit.values()).filter(s ->
        seen.stream().filter(c -> c instanceof StandardCard a && a.suit() == s
            && !a.equals(MIGHTY)).count() >= 3).toList();
    if (suitsByLongest.isEmpty()) return List.of();

    var best = new LinkedHashMap<EntryKey, Trial>();
    for (int a=0; a<seen.size(); a++) for (int b=a+1; b<seen.size(); b++)
      for (int c=b+1; c<seen.size(); c++) {
        if (Thread.currentThread().isInterrupted())
          throw new java.util.concurrent.CancellationException();
        var buried = List.of(seen.get(a), seen.get(b), seen.get(c));
        if (buried.contains(MIGHTY) || buried.contains(Joker.INSTANCE)) continue;
        var kept = seen.stream().filter(card -> !buried.contains(card)).toList();
        var lines = Arrays.stream(Suit.values()).map(s -> DiscardLine.analyze(s, NT, kept, buried)).toList();
        int longest = lines.stream().mapToInt(DiscardLine::size).max().orElseThrow();
        for (var main : lines) {
          if (!suitsByLongest.contains(main.suit()) || main.size() < Math.max(3, longest)
              || !main.hasWater() || main.low().equals(Rules.gun(NT))) continue;
          var honor = missingHonor(main, seen).orElse(null);
          if (honor == null) continue;
          var opening = lines.stream().filter(l -> l.suit() != main.suit() && l.tops() > 0)
              .map(DiscardLine::high).max(Comparator.comparingInt((StandardCard sc) -> sc.rank().value())
                  .thenComparing(StandardCard::toCode)).orElse(null);
          if (opening == null) continue; // Preserve a real side tempo before asking the friend.
          int sideLoose = lines.stream().filter(l -> l != main).mapToInt(DiscardLine::loose).sum();
          int exposed = lines.stream().filter(l -> l != main).mapToInt(DiscardLine::exposedPoints).sum();
          int entryAlternatives = (int) main.held().stream().filter(card -> card.points() == 0).count();
          for (var target : targets) {
            var signal = base.contract().equals(target) ? base.publicReturn() : Optional.<Suit>empty();
            if (signal.isPresent() && !signal.get().equals(main.suit())) continue;
            var plan = new PreparationPlan(target, buried, new CardFriend(honor), REASON,
                Optional.of(opening), Optional.of(main.low()), signal).withExactFriend();
            var next = new Trial(plan, main.size(), main.runAfterSupport(), sideLoose, exposed,
                main.exposedPoints(), entryAlternatives, buried.stream().mapToInt(Card::points).sum(),
                lines.stream().filter(l -> l != main).flatMap(l -> l.held().stream())
                    .mapToInt(card -> card.rank().value()).sum());
            best.merge(new EntryKey(target,main.suit()),next,
                (old,n) -> ORDER.compare(old,n) <= 0 ? old : n);
          }
        }
      }
    // Bound the common replay pool. Only one candidate per already-approved contract.
    return targets.stream().flatMap(target -> best.entrySet().stream()
        .filter(e -> e.getKey().bid().equals(target)).map(Map.Entry::getValue).min(ORDER).stream())
        .map(Trial::plan).filter(p -> !sameOperation(p,base)).toList();
  }

  private static Optional<StandardCard> missingHonor(DiscardLine main, List<Card> seen) {
    if (main.outside().isEmpty()) return Optional.empty();
    var honor = main.outside().get(0);
    if (honor.rank().value() < Rank.QUEEN.value() || seen.contains(honor)) return Optional.empty();
    var lead = main.low();
    var retainedHonorCount = main.held().stream()
        .filter(c -> c.rank().value() >= Rank.TEN.value() && !c.equals(lead)).count();
    if (main.runAfterSupport() > main.tops() && retainedHonorCount >= 2
        && Math.abs(main.high().rank().value() - honor.rank().value()) <= 2) return Optional.of(honor);
    // A second outside honor may require the Joker to clear it. Admission
    // does not predict which seat has it, or credit a trick for the friend.
    if (main.size() >= 5 && retainedHonorCount >= 3 && main.outside().size() >= 2
        && main.outside().get(1).rank().value() >= Rank.QUEEN.value()
        && main.high().rank().value() >= honor.rank().value()-2) return Optional.of(honor);
    return Optional.empty();
  }

  private static boolean sameOperation(PreparationPlan a, PreparationPlan b) {
    return a.contract().equals(b.contract()) && Set.copyOf(a.discarded()).equals(Set.copyOf(b.discarded()))
        && a.friend().equals(b.friend()) && a.openingLead().equals(b.openingLead())
        && a.secondLead().equals(b.secondLead()) && a.publicReturn().equals(b.publicReturn());
  }

  private static final Comparator<Trial> ORDER = Comparator
      .comparingInt(Trial::sideLoose).thenComparingInt(Trial::sidePoints)
      .thenComparing(Comparator.comparingInt(Trial::mainLength).reversed())
      .thenComparing(Comparator.comparingInt(Trial::run).reversed())
      .thenComparing(Comparator.comparingInt(Trial::mainPoints).reversed())
      .thenComparing(Comparator.comparingInt(Trial::buriedPoints).reversed())
      .thenComparing(Comparator.comparingInt(Trial::entries).reversed())
      .thenComparing(Comparator.comparingInt(Trial::sideRanks).reversed());
  private record EntryKey(Bid bid, Suit suit) {}
  private record Trial(PreparationPlan plan, int mainLength, int run, int sideLoose, int sidePoints,
                       int mainPoints, int entries, int buriedPoints, int sideRanks) {}
}
