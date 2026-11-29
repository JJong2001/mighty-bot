package mighty.ai.play;

import java.util.ArrayList;
import java.util.List;
import mighty.game.GameMode;
import mighty.game.Role;
import mighty.game.Seat;
import mighty.game.action.Action;
import mighty.game.friend.NoFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.TrickNumber;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import mighty.ai.play.PublicBehaviorInference.HoldingEvidence;
import mighty.ai.play.PublicBehaviorInference.HoldingHint;

/** 한 자리의 관측으로 만든 추론을 해당 턴의 모든 판단에서 재사용합니다. */
public final class BoardInference {

  /** 관측자가 공개 행동에서 읽는 보유 신호의 강도입니다. */
  public enum HoldingAssessment {
    HINT,
    CONFIRMED
  }

  static void observeLead(
      View view, List<PublicPlay> plays, TrickNumber number, List<HoldingHint> hints) {
    if (plays.isEmpty()) return;
    var lead = plays.get(0);
    if (!lead.seat().equals(view.context().declarer())
        || !(lead.action().card() instanceof StandardCard card)) return;
    if (number.isFirst()) {
      if (card.rank() == Rank.KING
          && view.friendSelection() instanceof CardFriend friend
          && friend.card() instanceof Joker) {
        hints.add(
            new HoldingHint(
                lead.seat(),
                new StandardCard(card.suit(), Rank.ACE),
                HoldingEvidence.INDEPENDENT_FRIEND_OPENING_HONOR,
                HoldingAssessment.CONFIRMED));
      } else {
        DeclarerOpeningSignal.retainedHonors(view, lead)
            .forEach(
                higher ->
                    hints.add(
                        new HoldingHint(
                            lead.seat(),
                            higher,
                            HoldingEvidence.INDEPENDENT_FRIEND_OPENING_HONOR,
                            HoldingAssessment.HINT)));
      }
    }
    if (card.equals(Rules.gun(view.contract().trump()))) {
      // 초구도 보유 신호다. 마지막 카드를 제출한 자리에는 남은 조커가 없다.
      hints.add(
          new HoldingHint(
              lead.seat(),
              Joker.INSTANCE,
              HoldingEvidence.DECLARER_GUN_LEAD,
              number.value() == 10 ? HoldingAssessment.HINT : HoldingAssessment.CONFIRMED));
    }
  }

  private final CardKnowledge cards;
  private final PublicBehaviorInference behavior;
  private final CardLocationInference locations;
  private final TeamKnowledge teams;
  private final JokerBelief joker;
  private final DeclarerSuitInference declarerSuits;

  BoardInference(View view) {
    cards = new CardKnowledge(view);
    behavior = new PublicBehaviorInference(view);
    locations = new CardLocationInference(view, cards, behavior);
    teams = new TeamKnowledge(view, behavior);
    joker = new JokerBelief(view, teams, behavior, locations);
    declarerSuits = new DeclarerSuitInference(view, cards);
  }

  /** 후보를 낸 뒤 공개 정보로 증명할 수 있는 팀 점수 하한입니다. */
  public record PlanAfter(
      int captured,
      int securedNow,
      int securedLater,
      boolean keepsLeadWithDeclarer,
      List<Card> possibleFutureCaptures) {

    public int floor() {
      return captured + securedNow + securedLater;
    }
  }

  public PlanAfter planAfter(View view, Action action) {
    var table = new ArrayList<>(view.trick());
    table.add(new PublicPlay(view.self(), action));
    var winner =
        Rules.currentWinner(view.contract().trump(), view.trickNumber(), table)
            .orElseThrow()
            .seat();
    // 이 단계에서는 닫힌 구만 확정한다. 추정 보유자는 확정 점수에 포함하지 않는다.
    boolean closed = table.size() == GameMode.PLAYING_PLAYER_COUNT;
    int current =
        closed && knownAlly(view, winner)
            ? table.stream().mapToInt(p -> p.action().card().points()).sum()
            : 0;
    int captured =
        view.context().history().stream()
            .filter(t -> knownAlly(view, t.winner()))
            .mapToInt(t -> t.points())
            .sum();
    var trump = view.contract().trump();
    var external = cards.outsideCards();
    Card mighty = Rules.mighty(trump);
    boolean specialsGone = !external.contains(mighty) && !external.contains(Joker.INSTANCE);
    // 현재 구에서 빠질 특수카드를 미래 카드로 다시 세지 않는다. 다음 구가 마지막이면
    // 외부 조커의 승리 효력도 사라진다. 마이티는 마지막까지 유효하다.
    boolean safe = specialsGone || (!external.contains(mighty) && view.trickNumber().value() == 9);
    var remaining =
        view.hand().stream()
            .filter(c -> !c.equals(action.card()))
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(c -> trump.matches(c.suit()) && c.points() > 0)
            .toList();
    int later = 0;
    var opportunities = new ArrayList<Card>();
    if (safe && closed) {
      for (var guard : remaining) {
        boolean higherOutside =
            external.stream()
                .filter(StandardCard.class::isInstance)
                .map(StandardCard.class::cast)
                .anyMatch(c -> c.suit() == guard.suit() && c.rank().value() > guard.rank().value());
        if (!higherOutside) {
          later++;
          external.stream()
              .filter(StandardCard.class::isInstance)
              .map(StandardCard.class::cast)
              .filter(c -> c.suit() == guard.suit() && c.points() > 0)
              .filter(c -> !opportunities.contains(c))
              .forEach(opportunities::add);
        }
      }
    }
    return new PlanAfter(
        captured,
        current,
        later,
        closed && winner.equals(view.context().declarer()),
        List.copyOf(opportunities));
  }

  private boolean knownAlly(View view, Seat seat) {
    if (seat.equals(view.self())) return true;
    if (view.role() == Role.FRIEND) return seat.equals(view.context().declarer());
    var status = view.context().friendStatus();
    if (view.role() == Role.DECLARER) {
      return status instanceof RevealedFriend friend && seat.equals(friend.seat());
    }
    return view.role() == Role.OPPOSITION
        && !seat.equals(view.context().declarer())
        && (status instanceof NoFriend
            || status instanceof RevealedFriend friend && !seat.equals(friend.seat()));
  }

  public CardKnowledge cards() {
    return cards;
  }

  public PublicBehaviorInference behavior() {
    return behavior;
  }

  public CardLocationInference locations() {
    return locations;
  }

  public TeamKnowledge teams() {
    return teams;
  }

  public JokerBelief joker() {
    return joker;
  }

  public DeclarerSuitInference declarerSuits() {
    return declarerSuits;
  }
}
