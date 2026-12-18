package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.Bid;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.View;
import mighty.game.round.RoundResult;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicTrick;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** Keep an established NT winner as an exit while opening a line to the Joker friend. */
final class NoTrumpJokerFriendTiming {
  static final String EXPERIMENT = "mighty.experimental.noTrumpJokerFriendTiming";
  private static final Comparator<StandardPlay> BY_RANK =
      Comparator.comparingInt(a -> a.card().rank().value());

  private NoTrumpJokerFriendTiming() {}

  static PlayDecision prefer(View view, PlayFacts facts, List<Action> legal, PlayDecision usual) {
    if (!eligible(view) || !(usual.action() instanceof StandardPlay baseline)
        || baseline.call()) return usual;
    var info = (DeclarerInfo) view.privateInfo();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!view.hand().contains(mighty)) return usual;
    var holders = facts.locations().possibleHolders(Joker.INSTANCE);
    Seat revealed = view.context().friendStatus() instanceof RevealedFriend known ? known.seat() : null;
    if (holders.isEmpty() || revealed != null && !holders.contains(revealed)) return usual;
    Seat supported = revealed != null ? revealed : holders.size() == 1 ? holders.iterator().next() : null;

    var history = view.context().history();
    var regained = lastRegain(view, history);
    if (regained.isEmpty()) return usual;
    int regainIndex = regained.orElseThrow();
    var regain = history.get(regainIndex);
    var winningCard = regain.cards().stream().filter(p -> p.seat().equals(view.self()))
        .findFirst().orElseThrow().action().card();
    if (!(winningCard instanceof StandardCard winner) || winner.equals(mighty)) return usual;
    Suit reservedSuit = winner.suit();
    var ordinary = legal.stream().filter(StandardPlay.class::isInstance).map(StandardPlay.class::cast)
        .filter(a -> !a.call() && !a.card().equals(mighty)).toList();
    // Only defer the actual continuation of the established suit. Do not replace a different,
    // more specific plan just because a speculative Joker handoff could also be constructed.
    if (baseline.card().suit() != reservedSuit || !facts.isSuitTop(baseline.card()))
      return usual;

    int ownPoints = info.discardedCards().stream().mapToInt(c -> c.points()).sum();
    int exposed = 0;
    for (var trick : history) {
      if (trick.winner().equals(view.self()) || trick.winner().equals(supported)) {
        ownPoints += trick.points();
      } else {
        // Unrevealed winners are deliberately not credited to our side.
        exposed += trick.points();
      }
    }
    // Keep any immediate guaranteed make and do not introduce an optional concession
    // when the exposed points already exhaust the contract's loss allowance.
    if (ownPoints + baseline.card().points() >= view.contract().points()
        || exposed >= RoundResult.TOTAL_CARD_POINTS - view.contract().points()) return usual;

    var gun = Rules.gun(Trump.NO_TRUMP);
    var gunHolders = facts.locations().possibleHolders(gun);
    boolean exposedCall = gunHolders.stream().anyMatch(seat -> !seat.equals(supported));
    var lead = history.get(history.size() - 1);
    if (regainIndex < history.size() - 1) {
      // A completed same-suit winner is the evidence for the second step. Rebuild
      // the offer from the newly visible cards rather than queuing an action.
      if (regainIndex != history.size() - 2 || !lead.leader().equals(view.self())
          || !(lead.cards().get(0).action() instanceof StandardPlay probe)
          || probe.call() || probe.card().equals(mighty) || probe.card().suit() == reservedSuit)
        return usual;
      Suit suit = probe.card().suit();
      if (exposedCall && suit == gun.suit()) return usual;
      if (ordinary.stream().noneMatch(a -> a.card().suit() == suit
          && !facts.isSuitTop(a.card()))) return usual;
      return offer(ordinary, suit, gun)
          .map(a -> new PlayDecision(a,
              "낮은 카드로 조커 프렌드를 부르고, 다른 문양의 확정 승구와 마이티 회수를 남깁니다.",
              true))
          .orElse(usual);
    }

    // Compare cashing the reserved suit now with using an alternative ordinary
    // winner to see one round of a suit where a low offer still has a purpose.
    var probe = ordinary.stream()
        .filter(a -> a.card().suit() != reservedSuit && facts.isSuitTop(a.card()))
        .filter(a -> !a.card().equals(gun) && !(exposedCall && a.card().suit() == gun.suit()))
        .filter(a -> ordinary.stream().filter(x -> x.card().suit() == a.card().suit()
            && !facts.isSuitTop(x.card())).count() >= 2)
        .filter(a -> offer(ordinary, a.card().suit(), gun).filter(x -> !x.equals(a)).isPresent())
        .max(Comparator
            .comparingLong((StandardPlay a) -> ordinary.stream().filter(x ->
                x.card().suit() == a.card().suit() && !facts.isSuitTop(x.card())).count())
            .thenComparing(BY_RANK));
    return probe.map(a -> new PlayDecision(a,
            "조커 프렌드를 부르기 전에 개발 문양의 탑으로 한 바퀴 돌리고, 다른 문양의 승구는 남깁니다.",
            true))
        .orElse(usual);
  }

  // Separate switch: this must not silently become a required response to a declarer plan.
  static final String RETURN_EXPERIMENT = "mighty.experimental.noTrumpJokerOrdinaryReturn";

  static PlayDecision preferOrdinaryReturn(
      View view, PlayFacts facts, List<Action> legal, PlayDecision usual) {
    if (view.role() != Role.FRIEND || view.contract().trump() != Trump.NO_TRUMP
        || view.contract().points() < 15 || view.contract().points() >= Bid.MAX_POINTS
        || !view.trick().isEmpty() || view.hand().size() < 4
        || !(usual.action() instanceof mighty.game.action.JokerLead sweep)
        || !(view.friendSelection() instanceof CardFriend chosen) || chosen.card() != Joker.INSTANCE
        || !view.context().playOrder().nextAfter(view.self()).equals(view.context().declarer())
        || view.context().history().isEmpty()) return usual;
    var last = view.context().history().get(view.context().history().size() - 1);
    var declarer = view.context().declarer();
    if (!last.winner().equals(view.self()) || !last.leader().equals(declarer)
        || !(last.cards().get(0).action() instanceof StandardPlay call)
        || call.call() || call.card().points() != 0
        || call.card().suit() == sweep.declaredSuit()) return usual;
    Suit returnSuit = call.card().suit();
    var frame = FriendIntentAssessment.inspect(view, facts, facts.legalActions());
    if (!frame.tempo().keepsJoker() || !frame.tempo().declarerMightyPossible()
        || !frame.tempo().independentWins().isEmpty()) return usual;
    boolean establishedSignal = frame.targets().stream().anyMatch(t -> t.suit() == returnSuit
        && t.ordinaryReturnAvailable() && !t.declarerPubliclyVoid() && !t.publicTopRunSpent()
        && t.evidence().contains(FriendIntentAssessment.Source.COMPLETED_SUPPORT));
    boolean unavailableOldTarget = frame.targets().stream().anyMatch(t ->
        t.suit() == sweep.declaredSuit() && !t.ordinaryReturnAvailable()
            && t.evidence().contains(FriendIntentAssessment.Source.PUBLIC_RETURN_SIGNAL));
    if (!establishedSignal || !unavailableOldTarget) return usual;
    // Asymmetric seat information: the declarer acts next and no more than one
    // opponent can still follow the suit. This does not promise a winning return.
    long unknownFollowers = view.context().playOrder().seats().stream()
        .filter(s -> !s.equals(declarer) && !s.equals(view.self()))
        .filter(s -> facts.locations().voidEvidence(s, returnSuit)
            == CardLocationInference.VoidEvidence.NONE).count();
    if (unknownFollowers > 1) return usual;
    int exposed = view.context().history().stream()
        .filter(t -> !t.winner().equals(declarer) && !t.winner().equals(view.self()))
        .mapToInt(PublicTrick::points).sum();
    if (exposed >= RoundResult.TOTAL_CARD_POINTS - view.contract().points()) return usual;
    return legal.stream().filter(StandardPlay.class::isInstance).map(StandardPlay.class::cast)
        .filter(a -> !a.call() && a.card().suit() == returnSuit && a.card().points() == 0
            && !a.card().equals(Rules.gun(Trump.NO_TRUMP)))
        .min(BY_RANK).map(a -> new PlayDecision(a,
            "최근에 지원한 문양을 일반 카드로 돌리고 조커는 다음 승구에 남깁니다.", true))
        .orElse(usual);
  }
  static boolean eligible(View view) {
    return view.role() == Role.DECLARER && view.trick().isEmpty()
        && view.contract().trump() == Trump.NO_TRUMP
        && view.contract().points() >= 15 && view.contract().points() < Bid.MAX_POINTS
        && !view.trickNumber().isFirst() && view.hand().size() >= 3
        && view.friendSelection() instanceof CardFriend friend && friend.card() == Joker.INSTANCE
        && !view.publicCardHistory().hasBeenPlayed(Joker.INSTANCE)
        && !view.hand().contains(Joker.INSTANCE)
        && !(view.context().friendStatus() instanceof mighty.game.friend.NoFriend);
  }

  private static Optional<Integer> lastRegain(View view, List<PublicTrick> history) {
    for (int i = history.size() - 1; i >= 0; --i) {
      var trick = history.get(i);
      if (!trick.winner().equals(view.self())) return Optional.empty();
      if (!trick.leader().equals(view.self())) return Optional.of(i);
    }
    return Optional.empty();
  }

  private static Optional<StandardPlay> offer(List<StandardPlay> ordinary, Suit suit, StandardCard gun) {
    // Offer the highest zero-cost card: even if it isn't promoted, it demands
    // a higher enemy response than our cheaper remaining card.
    return ordinary.stream().filter(a -> a.card().suit() == suit && a.card().points() == 0
        && !a.card().equals(gun)).max(BY_RANK);
  }
}
