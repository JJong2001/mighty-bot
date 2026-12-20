package mighty.ai.play;

import mighty.game.Role;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.Joker;
import mighty.model.StandardCard;
import mighty.model.Suit;
import mighty.model.Trump;

/** 점수 여부와 앞으로의 승리·부기루 전개 가치를 분리합니다. */
public final class CardResources {

  private final View view;
  private final PlayFacts facts;
  private final boolean reuse;
  private final java.util.Map<mighty.game.action.Action, java.util.Map<Suit, ProtectionOutlook>>
      protection = new java.util.HashMap<>();
  private final java.util.Map<mighty.game.action.Action, Integer> losses =
      new java.util.HashMap<>();
  private final java.util.Map<mighty.game.action.Action, Integer> exposures =
      new java.util.HashMap<>();
  private final java.util.Map<Card, Integer> costs = new java.util.HashMap<>();
  private int protectionComputations;
  private int exposureComputations;

  int protectionComputations() {
    return protectionComputations;
  }

  int exposureComputations() {
    return exposureComputations;
  }

  public CardResources(View view, PlayFacts facts) {
    this.view = view;
    this.facts = facts;
    this.reuse = facts.reusesCalculations();
  }

  public record ProtectionOutlook(
      StandardCard highest,
      int lowerCover,
      int minimumRounds,
      int maximumRounds,
      boolean survivesWorst,
      int protectedPoints,
      boolean jokerRemains,
      boolean captureCanReplaceRound,
      boolean callVulnerable) {}

  /** 현재 구의 소비와 이후 일반 상위 회전을 분리한 공통 자원 계산입니다. */
  public ProtectionOutlook after(mighty.game.action.Action action, mighty.model.Suit suit) {
    if (!reuse) return computeProtection(action, suit);
    return protection
        .computeIfAbsent(action, ignored -> new java.util.EnumMap<>(Suit.class))
        .computeIfAbsent(suit, ignored -> computeProtection(action, suit));
  }

  private ProtectionOutlook computeProtection(mighty.game.action.Action action, Suit suit) {
    protectionComputations++;
    var mighty = Rules.mighty(view.contract().trump());
    var held =
        view.hand().stream()
            .filter(
                c ->
                    (action == null || !c.equals(action.card()))
                        && c instanceof StandardCard st
                        && st.suit() == suit
                        && !c.equals(mighty))
            .map(StandardCard.class::cast)
            .sorted(
                java.util.Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed())
            .toList();
    boolean joker =
        view.hand().contains(Joker.INSTANCE)
            && (action == null || !(action.card() instanceof Joker));
    boolean call =
        facts.cards().outsideCards().contains(Rules.gun(view.contract().trump()))
            && facts.locations().possibleHolders(Rules.gun(view.contract().trump())).stream()
                .anyMatch(seat -> !facts.teams().isAlly(seat))
            && !view.hand().contains(mighty);
    if (held.isEmpty()) return new ProtectionOutlook(null, 0, 0, 0, false, 0, joker, false, call);
    var top = held.get(0);
    var blockers =
        facts.cards().outsideCards(suit).stream()
            .filter(
                c ->
                    !c.equals(mighty)
                        && c.rank().value() > top.rank().value()
                        && !facts.locations().possibleHolders(c).isEmpty())
            .toList();
    int maximum = 0, forced = 0;
    java.util.Set<mighty.game.Seat> possible = new java.util.HashSet<>();
    for (var seat : view.context().playOrder().seats()) {
      int count =
          (int)
              blockers.stream()
                  .filter(c -> facts.locations().possibleHolders(c).contains(seat))
                  .count();
      if (count > 0) possible.add(seat);
      maximum =
          Math.max(maximum, Math.min(count, facts.locations().countRange(seat, suit).maximum()));
      forced =
          Math.max(
              forced,
              (int)
                  blockers.stream()
                      .filter(
                          c -> facts.locations().possibleHolders(c).equals(java.util.Set.of(seat)))
                      .count());
    }
    int minimum =
        Math.max(
            forced,
            blockers.isEmpty()
                ? 0
                : (blockers.size() + Math.max(1, possible.size()) - 1)
                    / Math.max(1, possible.size()));
    if (!(view.privateInfo() instanceof mighty.game.observation.DeclarerInfo)) minimum = 0;
    maximum = Math.max(minimum, maximum);
    int cover = held.size() - 1;
    int points = (int) held.stream().filter(c -> c.points() > 0 && facts.isSuitTop(c)).count();
    boolean capture =
        joker
            && !call
            && (!facts.cards().outsideCards().contains(mighty)
                || facts.currentWinner().filter(p -> p.action().card().equals(mighty)).isPresent());
    return new ProtectionOutlook(
        top, cover, minimum, maximum, cover >= maximum, points, joker, capture, call);
  }

  public java.util.Optional<PlayDecision> protectiveJoker(
      java.util.List<mighty.game.action.Action> legal, PlayDecision selected) {
    // 노기루 프렌드는 일반 탑카의 점수를 지키기 위해 주공 지원 수순을 덮지 않습니다.
    if (view.trick().isEmpty()
        || (view.role() == Role.FRIEND && view.contract().trump() == Trump.NO_TRUMP)) {
      return java.util.Optional.empty();
    }
    var joker = legal.stream().filter(a -> a.card() instanceof Joker).findFirst();
    if (joker.isEmpty()) return java.util.Optional.empty();
    var suit = facts.conditions().leadSuit();
    var following =
        PlaySupport.ordinary(legal, view).stream()
            .filter(a -> ((StandardCard) a.card()).suit() == suit)
            .toList();
    if (following.isEmpty()) return java.util.Optional.empty();
    var winner = facts.currentWinner().orElseThrow();
    var mightyCard = Rules.mighty(view.contract().trump());
    if (view.role() == Role.DECLARER
        && view.contract().trump() == Trump.NO_TRUMP
        && view.context().friendStatus() instanceof mighty.game.friend.UnrevealedFriend
        && view.friendSelection() instanceof mighty.game.friend.CardFriend called
        && called.card().equals(mightyCard)
        && winner.action().card() instanceof StandardCard top && top.suit() == mightyCard.suit()
        && facts.isSuitTop(top)
        && facts.teams().isLikelyAlly(winner.seat())
        && facts.locations().possibleHolders(mightyCard).contains(winner.seat())) {
      // 미공개 지정 프렌드의 탑카는 조커로 덮지 않아도 점수를 실을 수 있습니다.
      return java.util.Optional.empty();
    }
    var cheap = PlaySupport.cheapest(following, view);
    var saved = after(joker.get(), suit);
    // 주공이 마이티로 같은 구를 잡으면 조커와 똑같이 일반 카드를 보존합니다.
    var baseline = view.role() == Role.DECLARER && selected.action().card().equals(mightyCard)
        ? selected.action() : cheap;
    var spent = after(baseline, suit);
    boolean mighty =
        facts
            .currentWinner()
            .orElseThrow()
            .action()
            .card()
            .equals(Rules.mighty(view.contract().trump()));
    boolean wasted = mighty || facts.allyWinning() || !facts.winningActions().contains(cheap);
    boolean protectsPoints =
        wasted
            && saved.protectedPoints() > spent.protectedPoints()
            && following.stream().noneMatch(a -> a.card().points() == 0);
    boolean establishesDefense =
        view.contract().trump().matches(suit)
            && saved.survivesWorst()
            && !spent.survivesWorst()
            && (mighty && !spent.captureCanReplaceRound()
                || !facts.allyWinning()
                    && facts.winningActions().contains(joker.get())
                    && facts.currentWinner().orElseThrow().action().card()
                        instanceof StandardCard blocking
                    && saved.highest() != null
                    && blocking.suit() == suit
                    && blocking.rank().value() > saved.highest().rank().value());
    boolean protectsRuffReserve = false;
    if (mighty
        && view.role() == Role.OPPOSITION
        && !facts.allyWinning()
        && view.contract().trump().matches(suit)
        && joker.get() instanceof mighty.game.action.JokerFollow
        && !view.trickNumber().isFirst()
        && !view.trickNumber().isLast()) {
      long pointTrumps = following.stream().filter(a -> a.card().points() > 0).count();
      // 점수 기루 한 장과 그 받침만 남기는 데에는 조커의 다음 승리 기회를 우선합니다.
      if (saved.lowerCover() == 1 && pointTrumps == 1) {
        establishesDefense = false;
      }
      // 상위를 지킬 수 있더라도 물패 한 장이 남으면 다른 문양에서 간할 선택지가 생깁니다.
      protectsRuffReserve =
          pointTrumps > 1
              && cheap.card().points() == 0
              && saved.callVulnerable()
              && spent.survivesWorst()
              && saved.lowerCover() > saved.maximumRounds()
              && hasSideRuffOpportunity(suit);
    }
    if (protectsPoints || establishesDefense || protectsRuffReserve)
      return java.util.Optional.of(
          new PlayDecision(
              joker.get(),
              protectsPoints
                  ? "비점수 조커로 독립적인 일반 탑의 점수를 보호합니다."
                  : protectsRuffReserve
                      ? "마이티 구에 조커를 써서 점수 기루와 별도로 다음 사이드 간에 쓸 기루를 남깁니다."
                      : mighty
                          ? "현재 마이티 구의 물패 소비를 피하고 콜로 사라질 수 있는 조커 대신 장수 수비를 확립합니다."
                          : "조커로 현재 상위를 포획하고 남긴 받침으로 다른 상위를 버텨 일반 점수 기루를 살립니다."));
    return java.util.Optional.empty();
  }

  private boolean hasSideRuffOpportunity(Suit trump) {
    return java.util.Arrays.stream(Suit.values())
        .filter(suit -> suit != trump)
        .filter(suit -> facts.locations().countRange(view.self(), suit).maximum() == 0)
        .anyMatch(suit -> facts.cards().outsideCount(suit) > 0);
  }

  /** 같은 점수를 지원해도 남은 기루 수비와 독립 탑의 손실은 다릅니다. */
  public int controlLoss(mighty.game.action.Action action) {
    return reuse
        ? losses.computeIfAbsent(action, this::computeControlLoss)
        : computeControlLoss(action);
  }

  private int computeControlLoss(mighty.game.action.Action action) {
    int loss = 0;
    for (Suit suit : Suit.values()) {
      if (view.role() == Role.OPPOSITION
          && !view.contract().trump().matches(suit)
          && facts.locations().remainingResources(view.context().declarer()).nonTrumps().maximum()
              == 0) continue;
      var before = after(null, suit);
      var remaining = after(action, suit);
      if (before.highest() == null) continue;
      if ((view.contract().trump().matches(suit) || before.highest().points() > 0)
          && before.maximumRounds() > 0
          && before.survivesWorst()
          && !remaining.survivesWorst())
        // 일반 문양의 잠재 한 구와, 간·순회까지 제어하는 기루 수비는 기능이 다릅니다.
        loss += view.contract().trump().matches(suit) ? 4 : 1;
      loss += Math.max(0, before.protectedPoints() - remaining.protectedPoints());
    }
    if (action.card() instanceof StandardCard used
        && view.contract().trump().matches(used.suit())
        && !facts.winningActions().contains(action)) {
      loss += 2 * Math.max(0, potentialRuffs(null) - potentialRuffs(action));
    }
    return loss;
  }

  /** 같은 문양의 서열 수비와 별도로 결장 사이드의 간 기회를 셉니다. 확정 승수는 아닙니다. */
  private int potentialRuffs(mighty.game.action.Action spent) {
    if (view.contract().trump() == Trump.NO_TRUMP) return 0;
    long own =
        view.hand().stream()
            .filter(c -> c instanceof StandardCard s && view.contract().trump().matches(s.suit()))
            .filter(c -> spent == null || !c.equals(spent.card()))
            .count();
    long opportunities =
        java.util.Arrays.stream(Suit.values())
            .filter(s -> !view.contract().trump().matches(s))
            .filter(s -> facts.locations().countRange(view.self(), s).maximum() == 0)
            .filter(s -> new TrickContinuation(view, facts).canRetainOwnRuff(s, spent))
            .filter(
                s ->
                    view.context().playOrder().seats().stream()
                        .anyMatch(
                            seat ->
                                !facts.teams().isAlly(seat)
                                    && facts.locations().countRange(seat, s).maximum() > 0))
            .count();
    return (int) Math.min(own, opportunities);
  }

  /** 지는 제출도 받침·간·현재 실점을 비교합니다. 강제 응답과 승리 확보는 바꾸지 않습니다. */
  public PlayDecision preserveDiscardControls(
      PlayDecision selected, java.util.List<mighty.game.action.Action> legal) {
    if (view.trick().isEmpty()
        || !(selected.action().card() instanceof StandardCard)
        || facts.winningActions().contains(selected.action())
        || selected.keepSelectedRank()
            && (view.contract().trump().matches(facts.conditions().leadSuit())
                || view.role() == Role.OPPOSITION && selected.action().card().points() > 0)
        || facts.conditions().jokerCalled()
        || facts.cards().isDesignatedFriendCard(selected.action().card())) return selected;
    if (ScoreSupport.decisive(view, facts, legal).isPresent()) return selected;
    int selectedLoss = controlLoss(selected.action());
    int selectedExposure = forcedPointExposure(selected.action());
    if (selectedLoss == 0 && selectedExposure == 0) return selected;
    boolean securedSupport = facts.isAllyTrickSecured();
    return PlaySupport.ordinary(legal, view).stream()
        .filter(a -> !facts.winningActions().contains(a))
        .filter(
            a ->
                controlLoss(a) < selectedLoss
                    || controlLoss(a) == selectedLoss && forcedPointExposure(a) < selectedExposure)
        .filter(a -> PointExposurePlan.allows(view, facts, a))
        .filter(
            a ->
                a.card().points() <= selected.action().card().points()
                    || securedSupport
                    || controlLoss(a) < selectedLoss)
        .filter(a -> !securedSupport || a.card().points() >= selected.action().card().points())
        .filter(
            a ->
                facts.allyWinning()
                    || a.card().points() <= selected.action().card().points()
                    || !ScoreSupport.lossWouldDefeatContract(view, facts, a.card().points()))
        .min(
            java.util.Comparator.<mighty.game.action.Action>comparingInt(
                    a -> controlLoss(a) + (facts.allyWinning() ? 0 : a.card().points()))
                .thenComparing(supportOrder()))
        .map(a -> new PlayDecision(a, selected.reason() + " 제출 후 문양 받침과 이후 간 기회를 비교해 수비를 보존합니다."))
        .orElse(selected);
  }

  /** 물패를 버린 뒤 비탑 점수만 남아 강제로 노출되는 양입니다. 승격 가능성과는 구분합니다. */
  public int forcedPointExposure(mighty.game.action.Action action) {
    return reuse
        ? exposures.computeIfAbsent(action, this::computeExposure)
        : computeExposure(action);
  }

  private int computeExposure(mighty.game.action.Action action) {
    exposureComputations++;
    int exposed = 0;
    var mighty = Rules.mighty(view.contract().trump());
    for (Suit suit : Suit.values()) {
      var remaining =
          view.hand().stream()
              .filter(
                  c ->
                      !c.equals(action.card())
                          && c instanceof StandardCard ordinary
                          && ordinary.suit() == suit
                          && !c.equals(mighty))
              .map(StandardCard.class::cast)
              .toList();
      if (remaining.isEmpty()) continue;
      int high = remaining.stream().mapToInt(c -> c.rank().value()).max().orElseThrow();
      boolean blocked =
          facts.cards().outsideCards(suit).stream().anyMatch(c -> c.rank().value() > high);
      if (blocked && remaining.stream().allMatch(c -> c.points() > 0)) exposed += remaining.size();
    }
    return exposed;
  }

  public java.util.Comparator<mighty.game.action.Action> supportOrder() {
    return java.util.Comparator.comparingInt(this::controlLoss)
        .thenComparingInt(this::forcedPointExposure)
        .thenComparingInt(a -> preservationCost(a.card()));
  }

  private boolean securedSuitedFriendTrick() {
    return view.role() == Role.DECLARER
        && view.contract().trump() != Trump.NO_TRUMP
        && view.context().friendStatus() instanceof mighty.game.friend.RevealedFriend friend
        && facts.currentWinner().filter(w -> w.seat().equals(friend.seat()) && facts.isSecured(w))
            .isPresent();
  }

  /** Bank a point now if keeping the blocked honor does not leave a supported line to win it. */
  java.util.Optional<PlayDecision> feedBlockedSidePoint(java.util.List<mighty.game.action.Action> legal) {
    if (!securedSuitedFriendTrick() || facts.conditions().jokerCalled()
        || view.trickNumber().isLast()) return java.util.Optional.empty();
    var trump = view.contract().trump();
    var mighty = Rules.mighty(trump);
    var winners = facts.winningActions();
    return PlaySupport.ordinary(legal, view).stream()
        .filter(a -> a instanceof mighty.game.action.StandardPlay p && !p.call())
        .filter(a -> a.card().points() > 0 && !a.card().equals(Rules.gun(trump))
            && !facts.cards().isDesignatedFriendCard(a.card()) && !winners.contains(a))
        .filter(a -> {
          var card = (StandardCard) a.card();
          return card.suit() != facts.conditions().leadSuit() && !trump.matches(card.suit())
              && !facts.isSuitTop(card) && blockedSidePointHasNoSupportedRun(card, mighty);
        })
        .min(supportOrder())
        .map(a -> new PlayDecision(a,
            "프렌드가 확실히 먹는 구에 막힌 점수카드를 털고, 나중에 맞을 낮은 카드를 남깁니다.",
            true));
  }

  private boolean blockedSidePointHasNoSupportedRun(StandardCard card, StandardCard mighty) {
    var suit = card.suit();
    var shape = SuitDevelopment.analyze(view, facts, suit);
    if (shape.held().isEmpty() || !shape.held().get(0).equals(card)
        || shape.held().stream().noneMatch(c -> c.points() == 0)) return false;
    var outside = facts.cards().outsideCards(suit).stream().filter(c -> !c.equals(mighty)).toList();
    var locations = facts.locations();
    // A seat that may hold the blocker can potentially duck with any ordinary card in the suit.
    // Check how long it can hold out, not merely how many ranks beat our honor.
    int rounds = shape.blockers().stream()
        .flatMap(c -> locations.possibleHolders(c).stream())
        .distinct().filter(seat -> !facts.teams().isAlly(seat))
        .mapToInt(seat -> Math.min(locations.countRange(seat, suit).maximum(),
            (int) outside.stream().filter(c -> locations.possibleHolders(c).contains(seat)).count()))
        .max().orElse(0);
    if (rounds == 0) return false; // Do not assume a friendly blocker will duck.

    var routes = ControlRecoveryPlan.development(view, facts, shape, null).routes();
    var safe = routes.stream().filter(r -> !r.callVulnerable() && !r.canBeOvertaken()).toList();
    int jokerRound = safe.stream().anyMatch(r -> r.card() == Joker.INSTANCE) ? 1 : 0;
    int independentRecoveries = (int) safe.stream()
        .filter(r -> !r.needsReturn() && r.card() != Joker.INSTANCE).count();
    // A surviving top trump can regain control on a suitable side return. An unrelated side
    // top does not return the lead on its own, and Joker cannot both clear and regain it.
    int trumpRecoveries = (int) routes.stream()
        .filter(r -> r.card() instanceof StandardCard c && !c.equals(mighty)
            && view.contract().trump().matches(c.suit()) && facts.isSuitTop(c))
        .count();
    int later = 10 - view.trickNumber().value();
    int clearingLosses = Math.max(0, rounds - jokerRound);
    return rounds >= later || clearingLosses >= shape.held().size()
        || clearingLosses > independentRecoveries + trumpRecoveries;
  }

  /** 확보된 아군 구에서 물패 폐기가 막힌 점수만 남기면, 개발·회수 가능성과 비교합니다. */
  public PlayDecision preservePointCover(
      PlayDecision selected, java.util.List<mighty.game.action.Action> legal) {
    if (securedSuitedFriendTrick()
        && selected.action() instanceof mighty.game.action.StandardPlay p && !p.call()
        && p.card().suit() != facts.conditions().leadSuit()
        && !view.contract().trump().matches(p.card().suit())
        && !p.card().equals(Rules.mighty(view.contract().trump()))
        && !facts.cards().isDesignatedFriendCard(p.card())
        && !facts.winningActions().contains(p)) {
      if (p.card().points() > 0 && !facts.isSuitTop(p.card())) return selected;
      var point = feedBlockedSidePoint(legal);
      return point.isPresent() && point.get().action().card().points() >= p.card().points()
          ? point.get() : selected;
    }

    if (view.trick().isEmpty()
        || !facts.allyWinning()
        || !facts.isSecured(facts.currentWinner().orElseThrow())
        || !(selected.action().card() instanceof StandardCard water)
        || water.points() != 0
        || view.contract().trump().matches(water.suit())
        || facts.winningActions().contains(selected.action())) return selected;
    var friendPoint = collectUnrealizedFriendPromotion(water, legal);
    if (friendPoint.isPresent()) return friendPoint.get();
    if (independentDevelopment(water.suit(), water)) return selected;
    int exposure = forcedPointExposure(selected.action());
    if (exposure == 0) return selected;
    return PlaySupport.ordinary(legal, view).stream()
        .filter(a -> ((StandardCard) a.card()).suit() == water.suit())
        .filter(a -> a.card().points() > 0 && !facts.isSuitTop(a.card()))
        .filter(a -> !facts.winningActions().contains(a))
        .filter(a -> forcedPointExposure(a) < exposure)
        .filter(a -> controlLoss(a) <= controlLoss(selected.action()))
        .min(supportOrder())
        .map(
            a ->
                new PlayDecision(
                    a, selected.reason() + " 물패 폐기 후 강제로 노출될 점수를 아군 승리에 처리하고 받침을 남깁니다."))
        .orElse(selected);
  }

  /** A hypothetical promoted side honor does not outrank a point the friend already owns. */
  private java.util.Optional<PlayDecision> collectUnrealizedFriendPromotion(
      StandardCard water, java.util.List<mighty.game.action.Action> legal) {
    if (view.role() != Role.DECLARER || water.suit() == facts.conditions().leadSuit()
        || !(view.context().friendStatus() instanceof mighty.game.friend.RevealedFriend friend)
        || !facts.currentWinner().orElseThrow().seat().equals(friend.seat())) {
      return java.util.Optional.empty();
    }
    var shape = SuitDevelopment.analyze(view, facts, water.suit());
    // Do not overwrite point ordering within an honor chain or while another low cover remains.
    if (shape.blockers().isEmpty() || shape.held().isEmpty()
        || shape.held().stream().filter(c -> !c.equals(water)).skip(1).findAny().isPresent())
      return java.util.Optional.empty();
    var high = shape.held().get(0);
    if (high.points() == 0 || facts.isSuitTop(high)) return java.util.Optional.empty();
    var pointsNow = PlaySupport.ordinary(legal, view).stream()
        .filter(a -> a.card().equals(high) && !facts.winningActions().contains(a))
        .findFirst();
    if (pointsNow.isEmpty() || forcedPointExposure(pointsNow.get()) >= forcedPointExposure(
        new mighty.game.action.StandardPlay(water, false))) return java.util.Optional.empty();

    var mighty = Rules.mighty(view.contract().trump());
    long outsideFollowers = facts.cards().outsideCards(water.suit()).stream()
        .filter(c -> !c.equals(mighty)).count();
    long lowerKept = shape.held().stream().filter(c -> !c.equals(high) && !c.equals(water)).count();
    int left = 10 - view.trickNumber().value();
    // Count a special at most once; another ordinary top does not itself clear this suit.
    // Give every available lower card a full round, without assuming blockers follow together.
    long safeCover = ControlRecoveryPlan.development(view, facts, shape, water).routes().stream()
        .filter(r -> !r.needsReturn() && !r.callVulnerable() && !r.canBeOvertaken())
        .count();
    long maxRoundsBeforePayoff = Math.min(left - 1L, lowerKept + safeCover);
    if (maxRoundsBeforePayoff >= outsideFollowers) return java.util.Optional.empty();

    return pointsNow.map(a -> new PlayDecision(a,
        "프렌드가 확보한 구에 막힌 점수를 넣고, 외부 상위를 뺄 수순이 모자라므로 나중에 맞을 물패를 남깁니다.", true));
  }

  /** 장수만으로 개발을 확정하지 않고, 상위 제거 뒤 실제로 쓸 자력 회수 수단을 확인합니다. */
  public boolean independentDevelopment(Suit suit, Card spent) {
    var development = SuitDevelopment.analyze(view, facts, suit);
    var recovery = ControlRecoveryPlan.development(view, facts, development, spent);
    return development.canDevelop()
        && recovery.routes().stream()
            .anyMatch(r -> !r.needsReturn() && !r.callVulnerable() && !r.canBeOvertaken());
  }

  /** 간의 현재 확보 결과가 같을 때만 행동 후 탑·받침을 더 남기는 수를 비교합니다. */
  public PlayDecision preserveRuffControls(
      PlayDecision selected, java.util.List<mighty.game.action.Action> legal) {
    if (view.trick().isEmpty()
        || facts.allyWinning()
        || view.contract().trump().matches(facts.conditions().leadSuit())
        || !(selected.action().card() instanceof StandardCard used)
        || !view.contract().trump().matches(used.suit())
        || !facts.winningActions().contains(selected.action())
        || !facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), selected.action())))
      return selected;
    return PlaySupport.ordinary(legal, view).stream()
        .filter(a -> view.contract().trump().matches(((StandardCard) a.card()).suit()))
        .filter(facts.winningActions()::contains)
        .filter(a -> facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), a)))
        .filter(a -> controlLoss(a) < controlLoss(selected.action()))
        .filter(
            a -> {
              int target =
                  view.role() == Role.OPPOSITION
                      ? 21 - view.contract().points()
                      : view.contract().points();
              int captured =
                  facts.board().planAfter(view, selected.action()).captured() + facts.trickPoints();
              return captured + selected.action().card().points() < target
                  || captured + a.card().points() >= target;
            })
        .min(supportOrder())
        .map(a -> new PlayDecision(a, selected.reason() + " 같은 승리를 확보하며 남는 탑과 받침을 보존하는 간을 선택합니다."))
        .orElse(selected);
  }

  /** 동료 승리를 유지하는 물패와 직접 점수를 확보하는 수를 행동 후 자원 기준으로 비교합니다. */
  public PlayDecision collectAdditionalPoint(
      PlayDecision selected, java.util.List<mighty.game.action.Action> legal) {
    if (selected.action().card().points() > 0
        || facts.cards().isDesignatedFriendCard(selected.action().card())
        || selected.action() instanceof mighty.game.action.StandardPlay called && called.call())
      return selected;
    boolean leading = view.trick().isEmpty();
    boolean securedAlly =
        !leading && facts.allyWinning() && facts.isSecured(facts.currentWinner().orElseThrow());
    var candidates =
        PlaySupport.ordinary(legal, view).stream()
            .filter(a -> a.card().points() > selected.action().card().points())
            .filter(
                a ->
                    !facts.cards().isDesignatedFriendCard(a.card())
                        && !a.card().equals(Rules.gun(view.contract().trump())))
            .filter(
                a ->
                    facts.board().planAfter(view, a).leadProspect()
                            == BoardInference.LeadProspect.OWN_SIDE
                        || sameSuitHigher(selected.action(), a)
                            && facts.board().opponentsControlRemainder(view, selected.action())
                            && facts.board().opponentsControlRemainder(view, a))
            .filter(
                a -> {
                  boolean closesWindow =
                      facts.board().opponentsControlRemainder(view, a)
                          && facts.board().opponentsControlRemainder(view, selected.action());
                  if (!closesWindow && view.role() == Role.OPPOSITION && securedAlly
                      && facts.board().guaranteedPointTrump(view, (StandardCard) a.card())
                      && facts.board().planAfter(view, a).pointsNeededToSet().orElse(1) > 0) {
                    return false;
                  }
                  if (!closesWindow
                      && (selected.keepSelectedRank()
                          || leading
                          || !securedAlly
                          || facts.winningActions().contains(selected.action())
                          || !facts.winningActions().contains(a))) return false;
                  return (closesWindow
                          || controlLoss(a) <= controlLoss(selected.action())
                              && forcedPointExposure(a) <= forcedPointExposure(selected.action()))
                      && (leading || retainsFriendlyAccess(a));
                })
            .min(supportOrder());
    return candidates
        .map(
            a ->
                new PlayDecision(
                    a, selected.reason() + " 이번 확보 점수와 제출 후 남은 통제·회수 및 후속 득점 기회를 비교합니다.", true))
        .orElse(selected);
  }

  private boolean sameSuitHigher(mighty.game.action.Action low, mighty.game.action.Action high) {
    return low instanceof mighty.game.action.StandardPlay first
        && !first.call()
        && high instanceof mighty.game.action.StandardPlay second
        && !second.call()
        && first.card().suit() == second.card().suit()
        && second.card().rank().value() > first.card().rank().value();
  }

  private boolean retainsFriendlyAccess(mighty.game.action.Action spent) {
    if (view.role() != Role.FRIEND
        || !facts.currentWinner().orElseThrow().seat().equals(view.context().declarer()))
      return true;
    // 프렌드는 점수 한 장 때문에 주공의 선을 빼앗고 반환할 수 없게 만들지 않습니다.
    var continuation = new TrickContinuation(view, facts);
    return view.hand().stream()
        .filter(StandardCard.class::isInstance)
        .map(StandardCard.class::cast)
        .filter(c -> !c.equals(spent.card()) && !c.equals(Rules.mighty(view.contract().trump())))
        .map(c -> new mighty.game.action.StandardPlay(c, false))
        .map(continuation::alliedLeadAfter)
        .flatMap(java.util.Optional::stream)
        .anyMatch(
            o ->
                o.ally().equals(view.context().declarer())
                    && !o.counterRisk()
                    && facts
                        .locations()
                        .possibleHolders(o.control())
                        .equals(java.util.Set.of(o.ally())));
  }

  /** 외부 상대 서열과 현재 승리가 같은 후보에서는 점수를 먼저 확보합니다. */
  public PlayDecision collectEquivalentPoint(
      PlayDecision selected, java.util.List<mighty.game.action.Action> legal) {
    if (view.trick().isEmpty()) return collectEquivalentLeadPoint(selected, legal);
    if (selected.keepSelectedRank()
        || !(selected.action() instanceof mighty.game.action.StandardPlay play)
        || play.call()
        || play.card().equals(Rules.mighty(view.contract().trump()))
        || !facts.winningActions().contains(play)
        || !facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), play))) return selected;
    var alternative =
        PlaySupport.ordinary(legal, view).stream()
            .filter(a -> a instanceof mighty.game.action.StandardPlay p && !p.call())
            .filter(a -> ((StandardCard) a.card()).suit() == play.card().suit())
            .filter(a -> a.card().points() > play.card().points())
            .filter(a -> equivalent(play.card(), (StandardCard) a.card()))
            .filter(facts.winningActions()::contains)
            .filter(a -> facts.isSecured(new mighty.game.trick.PublicPlay(view.self(), a)))
            .min(java.util.Comparator.comparingInt(a -> ((StandardCard) a.card()).rank().value()));
    return alternative
        .map(
            a ->
                new PlayDecision(
                    a, selected.reason() + " 외부 중간 카드가 없어 같은 서열 기능을 남기면서 점수를 먼저 확보합니다.", true))
        .orElse(selected);
  }

  private PlayDecision collectEquivalentLeadPoint(
      PlayDecision selected, java.util.List<mighty.game.action.Action> legal) {
    if (selected.keepSelectedRank()
        || !(selected.action() instanceof mighty.game.action.StandardPlay p)
        || p.call()
        || facts.board().planAfter(view, selected.action()).leadProspect()
            != BoardInference.LeadProspect.OWN_SIDE) return selected;
    return PlaySupport.ordinary(legal, view).stream()
        .filter(a -> a instanceof mighty.game.action.StandardPlay q && !q.call())
        .filter(
            a ->
                ((StandardCard) a.card()).suit() == p.card().suit()
                    && a.card().points() > p.card().points())
        .filter(a -> equivalent(p.card(), (StandardCard) a.card()))
        .filter(
            a ->
                facts.board().planAfter(view, a).leadProspect()
                    == BoardInference.LeadProspect.OWN_SIDE)
        .min(supportOrder())
        .map(
            a ->
                new PlayDecision(
                    a, selected.reason() + " 선출 후 같은 서열 기능을 남길 수 있어 점수를 먼저 확보합니다.", true))
        .orElse(selected);
  }

  private boolean equivalent(StandardCard first, StandardCard second) {
    var gun = Rules.gun(view.contract().trump());
    if (first.equals(gun)
        || second.equals(gun)
        || facts.cards().isDesignatedFriendCard(first)
        || facts.cards().isDesignatedFriendCard(second)) return false;
    int low = Math.min(first.rank().value(), second.rank().value());
    int high = Math.max(first.rank().value(), second.rank().value());
    return facts.cards().outsideCards(first.suit()).stream()
        .filter(c -> !c.equals(Rules.mighty(view.contract().trump())))
        .noneMatch(c -> c.rank().value() > low && c.rank().value() < high);
  }

  public boolean reserved(Card card) {
    if (!(card instanceof StandardCard standard)) {
      return true;
    }
    return card.equals(Rules.mighty(view.contract().trump()))
        || facts.isSuitTop(card)
        || mighty.ai.play.friend.FriendReturnReserve.protects(view, card)
        || mighty.ai.play.opposition.OppositionGuards.protectsDevelopment(
            view, facts, standard.suit())
        || primaryWinner(standard)
        || developmentRole(standard);
  }

  private boolean primaryWinner(StandardCard card) {
    if (view.role() != mighty.game.Role.DECLARER
        || view.contract().trump() != mighty.model.Trump.NO_TRUMP) {
      return false;
    }
    java.util.List<Card> original = new java.util.ArrayList<>(view.hand());
    facts.cards().publicHistory().completedPlays().stream()
        .filter(p -> p.seat().equals(view.self()))
        .forEach(p -> original.add(p.action().card()));
    var hand = mighty.ai.bidding.BiddingHand.from(original);
    var primary =
        java.util.Arrays.stream(mighty.model.Suit.values())
            .max(
                java.util.Comparator.<mighty.model.Suit>comparingInt(s -> hand.holding(s).size())
                    .thenComparingInt(s -> -s.ordinal()))
            .orElseThrow();
    return card.suit() == primary;
  }

  private boolean developmentRole(StandardCard card) {
    if (view.contract().trump().matches(card.suit())) {
      return false;
    }
    var plan = SuitDevelopment.analyze(view, facts, card.suit());
    // Q와 낮은 탐색 카드는 남기고 T 같은 중간 비탑 점수는 동료에게 지원할 수 있습니다.
    return plan.canDevelop()
        && (plan.held().get(0).equals(card) || plan.probingCard().equals(card));
  }

  /** 실제 운영 문양의 수비 장수는 다른 문양의 독립 탑카보다 먼저 보존합니다. */
  public int retentionPriority(Card card) {
    if (!(card instanceof StandardCard standard)
        || card.equals(Rules.mighty(view.contract().trump()))) {
      return 3;
    }
    if (mighty.ai.play.opposition.OppositionGuards.protectsDevelopment(
        view, facts, standard.suit())) {
      return 2;
    }
    return reserved(card) ? 1 : 0;
  }

  /** 일반 물패를 먼저 버리되, 확인된 수비의 받침까지 점수보다 먼저 버리지는 않습니다. */
  public int discardTier(Card card) {
    int retention = retentionPriority(card);
    if (retention >= 2) {
      return retention;
    }
    return card.points() == 0 ? 0 : 1;
  }

  /** 강제 따라내기 등 보존할 수 없는 경우에는 손실이 작은 자원부터 선택합니다. */
  public int preservationCost(Card card) {
    return reuse
        ? costs.computeIfAbsent(card, this::computePreservationCost)
        : computePreservationCost(card);
  }

  private int computePreservationCost(Card card) {
    if (card.equals(Rules.mighty(view.contract().trump()))) {
      return 2100;
    }
    if (card instanceof Joker) {
      return 2000;
    }
    StandardCard standard = (StandardCard) card;
    return retentionPriority(card) * 500
        + (view.contract().trump().matches(standard.suit()) ? 100 : 0)
        + standard.rank().value();
  }
}
