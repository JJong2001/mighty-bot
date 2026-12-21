package mighty.ai.preparation;

import java.util.*;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.DiscardView;
import mighty.game.GamePhase;
import mighty.game.rule.Rules;
import mighty.model.*;

/** Admit executable named-ace entries to paired replay; do not credit hypothetical friend tricks. */
final class FriendEntryPlanning {
  static final String OPTION = "mighty.experimental.friendEntryPlanning";
  private static final Trump NT = Trump.NO_TRUMP;
  private static final StandardCard MIGHTY = Rules.mighty(NT);
  private static final String ENTRY = "NO_TRUMP_NAMED_ACE_ENTRY";

  private FriendEntryPlanning() {}

  static List<PreparationPlan> candidates(DiscardView view, List<Bid> history, PreparationPlan base) {
    if (base.contract().trump() != NT || history.isEmpty()
        || !view.hand().contains(MIGHTY) && !view.hand().contains(Joker.INSTANCE)) return List.of();
    var initial = view.hand();
    var burials = new ArrayList<List<Card>>();
    burials.add(base.discarded());
    // Restore just one ordinary access card from the existing plan. Preserve the rest unless
    // the restored card yields a realizable plan. Existing complete run/solo choices stay in base.
    for (var restored : base.discarded()) {
      if (!(restored instanceof StandardCard entry) || entry.equals(MIGHTY)) continue;
      var ace = new StandardCard(entry.suit(), Rank.ACE);
      if (ace.equals(MIGHTY) || initial.contains(ace)) continue;
      for (var removed : initial) {
        if (!(removed instanceof StandardCard other) || other.equals(MIGHTY)
            || base.discarded().contains(other) || other.equals(Rules.gun(NT))) continue;
        var mud = new ArrayList<>(base.discarded());
        mud.set(mud.indexOf(restored), removed);
        burials.add(List.copyOf(mud));
      }
    }
    var preferred = PublicContractHistory.fullNoTrumpReturns(history).stream().findFirst();
    Trial side = null;
    Trial mainEntry = null;
    for (var mud : burials) {
      var held = initial.stream().filter(c -> !mud.contains(c)).toList();
      var lines = Arrays.stream(Suit.values()).map(s -> DiscardLine.analyze(s, NT, held, mud)).toList();
      for (var target : lines) {
        if (target.size() == 0) continue;
        var ace = new StandardCard(target.suit(), Rank.ACE);
        if (ace.equals(MIGHTY) || initial.contains(ace)) continue;
        // A king into an unexposed ace is not a clear request to overtake. Only an
        // ordinary non-top with an additional rank between it and the named ace.
        var entry = target.low();
        if (entry.rank().value() >= Rank.KING.value() || entry.equals(Rules.gun(NT))) continue;
        for (var main : lines) {
          if (main.size() < 3 || main.loose() == 0) continue;
          boolean same = main == target;
          int blockers = main.blockers() - (same && main.tops() == 0 ? 1 : 0);
          int recoveries = (held.contains(MIGHTY) ? 1 : 0) + (held.contains(Joker.INSTANCE) ? 1 : 0);
          // This checks available control cards only, not whether the external honors
          // fall or whether the friend can return. Those are outcomes of real replay.
          if (blockers > recoveries || !same && recoveries == 0) continue;
          var signal = base.publicReturn();
          if (base.contract().points() == Bid.MAX_POINTS) {
            if (preferred.isPresent() && !preferred.get().equals(main.suit())) continue;
            if (signal.isPresent() && !signal.get().equals(main.suit())) continue;
            if (preferred.isEmpty() && !same && signal.isEmpty()) {
              var request = new Bid(Bid.MAX_POINTS, Trump.valueOf(main.suit().name()));
              if (!ContractChangeRules.canChange(history.get(0), view.contract(), request, GamePhase.DISCARD)
                  || !ContractChangeRules.canChange(history.get(0), request, base.contract(), GamePhase.DISCARD))
                continue;
              signal = Optional.of(main.suit());
            }
          }
          int otherLoose = lines.stream().filter(x -> x != main && x != target)
              .mapToInt(DiscardLine::loose).sum();
          var handoff = new CardFriend(ace);
          var first = new PreparationPlan(base.contract(), mud, handoff, ENTRY, Optional.of(entry),
              Optional.empty(), signal);
          var tops = lines.stream().filter(x -> x != target && x != main && x.tops() > 0)
              .map(DiscardLine::high).findFirst();
          var delayed = tops.map(top -> new PreparationPlan(base.contract(), mud, handoff, ENTRY,
              Optional.of(top), Optional.of(entry), first.publicReturn()));
          var next = new Trial(first, delayed, otherLoose, target == main ? 0 : target.size() - 1,
              blockers, main.size(), lines.stream().mapToInt(DiscardLine::tops).sum());
          if (same && (mainEntry == null || ORDER.compare(next, mainEntry) < 0)) mainEntry = next;
          if (!same && (side == null || ORDER.compare(next, side) < 0)) side = next;
        }
      }
    }
    var choices = new ArrayList<PreparationPlan>();
    for (var trial : Arrays.asList(side, mainEntry)) {
      if (trial == null) continue;
      choices.add(trial.direct());
      trial.delayed().ifPresent(choices::add);
    }
    return choices.stream().filter(p -> !sameOperation(p, base)).distinct().toList();
  }

  private static boolean sameOperation(PreparationPlan a, PreparationPlan b) {
    return Set.copyOf(a.discarded()).equals(Set.copyOf(b.discarded()))
        && a.friend().equals(b.friend()) && a.openingLead().equals(b.openingLead())
        && a.secondLead().equals(b.secondLead()) && a.publicReturn().equals(b.publicReturn());
  }

  // Structural shortlist, not a substitute for expected settlement.
  private static final Comparator<Trial> ORDER = Comparator.comparingInt(Trial::otherLoose)
      .thenComparingInt(Trial::extraEntryCards).thenComparingInt(Trial::blockers)
      .thenComparing(Comparator.comparingInt(Trial::mainLength).reversed())
      .thenComparing(Comparator.comparingInt(Trial::tops).reversed());
  private record Trial(PreparationPlan direct, Optional<PreparationPlan> delayed, int otherLoose,
      int extraEntryCards, int blockers, int mainLength, int tops) {}
}