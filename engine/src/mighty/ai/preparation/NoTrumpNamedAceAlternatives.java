package mighty.ai.preparation;

import java.util.*;
import mighty.game.TrickNumber;
import mighty.game.action.StandardPlay;
import mighty.game.friend.*;
import mighty.game.observation.DiscardView;
import mighty.game.rule.*;
import mighty.model.*;

/** D04-R2: distinguish the direct named-A call from a cash-then-call.
 * The partner's ability to win or return is not assumed; all new paths
 * require paired settlement. Keep the legacy fallback and bounded shortlist. */
final class NoTrumpNamedAceAlternatives {
  static final String OPTION = "mighty.experimental.noTrumpNamedAceAlternatives";
  private NoTrumpNamedAceAlternatives() {}

  static boolean isCandidate(DiscardPlanExplorer.Candidate c) {
    return switch (c.purpose().route()) {
      case NAMED_ACE_DIRECT, NAMED_ACE_SIDE, NAMED_ACE_FIRST -> true;
      default -> false;
    };
  }

  static List<DiscardPlanExplorer.Candidate> candidates(DiscardView view,
      Collection<DiscardPlanExplorer.Candidate> existing) {
    var contract = view.contract();
    var seen = view.hand();
    var nt = Trump.NO_TRUMP;
    if (!mighty.ai.PersonalStrategyDefaults.enabled(OPTION) || contract.trump() != nt
        || contract.points() < 16 || contract.points() >= 20
        || !seen.contains(Rules.mighty(nt)) || !seen.contains(Joker.INSTANCE)) return List.of();

    // Choose one meaningful long main and one common burial, preserving
    // actual tops, the invitation low, and both independent special controls.
    // No full combinations and no assumptions about hidden support.
    var initial = Arrays.stream(Suit.values()).map(s -> DiscardLine.analyze(s, nt, seen, List.of())).toList();
    var main = initial.stream().filter(NoTrumpNamedAceAlternatives::eligible)
        .max(Comparator.comparingInt(DiscardLine::size)
            .thenComparingInt(l -> l.high().rank().value())).orElse(null);
    if (main == null) return List.of();

    // Prefer a current-contract legal burial already generated for this same
    // direct first-friend route: isolates the value of the named friend.
    var order = DiscardPlanExplorer.preference(view);
    var represented = existing.stream().filter(c -> c.plan().contract().equals(contract)
        && c.plan().friend() == SpecialFriend.FIRST_TRICK
        && c.plan().openingLead().filter(main.low()::equals).isPresent()
        && c.plan().publicReturn().isEmpty()
        && c.lines().get(main.suit().ordinal()).held().containsAll(main.held())
        && !c.plan().discarded().contains(Rules.mighty(nt))
        && !c.plan().discarded().contains(Joker.INSTANCE))
        .min(order).orElse(null);
    List<Card> burial;
    if (represented != null) burial = represented.plan().discarded();
    else {
      var protect = new HashSet<Card>(main.held());
      protect.add(Rules.mighty(nt)); protect.add(Joker.INSTANCE);
      for(var l:initial) protect.addAll(l.held().subList(0,l.tops()));
      burial = seen.stream().filter(c -> !protect.contains(c))
          .sorted(Comparator.comparingInt(Card::points).reversed()
              .thenComparingInt(c -> ((StandardCard)c).rank().value())
              .thenComparing(Card::toCode)).limit(3)
          .sorted(Comparator.comparing(Card::toCode)).toList();
      if(burial.size()!=3) return List.of();
    }
    var kept = new ArrayList<>(seen); kept.removeAll(burial);
    var lines = Arrays.stream(Suit.values()).map(s -> DiscardLine.analyze(s,nt,kept,burial)).toList();
    var line = lines.get(main.suit().ordinal());
    var legal = LegalActions.legalActions(new LegalActionContext(kept,nt,new TrickNumber(1),List.of()));
    if(!eligible(line) || !legal.contains(new StandardPlay(line.low(),false))) return List.of();
    var named = new CardFriend(line.outside().get(0));
    var side = lines.stream().filter(l -> l != line && l.tops() > 0
        && l.high().rank() == Rank.ACE && legal.contains(new StandardPlay(l.high(),false)))
        .max(Comparator.comparingInt(DiscardLine::tops).thenComparingInt(DiscardLine::size)).orElse(null);
    var out = new ArrayList<DiscardPlanExplorer.Candidate>();
    add(out,view,burial,lines,line,DiscardPlanExplorer.Route.NAMED_ACE_FIRST,SpecialFriend.FIRST_TRICK,line.low(),null);
    add(out,view,burial,lines,line,DiscardPlanExplorer.Route.NAMED_ACE_DIRECT,named,line.low(),null);
    if(side!=null) add(out,view,burial,lines,line,DiscardPlanExplorer.Route.NAMED_ACE_SIDE,named,side.high(),line.low());
    return List.copyOf(out);
  }

  // When the same action already existed, dedup correctly retained that
  // ordinary plan. It must still be in the paired shortlist alongside the
  // fresh direct call, including when legacy D04 or CALL_TOP already made it.
  static List<PreparationPlan> comparisonPlans(DiscardView view,List<DiscardPlanExplorer.Candidate> options) {
    return candidates(view,options).stream().map(DiscardPlanExplorer.Candidate::plan)
        .map(proposed -> options.stream().map(DiscardPlanExplorer.Candidate::plan)
            .filter(p -> p.contract().equals(proposed.contract())
                && new HashSet<>(p.discarded()).equals(new HashSet<>(proposed.discarded()))
                && p.friend().equals(proposed.friend())
                && p.openingLead().equals(proposed.openingLead())
                && p.secondLead().equals(proposed.secondLead())
                && p.publicReturn().equals(proposed.publicReturn()))
            .findFirst().orElse(proposed))
        .distinct().toList();
  }
  private static boolean eligible(DiscardLine l) {
    return l.size()>=4 && l.tops()==0 && l.hasWater() && !l.low().equals(Rules.gun(Trump.NO_TRUMP))
        && l.blockers()>=1 && l.blockers()<=3 && l.size()>l.blockers()+1
        && l.outside().get(0).rank()==Rank.ACE;
  }

  private static void add(List<DiscardPlanExplorer.Candidate> out, DiscardView view,
      List<Card> burial,List<DiscardLine> lines,DiscardLine main,DiscardPlanExplorer.Route route,
      FriendSelection friend,StandardCard first,StandardCard second) {
    var purpose=new DiscardPlanExplorer.Purpose(view.contract(),main.suit(),route,first.suit(),friend,Set.of());
    var plan=new PreparationPlan(view.contract(),burial,friend,route.name(),Optional.of(first),Optional.ofNullable(second)).withExactFriend();
    int loose=lines.stream().mapToInt(DiscardLine::loose).sum();
    int reserve=lines.stream().filter(l->l!=main).mapToInt(DiscardLine::tops).sum();
    out.add(new DiscardPlanExplorer.Candidate(purpose,plan,false,lines,0,loose,
        burial.stream().mapToInt(Card::points).sum(),reserve,main.outside().size(),true));
  }
}
