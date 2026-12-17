package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.ai.play.friend.FriendWinningSupport;
import mighty.game.Role;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Trump;

/** 주공과 프렌드가 함께 사용하는 탑카 보호 및 지원·회수 규칙입니다. */
public final class FollowStrategy {

  private FollowStrategy() {}

  public static PlayDecision choose(View view, PlayFacts facts, List<Action> legal) {
    List<Action> ordinary = PlaySupport.ordinary(legal, view);
    boolean ally = facts.allyWinning();
    boolean secured = facts.isSecured(facts.currentWinner().orElseThrow());
    var protectedAlly = protectAlly(view, facts, legal);
    if (protectedAlly.isPresent()) {
      return protectedAlly.get();
    }
    List<Action> winning = facts.winningActions().stream().filter(legal::contains).toList();
    boolean declarerLeading = view.trick().get(0).seat().equals(view.context().declarer());
    if (view.role() == Role.FRIEND
        && declarerLeading
        && view.trick().get(0).action().card() instanceof StandardCard lead
        && view.contract().trump().matches(lead.suit())) {
      if (!isControlProbe(view, facts, lead) && !secured && ally) {
        if (view.friendSelection() instanceof CardFriend friend
            && friend.card().equals(Rules.mighty(view.contract().trump()))) {
          var mighty =
              legal.stream().filter(action -> action.card().equals(friend.card())).findFirst();
          if (mighty.isPresent()) {
            return new PlayDecision(mighty.get(), "낮은 기루의 마이티 프렌드 호출에 응답합니다.");
          }
        }
        List<Action> winningTrumps =
            winning.stream()
                .filter(
                    action ->
                        action.card() instanceof StandardCard card
                            && view.contract().trump().matches(card.suit()))
                .toList();
        var jokerSupport = winning.stream().filter(a -> a.card() instanceof Joker).findFirst();
        if (jokerSupport.isPresent()
            && winningTrumps.stream().noneMatch(a -> facts.isSuitTop(a.card()))) {
          return new PlayDecision(jokerSupport.get(), "일반 승리가 확보되지 않는 기루 호출을 조커로 확보합니다.");
        }
        if (!winningTrumps.isEmpty()) {
          return new PlayDecision(
              PlaySupport.highest(winningTrumps), "기루의 지원 요청에는 현재 상위 기루로 응답합니다.");
        }
      }
    }
    // 주공이 잠시 선두라는 이유만으로 프렌드의 승리 지원을 차단하지 않습니다.
    var friendSupport = FriendWinningSupport.choose(view, facts, legal);
    if (friendSupport.isPresent()) {
      return friendSupport.get();
    }
    if (!ally && !winning.isEmpty()) {
      List<Action> normalWinners = PlaySupport.ordinary(winning, view);
      if (view.role() == Role.DECLARER && facts.remainingSeats().isEmpty()
          && !view.contract().trump().matches(facts.conditions().leadSuit())
          && normalWinners.stream().anyMatch(a -> a.card() instanceof StandardCard c
              && c.suit() == facts.conditions().leadSuit())) {
        return new PlayDecision(PlaySupport.cheapest(normalWinners, view),
            "마지막 자리에서 같은 문양으로 이겨 마이티와 조커를 보존합니다.");
      }
      var specialOrder = SpecialCardPlan.mightyBeforeJoker(winning, view);
      if (specialOrder.isPresent()) {
        return new PlayDecision(specialOrder.get(), "마이티를 먼저 사용하고 조커의 문양 선택권을 남깁니다.");
      }
      if (!normalWinners.isEmpty()) {
        Action chosen =
            RuffPlan.choose(view, facts, normalWinners)
                .orElseGet(() -> PlaySupport.cheapest(normalWinners, view));
        return new PlayDecision(chosen, "현재 야당 또는 상대 선두를 가장 낮은 일반 승리 카드로 잡습니다.");
      }
      int points = facts.trickPoints();
      if (points > 0
          || view.role() == Role.FRIEND
          || (view.trickNumber().value() == 9 && !FriendSupportIntent.preserveJoker(view, facts))) {
        return new PlayDecision(
            PlaySupport.cheapest(winning, view), "상대가 실제로 이기고 있어 점수와 선을 특수카드로 회수합니다.");
      }
    }
    return support(
        view, facts, ordinary.isEmpty() ? legal : ordinary, "역전 가치가 불확실하면 회수 카드와 수비 문양을 보존합니다.");
  }

  /** 점수 리드 위의 마지막 일반 상위만 찾는 요청은 특수카드 지원과 구분합니다. */
  private static boolean isControlProbe(View view, PlayFacts facts, StandardCard lead) {
    return lead.points() > 0
        && java.util.stream.Stream.concat(
                    facts.cards().outsideCards(lead.suit()).stream(),
                    view.hand().stream()
                        .filter(StandardCard.class::isInstance)
                        .map(StandardCard.class::cast)
                        .filter(c -> c.suit() == lead.suit()))
                .filter(c -> !c.equals(Rules.mighty(view.contract().trump())))
                .filter(c -> c.rank().value() > lead.rank().value())
                .count()
            == 1;
  }

  /** 역할별 회수 계획보다 먼저 동료 마이티·확보된 승리·문양 탑카를 보호합니다. */
  public static Optional<PlayDecision> protectAlly(View view, PlayFacts facts, List<Action> legal) {
    var winner = facts.currentWinner().orElseThrow();
    if (!facts.allyWinning()
        && facts.trickPoints() == 0
        && new TrickContinuation(view, facts)
            .alliedFollowBehind()
            .filter(r -> r.onlyAlliedCandidates() || r.alliedEvidenceDominates())
            .isPresent()) {
      var resources = facts.resources();
      var waiting =
          facts.passingActions(PlaySupport.ordinary(legal, view)).stream()
              .filter(a -> a.card().points() == 0 && !resources.reserved(a.card()))
              .min(java.util.Comparator.comparingInt(a -> resources.preservationCost(a.card())));
      if (waiting.isPresent())
        return Optional.of(
            new PlayDecision(
                waiting.get(), "공개 상위 보유 근거가 우세한 뒤 아군의 지원을 기다리며 무점수 구에 회수 자원을 중복 소비하지 않습니다."));
    }
    if (!facts.allyWinning()
        && !(facts.teams().isLikelyAlly(winner.seat())
            && facts.isSuitTop(winner.action().card()))) {
      return Optional.empty();
    }
    boolean allyRuff = facts.allyRuffWinning();
    boolean protect =
        allyRuff
            || winner.action().card() instanceof Joker
            || facts.isSecured(winner)
            || winner.action().card().equals(Rules.mighty(view.contract().trump()))
            || facts.isSuitTop(winner.action().card());
    if (!protect) {
      return Optional.empty();
    }
    List<Action> ordinary = PlaySupport.ordinary(legal, view);
    List<Action> passing = facts.passingActions(ordinary);
    // 마이티보다 약한 기루도 승리 수에서는 '지는 카드'입니다.
    // 다른 문양을 버릴 수 있다면 그 기루를 점수 지원으로 소모하지 않습니다.
    if (!view.contract().trump().matches(facts.conditions().leadSuit())) {
      var sideDiscards =
          passing.stream()
              .filter(
                  action ->
                      action.card() instanceof StandardCard card
                          && !view.contract().trump().matches(card.suit()))
              .toList();
      if (!sideDiscards.isEmpty()) {
        passing = sideDiscards;
      }
    }
    // 보호는 특수카드뿐 아니라 불필요한 일반 기루 간도 막아야 합니다.
    List<Action> choices = !passing.isEmpty() ? passing : ordinary.isEmpty() ? legal : ordinary;
    var trumpDevelopment = preserveTrumpDevelopment(view, facts, winner, choices);
    if (trumpDevelopment.isPresent()) {
      return trumpDevelopment;
    }
    return Optional.of(
        support(view, facts, choices, "동료의 탑카를 덮지 않고 점수·물패를 처리합니다. 강제 승리 제출은 허용합니다."));
  }

  private static Optional<PlayDecision> preserveTrumpDevelopment(
      View view, PlayFacts facts, mighty.game.trick.PublicPlay winner, List<Action> choices) {
    var trump = view.contract().trump();
    if (view.role() != Role.DECLARER
        || !facts.allyWinning()
        || !trump.matches(facts.conditions().leadSuit())) {
      return Optional.empty();
    }
    boolean trumpAce =
        winner.action().card() instanceof StandardCard ace
            && trump.matches(ace.suit())
            && ace.rank() == Rank.ACE;
    boolean trumpJoker =
        winner.action() instanceof JokerLead joker && trump.matches(joker.declaredSuit());
    if (!trumpAce && !trumpJoker) {
      return Optional.empty();
    }
    var trumps = facts.cards().trumps();
    var own = trumps.own();
    var singleBlocker = preserveTrumpAgainstSingleBlocker(view, facts, winner, choices, trumpJoker);
    if (singleBlocker.isPresent()) return singleBlocker;
    if (trumpAce && own.stream().noneMatch(card -> card.points() > 0 && facts.isSuitTop(card))) {
      return Optional.empty();
    }
    // 기루 지정 조커도 상위를 끌어내는 한 바퀴입니다. 미출 A 때문에 후속 J를 포기하지 않습니다.
    var promotable =
        own.stream()
            .filter(card -> card.points() > 0)
            .filter(
                card -> {
                  long higherOwn = higherTrumps(own, card);
                  long clearingRounds = higherOwn + (trumpJoker ? 1 : 0);
                  return higherOwn > 0 && higherTrumps(trumps.outside(), card) <= clearingRounds;
                })
            .toList();
    return choices.stream()
        .filter(
            action ->
                action.card() instanceof StandardCard card
                    && trump.matches(card.suit())
                    && card.points() == 0
                    && higherTrumps(promotable, card) > 0)
        .min(Comparator.comparingInt(action -> ((StandardCard) action.card()).rank().value()))
        .map(action -> new PlayDecision(action, "프렌드의 기루 반환에 낮게 따르고, 내 상위로 승격시킬 점수 기루를 남깁니다."));
  }

  /** 조커 한 번으로 내 최고 기루를 막는 유일한 외부 카드를 뺄 수 있습니다. */
  private static Optional<PlayDecision> preserveTrumpAgainstSingleBlocker(
      View view, PlayFacts facts, mighty.game.trick.PublicPlay winner, List<Action> choices,
      boolean trumpJoker) {
    if (!facts.isSecured(winner) || view.trickNumber().isLast()) return Optional.empty();
    var trumps = facts.cards().trumps();
    var highest = trumps.own().stream()
        .max(Comparator.comparingInt(card -> card.rank().value()));
    if (highest.isEmpty() || highest.get().points() == 0) return Optional.empty();
    var top = highest.get();
    var blockers = trumps.outside().stream()
        .filter(card -> card.rank().value() > top.rank().value()).toList();
    if (blockers.size() > 1) return Optional.empty();
    if (trumpJoker) {
      // 이번 구에 상위가 이미 빠졌다면 현재 탑카를 남깁니다.
      boolean canClear = blockers.isEmpty() ? facts.isSuitTop(top)
          : facts.remainingSeats().stream().anyMatch(
              facts.locations().possibleHolders(blockers.get(0))::contains);
      if (!canClear) return Optional.empty();
    } else {
      var trump = view.contract().trump();
      boolean firstReturn =
          view.trick().get(0).seat().equals(winner.seat())
              && view.context().history().stream().noneMatch(trick ->
                  trick.leader().equals(winner.seat())
                      && trump.matches(Rules.conditionsFor(trump, trick.number(),
                          trick.cards().get(0).action()).leadSuit()));
      // 첫 반환 A를 따라가는 동안 유일한 상위가 빠지거나, 남은 선에서 끌어낼 수 있습니다.
      // 후속 반환을 확정할 필요는 없지만 이미 나온 A의 확보와 남은 구는 필요합니다.
      if (!firstReturn && (!view.hand().contains(Joker.INSTANCE) || view.hand().size() < 3)) {
        return Optional.empty();
      }
    }
    return choices.stream()
        .filter(action -> action instanceof StandardPlay low && !low.call()
            && low.card().suit() == top.suit() && low.card().points() == 0)
        .min(Comparator.comparingInt(action -> ((StandardCard) action.card()).rank().value()))
        .map(action -> new PlayDecision(
            action, "프렌드의 기루 반환에 낮게 따르고, 남은 외부 상위가 빠지면 승격할 기루를 남깁니다.", true));
  }

  private static long higherTrumps(List<StandardCard> trumps, StandardCard card) {
    return trumps.stream().filter(other -> other.rank().value() > card.rank().value()).count();
  }

  /** 안전한 점수 지원, 프렌드 역순 신호, NT 수비 문양 보존을 처리합니다. */
  private static PlayDecision support(
      View view, PlayFacts facts, List<Action> actions, String reason) {
    var decisive = ScoreSupport.decisive(view, facts, actions);
    if (decisive.isPresent()) {
      return new PlayDecision(decisive.get(), reason + " 성패를 결정하는 점수를 지원합니다.");
    }
    if (facts.allyWinning()
        && (facts.isSecured(facts.currentWinner().orElseThrow())
            || facts.isSuitTop(facts.currentWinner().orElseThrow().action().card()))) {
      CardResources resources = facts.resources();
      List<Action> points =
          actions.stream()
              .filter(
                  action ->
                      action.card().points() > 0
                          && (!resources.reserved(action.card())
                              || shouldFeedUnpromotablePoint(view, facts, action)
                              || feedWeakOppositionPoint(view, facts, action))
                          && PointExposurePlan.allows(view, facts, action))
              .toList();
      if (!points.isEmpty()) {
        return new PlayDecision(
            points.stream()
                .min(
                    Comparator.<Action>comparingInt(action -> supportPriority(action, view, facts)))
                .orElseThrow(),
            reason + " 살리기 어려운 짧은 문양 점수부터 처리합니다.");
      }
    }
    CardResources resources = facts.resources();
    var ordinaryDiscards = actions.stream().filter(a -> a.card().points()==0).toList();
    var preserve = mighty.ai.play.opposition.OppositionGuards.discard(view, facts,
        ordinaryDiscards.isEmpty() ? actions : ordinaryDiscards);
    if (preserve.isPresent()) {
      return new PlayDecision(preserve.get(), "다른 야당의 버림과 남은 특수카드를 보고 마지막 수비 묶음을 지킵니다.", true);
    }
    int priority =
        actions.stream()
            .mapToInt(action -> resources.discardTier(action.card()))
            .min()
            .orElseThrow();
    List<Action> candidates =
        actions.stream()
            .filter(action -> resources.discardTier(action.card()) == priority)
            .toList();
    List<Action> low =
        candidates.stream()
            .filter(action -> action.card().points() == 0 && action.card() instanceof StandardCard)
            .toList();
    if (!low.isEmpty()) {
      return new PlayDecision(
          low.stream()
              .min(
                  Comparator.<Action>comparingInt(
                          action -> resources.retentionPriority(action.card()))
                      .thenComparingInt(action -> discardPriority(action, view, facts)))
              .orElseThrow(),
          reason);
    }
    return new PlayDecision(
        candidates.stream()
            .min(Comparator.comparingInt(action -> resources.preservationCost(action.card())))
            .orElseThrow(),
        reason + " 강제 제출에서는 회수 자원 손실을 최소화합니다.");
  }

  /** 확보된 야당 구에는 상위 제거에 필요한 기회가 부족한 점수를 지원합니다. */
  private static boolean feedWeakOppositionPoint(View view, PlayFacts facts, Action action) {
    if (view.role() != Role.OPPOSITION
        || !(action.card() instanceof StandardCard card)
        || card.suit() != facts.conditions().leadSuit()
        || view.contract().trump().matches(card.suit())
        || !facts.board().knownAlly(view, facts.currentWinner().orElseThrow().seat())
        || !facts.isSecured(facts.currentWinner().orElseThrow())) {
      return false;
    }
    var trumps = facts.cards().trumps();
    var declarer = view.context().declarer();
    int declarerHand = trumps.remainingHand(declarer);
    // 미출 기루를 모두 주공 몫으로 보아도 남는 비기루 장수입니다.
    int minSideCards = declarerHand - trumps.remainingCount();
    if (minSideCards <= 0) {
      return false;
    }
    var mighty = Rules.mighty(view.contract().trump());
    long outsideHigher =
        facts.cards().outsideCards(card.suit()).stream()
            .filter(higher -> !higher.equals(mighty))
            .filter(higher -> higher.rank().value() > card.rank().value())
            .count();
    // 외부 상위가 몇 장씩 함께 빠질지 모르므로 한 번에 한 장씩 빠지는 경우를 기준으로 봅니다.
    return outsideHigher >= minSideCards;
  }

  /** 보존한 부기루를 회수하려면 외부 상위를 빼고 다시 선을 잡을 수 있어야 합니다. */
  private static boolean shouldFeedUnpromotablePoint(View view, PlayFacts facts, Action action) {
    if (view.role() != Role.DECLARER
        || view.contract().trump() == Trump.NO_TRUMP
        || !(action.card() instanceof StandardCard card)
        || !(view.context().friendStatus() instanceof RevealedFriend friend)
        || !facts.currentWinner().orElseThrow().seat().equals(friend.seat())
        || !facts.isSecured(facts.currentWinner().orElseThrow())
        || facts.conditions().leadSuit() == card.suit()
        || view.contract().trump().matches(card.suit())) {
      return false;
    }

    var mighty = Rules.mighty(view.contract().trump());
    var development = SuitDevelopment.analyze(view, facts, card.suit());
    if (!development.canDevelop() || !development.held().get(0).equals(card)) {
      return false;
    }
    // 이미 주공이 일반 상위를 내서 운영을 시작한 부기루의 점수 지원만 재평가합니다.
    boolean developed =
        view.context().history().stream()
            .map(trick -> trick.cards().get(0))
            .anyMatch(
                lead ->
                    lead.seat().equals(view.self())
                        && lead.action().card() instanceof StandardCard earlier
                        && !earlier.equals(mighty)
                        && earlier.suit() == card.suit()
                        && earlier.rank().value() > card.rank().value());
    if (!developed) {
      return false;
    }

    // 낮은 외부 카드로 상위를 숨길 수 있으므로 한 번 돌릴 때 한 장씩만 빠진다고 봅니다.
    long roundsToClear =
        facts.cards().outsideCards(card.suit()).stream()
            .filter(other -> !other.equals(mighty))
            .count();
    if (development.held().size() - 1 < roundsToClear) {
      return true;
    }

    // 마이티는 부기루를 돌리는 데 쓰지 않고 독립 회수 수단으로만 셉니다.
    // 친구가 현재 선을 잡고 있으므로 첫 시도와 각 시도 후에 다시 선을 잡아야 합니다.
    long entriesNeeded = roundsToClear + 1;
    long entries =
        view.hand().stream()
            .filter(StandardCard.class::isInstance)
            .map(StandardCard.class::cast)
            .filter(held -> held.equals(mighty) || held.suit() != card.suit())
            .filter(held -> facts.isMasterLead(new StandardPlay(held, false)))
            .count();
    int tricksLeft = 10 - view.trickNumber().value();
    return entries < entriesNeeded || tricksLeft < roundsToClear + entriesNeeded + 1;
  }

  /** 일반 탑카를 보존하고 짧아서 살아남기 어려운 점수부터 안전하게 지원합니다. */
  private static int supportPriority(Action action, View view, PlayFacts facts) {
    StandardCard card = (StandardCard) action.card();
    long length =
        view.hand().stream()
            .filter(held -> held instanceof StandardCard standard && standard.suit() == card.suit())
            .count();
    return (facts.isSuitTop(card) ? 100 : 0) + (int) length * 10 + card.rank().value();
  }

  /** 노기루 수비에서는 긴 문양을 보존하고 짧은 비점수 문양부터 비웁니다. */
  private static int discardPriority(Action action, View view, PlayFacts facts) {
    StandardCard card = (StandardCard) action.card();
    long length =
        view.hand().stream()
            .filter(held -> held instanceof StandardCard standard && standard.suit() == card.suit())
            .count();
    int gun = card.equals(Rules.gun(view.contract().trump())) ? 15 : 0;
    int coverage = mighty.ai.play.friend.FriendReturnReserve.protects(view, card) ? 80 : 0;
    return coverage
        + (int) length * 20
        + card.rank().value()
        + gun
        + (view.contract().trump() != Trump.NO_TRUMP && view.contract().trump().matches(card.suit())
            ? 50
            : 0);
  }
}
