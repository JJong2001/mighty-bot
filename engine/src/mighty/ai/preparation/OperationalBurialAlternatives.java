package mighty.ai.preparation;

import java.util.*;
import mighty.model.Rank;

/** Bounded second look at already-legal burials, without replacing the ordinary purpose winner. */
final class OperationalBurialAlternatives {
  static final String OPTION = "mighty.experimental.preserveOperationalBurials";
  private final Map<DiscardPlanExplorer.Purpose, Map<Operation,DiscardPlanExplorer.Candidate>> byPurpose =
      new LinkedHashMap<>();
  private final Comparator<DiscardPlanExplorer.Candidate> rank;

  OperationalBurialAlternatives(Comparator<DiscardPlanExplorer.Candidate> rank) { this.rank=rank; }

  void consider(DiscardPlanExplorer.Candidate c) {
    var bank=byPurpose.computeIfAbsent(c.purpose(), ignored->new LinkedHashMap<>());
    bank.merge(operation(c),c,(a,b)->rank.compare(a,b)<=0?a:b);
    if (bank.size()>12) {
      var worst=bank.entrySet().stream().max(Map.Entry.comparingByValue(
          Comparator.<DiscardPlanExplorer.Candidate>comparingInt(OperationalBurialAlternatives::sideHonor)
              .reversed().thenComparing(rank))).orElseThrow();
      bank.remove(worst.getKey());
    }
  }

  List<DiscardPlanExplorer.Candidate> pair(
      Map<DiscardPlanExplorer.Purpose,DiscardPlanExplorer.Candidate> winners,
      Collection<DiscardPlanExplorer.Candidate> admitted) {
    var visible=admitted.stream().map(DiscardPlanExplorer.Candidate::purpose).collect(java.util.stream.Collectors.toSet());
    var possibilities=new ArrayList<List<DiscardPlanExplorer.Candidate>>();
    for(var group:byPurpose.entrySet()) {
      var winner=winners.get(group.getKey());
      if(winner==null||!visible.contains(group.getKey()))continue;
      var replacement=group.getValue().values().stream()
          .filter(c->!operation(c).equals(operation(winner)))
          .filter(c->c.estimatedLosses()==winner.estimatedLosses()&&c.recoveryTops()==winner.recoveryTops())
          .filter(c->c.lines().get(c.purpose().primary().ordinal()).held()
              .equals(winner.lines().get(winner.purpose().primary().ordinal()).held()))
          .filter(c->c.plan().openingLead().equals(winner.plan().openingLead())
              && c.plan().secondLead().equals(winner.plan().secondLead())
              && c.secondCallsJoker()==winner.secondCallsJoker())
          .min(Comparator.<DiscardPlanExplorer.Candidate>comparingLong(c->c.plan().discarded().stream()
                  .filter(x->!winner.plan().discarded().contains(x)).count())
              .thenComparing(Comparator.comparingInt(OperationalBurialAlternatives::sideHonor).reversed())
              .thenComparing(rank));
      replacement.ifPresent(c->possibilities.add(List.of(winner,c)));
    }
    return possibilities.stream().min(Comparator
        .comparing((List<DiscardPlanExplorer.Candidate> p)->!(p.get(0).plan().friend()
            instanceof mighty.game.friend.CardFriend) || p.get(0).plan().secondLead().isEmpty())
        .thenComparing((a,b)->rank.compare(a.get(0),b.get(0)))).orElse(List.of());
  }

  private static int sideHonor(DiscardPlanExplorer.Candidate c) {
    // Prioritize which contrast to test, never add this to predicted chips.
    return c.lines().stream().filter(l->l.suit()!=c.purpose().primary())
        .flatMap(l->l.held().stream())
        .filter(a->!c.plan().openingLead().filter(a::equals).isPresent()
            && !c.plan().secondLead().filter(a::equals).isPresent())
        .mapToInt(a->a.rank().value()>=Rank.TEN.value()?a.rank().value():0).sum();
  }

  private static Operation operation(DiscardPlanExplorer.Candidate c) {
    var p=c.plan();
    // Discarding an irrelevant low-card rank does not create a separate
    // operation. Preserve suit availability, a promoted/blocked run,
    // retained scoring honors, and the actual call/lead instructions.
    var suits=c.lines().stream().map(l->new Shape(l.size(),l.tops(),(l.size()>0&&l.high().rank().value()>=Rank.TEN.value()?l.blockers():0),l.promoted(),
        l.held().stream().mapToInt(a->a.rank().value()>=Rank.TEN.value()?1<<a.rank().ordinal():0)
            .reduce(0,(a,b)->a|b))).toList();
    return new Operation(p.openingLead(),p.secondLead(),p.publicReturn(),c.secondCallsJoker(),suits);
  }

  private record Shape(int length,int tops,int blockers,int promoted,int honors) {}
  private record Operation(Optional<mighty.model.StandardCard> first,
      Optional<mighty.model.StandardCard> second,Optional<mighty.model.Suit> signal,
      boolean call,List<Shape> shapes) {}
}