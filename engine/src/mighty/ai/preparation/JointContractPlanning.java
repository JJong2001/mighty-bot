package mighty.ai.preparation;

import java.util.*;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;
import mighty.model.Card;

/** The live shortlist shares the existing explorer: no new contract heights are invented. */
final class JointContractPlanning {
  static final String OPTION = "mighty.experimental.jointContractPlanning";
  private static final int CAP = 9;

  private JointContractPlanning() {}

  static List<PreparationPlan> representatives(DiscardView view, List<Bid> history,
      List<PreparationPlan> ranked) {
    return representatives(view,history,ranked,List.of());
  }

  static List<PreparationPlan> representatives(DiscardView view,List<Bid> history,
      List<PreparationPlan> ranked,List<PreparationPlan> burialPair) {
    var unique = new LinkedHashMap<Key, PreparationPlan>();
    var current = ranked.stream().filter(p -> p.contract().equals(view.contract())).findFirst();
    if (current.isEmpty()) return List.of();
    var incumbent = current.orElseThrow();
    add(unique, PromotionFriendComparison.preferLowOpening(view, incumbent));
    if (NoTrumpMidToss.isEnabled() && !incumbent.requestsNoTrumpSupportTrial()
        && incumbent.publicReturn().isEmpty()) {
      NoTrumpMidToss.candidate(view).ifPresent(p -> add(unique,p));
    }
    if (Boolean.parseBoolean(System.getProperty(PromotionFriendComparison.FLAG,"true"))) {
      PromotionFriendComparison.alternatives(view.hand(),incumbent).stream()
          .findFirst().ifPresent(p -> add(unique,p.plan()));
    }
    // D06 is independent. Allow its actual route to reach the comparison before
    // changing the public contract, but don't activate it with E02 alone.
    if (Boolean.getBoolean(FriendEntryPlanning.OPTION)) {
      for (var p : FriendEntryPlanning.candidates(view, history, incumbent)) add(unique, p);
    }
    for(var candidate:burialPair) add(unique,candidate);
    var byContract = new LinkedHashMap<Bid, List<PreparationPlan>>();
    for (var p : ranked) {
      var prepared = PromotionFriendComparison.preferLowOpening(view, p);
      var group = byContract.computeIfAbsent(p.contract(), k -> new ArrayList<>());
      if (group.stream().noneMatch(existing -> key(existing).equals(key(prepared)))) group.add(prepared);
    }
    // Give the same-contract plan, alternative denomination and full bids a
    // comparison before admitting second operations from any single contract.
    var suitsSeen = EnumSet.noneOf(mighty.model.Trump.class);
    suitsSeen.add(view.contract().trump());
    for (var group : byContract.entrySet()) {
      if (suitsSeen.add(group.getKey().trump())) add(unique, group.getValue().get(0));
    }
    for (var full : byContract.entrySet()) {
      if (full.getKey().points() == Bid.MAX_POINTS) add(unique, full.getValue().get(0));
    }
    for (var group : byContract.values()) add(unique, group.get(0));
    for (var group : byContract.values()) {
      if (group.size() > 1) add(unique, group.get(1));
    }
    return List.copyOf(unique.values());
  }

  private static void add(Map<Key, PreparationPlan> unique, PreparationPlan p) {
    if (unique.size() < CAP) unique.putIfAbsent(key(p),p);
  }

  private static Key key(PreparationPlan p) {
    return new Key(p.contract(), Set.copyOf(p.discarded()), p.friend(), p.openingLead(),
        p.secondLead(), p.publicReturn(), p.lateTossMain(), p.requestsNoTrumpSupportTrial());
  }

  private record Key(Bid contract, Set<Card> buried, mighty.game.friend.FriendSelection friend,
      Optional<mighty.model.StandardCard> opening, Optional<mighty.model.StandardCard> next,
      Optional<mighty.model.Suit> signal, Optional<mighty.model.Suit> toss, boolean support) {}
}