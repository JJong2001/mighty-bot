package mighty.ai.play;

import java.util.*;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.NoFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.model.Joker;

/** 공개된 사용 기회와 자기 조커 보유 여부를 결합합니다. 상대의 실제 손패는 조회하지 않습니다. */
public final class JokerBelief {

  private static final double SUPPORT_ODDS = 1.5;
  private final View view;
  private final TeamKnowledge teams;
  private final PublicBehaviorInference behavior;
  private final CardLocationInference locations;
  private final Map<Seat, Double> weights;
  private final boolean forcedResponseEvidence;
  private final boolean normalNoTrumpAssumption;

  public JokerBelief(View view, TeamKnowledge teams, PublicBehaviorInference behavior) {
    this(view, teams, behavior, new CardLocationInference(view, new CardKnowledge(view), behavior));
  }

  JokerBelief(
      View view,
      TeamKnowledge teams,
      PublicBehaviorInference behavior,
      CardLocationInference locations) {
    this.view = view;
    this.teams = teams;
    this.behavior = behavior;
    this.locations = locations;
    forcedResponseEvidence = !locations.jokerCallNonHolders().isEmpty();
    Map<Seat, Double> values = new HashMap<>();
    boolean buried =
        view.privateInfo() instanceof mighty.game.observation.DeclarerInfo info
            && info.discardedCards().contains(Joker.INSTANCE);
    // 실제 총은 외부 조커를 빼는 운영이다. 응답 전까지 뒤 자리도 남겨 둔다.
    boolean calledByDeclarer = view.context().history().stream()
        .anyMatch(t -> declarerCalled(view, t.number(), t.cards()))
        || declarerCalled(view, view.trickNumber(), view.trick());
    normalNoTrumpAssumption =
        view.contract().trump() == mighty.model.Trump.NO_TRUMP
            && !calledByDeclarer
            && !view.self().equals(view.context().declarer())
            && !view.hand().contains(Joker.INSTANCE)
            && !buried
            && !view.publicCardHistory().hasBeenPlayed(Joker.INSTANCE)
            && !(view.friendSelection() instanceof mighty.game.friend.CardFriend f
                && f.card() instanceof Joker)
            && locations.possibleHolders(Joker.INSTANCE).contains(view.context().declarer());
    if (!buried && !view.publicCardHistory().hasBeenPlayed(Joker.INSTANCE)) {
      if (view.hand().contains(Joker.INSTANCE)) {
        values.put(view.self(), 1.0);
      } else if (locations.suggestedHolders(Joker.INSTANCE).size() == 1) {
        // 총을 선출한 주공은 조커 보유로 운영합니다. 실제 공개·자기 패가 우선입니다.
        values.put(locations.suggestedHolders(Joker.INSTANCE).iterator().next(), 1.0);
      } else {
        for (var seat : view.context().playOrder().seats()) {
          if (!locations.possibleHolders(Joker.INSTANCE).contains(seat)) {
            continue;
          }
          int remaining =
              10
                  - view.context().history().size()
                  - (int) view.trick().stream().filter(p -> p.seat().equals(seat)).count();
          if (remaining > 0) {
            values.put(
                seat,
                remaining
                    * (normalNoTrumpAssumption && seat.equals(view.context().declarer())
                        ? 8.0
                        : 1.0)
                    * behavior.jokerAbsenceWeight(seat, Integer.MAX_VALUE));
          }
        }
      }
    }
    weights = Map.copyOf(values);
  }

  private static boolean declarerCalled(
      View view, mighty.game.TrickNumber number, List<mighty.game.trick.PublicPlay> plays) {
    return !plays.isEmpty() && plays.get(0).seat().equals(view.context().declarer())
        && mighty.game.rule.Rules.conditionsFor(view.contract().trump(), number,
            plays.get(0).action()).jokerCalled();
  }

  /** 보정된 빈도나 확률이 아닌, 공개 증거에 따른 상대적인 보유 가능성 가중치입니다. */
  public boolean normalNoTrumpAssumption() {
    return normalNoTrumpAssumption;
  }

  public Map<Seat, Double> relativeWeights() {
    return weights;
  }

  enum CallTarget {
    DECLARER_TEAM_BY_LOCATION,
    DECLARER_TEAM_LIKELY,
    OPPOSITION_BY_LOCATION,
    OPPOSITION_LIKELY,
    UNRESOLVED
  }

  /** 조커가 살아 있다면 어느 팀 카드인지 판단하되, 미공개 프렌드의 팀을 확정하지 않습니다. */
  CallTarget oppositionCallTarget() {
    var holders = locations.possibleHolders(Joker.INSTANCE);
    if (holders.isEmpty()) {
      return CallTarget.UNRESOLVED;
    }
    if (view.friendSelection() instanceof CardFriend friend && friend.card() instanceof Joker) {
      return CallTarget.DECLARER_TEAM_BY_LOCATION;
    }
    var declarer = view.context().declarer();
    Set<Seat> knownGovernment = new HashSet<>();
    knownGovernment.add(declarer);
    if (view.context().friendStatus() instanceof RevealedFriend friend) {
      knownGovernment.add(friend.seat());
    }
    Set<Seat> possibleGovernment = new HashSet<>(knownGovernment);
    if (!(view.context().friendStatus() instanceof RevealedFriend
        || view.context().friendStatus() instanceof NoFriend)) {
      if (view.friendSelection() instanceof CardFriend friend) {
        possibleGovernment.addAll(locations.possibleHolders(friend.card()));
      } else {
        possibleGovernment.addAll(view.context().playOrder().seats());
      }
      possibleGovernment.remove(view.self());
    }
    if (knownGovernment.containsAll(holders)) {
      return CallTarget.DECLARER_TEAM_BY_LOCATION;
    }
    if (Collections.disjoint(possibleGovernment, holders)) {
      return CallTarget.OPPOSITION_BY_LOCATION;
    }
    if (likelyAt(knownGovernment)) {
      return CallTarget.DECLARER_TEAM_LIKELY;
    }
    Set<Seat> knownOpposition = new HashSet<>(holders);
    knownOpposition.removeAll(possibleGovernment);
    if (likelyAt(knownOpposition) || likelyHeldByOpposition()) {
      return CallTarget.OPPOSITION_LIKELY;
    }
    return CallTarget.UNRESOLVED;
  }

  public boolean likelyAt(Set<Seat> seats) {
    if (view.hand().contains(Joker.INSTANCE)) {
      return seats.contains(view.self());
    }
    if (weights.isEmpty()
        || !normalNoTrumpAssumption
            && !forcedResponseEvidence
            && behavior.missedJokerCaptures().isEmpty()
            && behavior.holdingHints().stream().noneMatch(h -> h.card() instanceof Joker)) {
      return false;
    }
    double inside =
        weights.entrySet().stream()
            .filter(e -> seats.contains(e.getKey()))
            .mapToDouble(Map.Entry::getValue)
            .sum();
    double outside =
        weights.entrySet().stream()
            .filter(e -> !seats.contains(e.getKey()))
            .mapToDouble(Map.Entry::getValue)
            .sum();
    return inside > 0 && inside >= SUPPORT_ODDS * outside;
  }

  public boolean likelyHeldByOpposition() {
    Set<Seat> opposition = new HashSet<>();
    var friend = teams.friendSeat();
    if (view.role() == Role.FRIEND) {
      friend = Optional.of(view.self());
    }
    if (friend.isEmpty() && behavior.likelyFriends().size() == 1) {
      friend = behavior.likelyFriends().stream().findFirst();
    }
    if (friend.isEmpty()
        && !(view.context().friendStatus() instanceof mighty.game.friend.NoFriend)) {
      return false;
    }
    for (var seat : view.context().playOrder().seats()) {
      if (!seat.equals(view.context().declarer()) && !friend.filter(seat::equals).isPresent()) {
        opposition.add(seat);
      }
    }
    return likelyAt(opposition);
  }
}
