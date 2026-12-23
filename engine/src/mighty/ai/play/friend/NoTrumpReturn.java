package mighty.ai.play.friend;

import java.util.*;
import mighty.ai.play.CardLocationInference.VoidEvidence;
import mighty.ai.play.FollowStrategy;
import mighty.ai.play.FriendSupportIntent;
import mighty.ai.play.NoTrumpExtraSupport;
import mighty.ai.play.PlayDecision;
import mighty.ai.play.PlayFacts;
import mighty.ai.play.PlaySupport;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.bidding.*;
import mighty.game.friend.CardFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 프렌드에게 보인 공약과 트릭만으로 주공의 반환 요청을 읽습니다. */
final class NoTrumpReturn {

  static final String FULL_AWARD_EXPERIMENT = "mighty.experimental.friendFullAwardReturn";

  private NoTrumpReturn() {}

  static final String HONOR_RETURN_EXPERIMENT = "mighty.experimental.noTrumpJokerReturnSignal";

  static final String ORDERED_FULL_RETURN = "mighty.experimental.friendOrderedFullReturn";

  /** D14-A: honor explicit 20-level order after an actual public lead transfer. */
  static Optional<PlayDecision> afterOrderedFullCall(View view, PlayFacts facts,
      List<Action> ordinary) {
    if (!mighty.ai.PersonalStrategyDefaults.enabled(ORDERED_FULL_RETURN)
        || !view.contract().equals(new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP))) {
      return Optional.empty();
    }
    var requests = PublicContractHistory.explicitFullNoTrumpReturns(view.context().contractHistory());
    if (requests.isEmpty()) return Optional.empty();
    var declarer = view.context().declarer();
    var history = view.context().history();
    int i = history.size() - 1;
    // Defer to a provable side cash without losing the pending return. Once we
    // have led a requested suit, don't keep spending it just because it was announced.
    while (i >= 0 && history.get(i).leader().equals(view.self())
        && history.get(i).winner().equals(view.self())) {
      var trick = history.get(i);
      var suit = Rules.conditionsFor(Trump.NO_TRUMP, trick.number(), trick.cards().get(0).action())
          .leadSuit();
      if (requests.contains(suit) && !(trick.cards().get(0).action() instanceof StandardPlay cash
          && cash.card().rank() == Rank.ACE && !cash.card().equals(Rules.mighty(Trump.NO_TRUMP))
          && requests.indexOf(suit) > 0)) return Optional.empty();
      i--;
    }
    if (i < 0) return Optional.empty();
    var transfer = history.get(i);
    if (!transfer.leader().equals(declarer)
        || !FriendSideCash.revealedByWinning(view, transfer)
        || !(transfer.cards().get(0).action() instanceof StandardPlay lead)
        || lead.call()) return Optional.empty();

    var mighty = Rules.mighty(Trump.NO_TRUMP);
    // A named ordinary friend can rely on the full NT bid unless public evidence
    // excludes declarer. This is a tactical inference, never a location fact.
    boolean trust = view.friendSelection() instanceof CardFriend namedFriend
        && namedFriend.card() instanceof StandardCard named && !named.equals(mighty)
        && facts.cards().outsideCards().contains(mighty)
        && facts.locations().possibleHolders(mighty).contains(declarer);
    for (var suit : requests) {
      if (facts.cards().isVoid(declarer, suit)
          || suit == mighty.suit() && facts.cards().outsideCards().contains(mighty)
              && !facts.locations().possibleHolders(mighty).contains(declarer)) {
        continue;
      }
      var target = returning(ordinary, suit);
      if (target.isEmpty()) continue;
      if (trust) {
        var ace = ordinary.stream().filter(a -> a.card() instanceof StandardCard c
            && c.rank() == Rank.ACE && !c.equals(mighty) && c.suit() != suit
            && (!requests.contains(c.suit()) || requests.indexOf(c.suit()) > requests.indexOf(suit)))
            .findFirst();
        if (ace.isPresent()) return Optional.of(new PlayDecision(ace.get(),
            "Cash a side ace before returning the requested suit in full NT.", true));
      }
      var cash = FriendSideCash.choose(view, facts, ordinary.stream()
          .filter(a -> ((StandardCard) a.card()).suit() != suit && facts.isMasterLead(a)).toList());
      return cash.or(() -> target.map(d ->
          new PlayDecision(d.action(), "풀노에서 명시된 문양 순서대로 가능한 문양을 반환합니다.", true)));
    }
    return Optional.empty();
  }

  /** A successful ordinary opening is weaker evidence than an explicit, usable return. */
  static Optional<PlayDecision> afterOpeningHonorSignal(
      View view, PlayFacts facts, List<Action> ordinary) {
    if (!mighty.ai.PersonalStrategyDefaults.enabled(HONOR_RETURN_EXPERIMENT)
        || view.contract().trump() != Trump.NO_TRUMP || !isJokerFriend(view)) {
      return Optional.empty();
    }
    var history = view.context().history();
    var declarer = view.context().declarer();
    if (history.size() < 2) return Optional.empty();
    int callIndex = history.size() - 1;
    while (callIndex > 0 && history.get(callIndex).leader().equals(view.self())
        && history.get(callIndex).winner().equals(view.self())) callIndex--;
    if (callIndex == 0) return Optional.empty();
    var call = history.get(callIndex);
    if (!call.leader().equals(declarer) || !call.winner().equals(view.self())
        || !(call.cards().get(0).action() instanceof StandardPlay request)
        || request.call() || request.card().points() != 0
        || call.cards().stream().noneMatch(p ->
            p.seat().equals(view.self()) && p.action().card() instanceof Joker))
      return Optional.empty();

    var opening = history.get(0);
    if (!opening.leader().equals(declarer) || !opening.winner().equals(declarer)
        || !(opening.cards().get(0).action() instanceof StandardPlay opener)
        || opener.call() || opener.card().points() == 0
        || opener.card().rank().value() >= (opener.card().suit() == Rules.mighty(Trump.NO_TRUMP).suit()
            ? Rank.KING.value() : Rank.ACE.value())
        || opener.card().suit() == request.card().suit()) return Optional.empty();

    var explicit = PublicContractHistory.explicitFullNoTrumpReturns(view.context().contractHistory());
    // The joker call transfers the lead. It does not cancel a public full-bid request.
    if (!explicit.isEmpty() && callIndex == history.size() - 1) {
      for (var suit : explicit) {
        if (facts.cards().isVoid(declarer, suit)) continue;
        var special = Rules.mighty(Trump.NO_TRUMP);
        if (suit == special.suit() && facts.cards().outsideCards().contains(special)
            && !facts.locations().possibleHolders(special).contains(declarer)) continue;
        var target = returning(ordinary, suit);
        if (target.isPresent()) return target;
      }
    }
    var announced = PlaySupport.announcedReturnSuit(view)
        .filter(suit -> suit == request.card().suit()
            || !NoTrumpExtraSupport.cashedAnnouncedRun(view, call, suit));
    var primary = announced.orElse(request.card().suit());
    var openingSuit = opener.card().suit();
    if (history.stream().skip(callIndex + 1L)
        .anyMatch(t -> Rules.conditionsFor(Trump.NO_TRUMP, t.number(), t.cards().get(0).action())
            .leadSuit() == primary
            || Rules.conditionsFor(Trump.NO_TRUMP, t.number(), t.cards().get(0).action())
                .leadSuit() == openingSuit)) return Optional.empty();

    var requested = returningWhenUsable(view, facts, ordinary, primary)
        .or(() -> returningWhenUsable(view, facts, ordinary, request.card().suit()));
    if (requested.isPresent()) {
      var target = ((StandardCard) requested.orElseThrow().action().card()).suit();
      return FriendSideCash.choose(view, facts, ordinary.stream()
          .filter(a -> ((StandardCard) a.card()).suit() != target).toList()).or(() -> requested);
    }

    if (facts.cards().isVoid(declarer, openingSuit)) return Optional.empty();
    var mightyCard = Rules.mighty(Trump.NO_TRUMP);
    var possibleBetterHonors = facts.behavior().holdingHints().stream()
        .filter(h -> h.seat().equals(declarer)
            && h.evidence() == mighty.ai.play.PublicBehaviorInference.HoldingEvidence.INDEPENDENT_FRIEND_OPENING_HONOR)
        .map(h -> (StandardCard) h.card())
        .filter(card -> card.suit() == openingSuit && card.rank().value() > opener.card().rank().value())
        .filter(card -> !facts.cards().publicHistory().hasBeenPlayed(card))
        .toList();
    // Do not infer hidden honors when publicly contradicted. A possible holder is not a known holder.
    if (possibleBetterHonors.isEmpty() || possibleBetterHonors.stream()
        .anyMatch(card -> !facts.locations().possibleHolders(card).contains(declarer))) {
      return Optional.empty();
    }
    boolean outsideMightyHere = mightyCard.suit() == openingSuit
        && facts.cards().outsideCards().contains(mightyCard);
    if (outsideMightyHere && (view.contract().points() == Bid.MAX_POINTS
        || !facts.locations().possibleHolders(mightyCard).contains(declarer))) return Optional.empty();
    var answer = returning(ordinary, openingSuit);
    if (answer.isEmpty()) return Optional.empty();
    return FriendSideCash.choose(view, facts, ordinary.stream()
        .filter(a -> ((StandardCard) a.card()).suit() != openingSuit).toList())
        .or(() -> answer.map(decision -> new PlayDecision(decision.action(),
            "요청 문양을 돌릴 수 없어 초구 신호가 남은 문양을 차선으로 검토합니다.", true)));
  }

  private static Optional<PlayDecision> returningWhenUsable(
      View view, PlayFacts facts, List<Action> ordinary, Suit suit) {
    return !facts.cards().isVoid(view.context().declarer(), suit)
        && FriendReturnSafety.allows(suit, view, facts)
        ? returning(ordinary, suit) : Optional.empty();
  }



  /** After taking the opening lead, return the public main suit before a side continuation. */
  static Optional<PlayDecision> afterFirstFriendNonMainOpening(
      View view, PlayFacts facts, List<Action> ordinary) {
    var history = view.context().history();
    if (view.contract().trump() != Trump.NO_TRUMP
        || view.contract().points() >= Bid.MAX_POINTS
        || view.friendSelection() != mighty.game.friend.SpecialFriend.FIRST_TRICK
        || history.size() != 1) return Optional.empty();
    var first = history.get(0);
    if (!first.leader().equals(view.context().declarer()) || !first.winner().equals(view.self())
        || !(first.cards().get(0).action() instanceof StandardPlay led) || led.call()) {
      return Optional.empty();
    }
    return PlaySupport.announcedReturnSuit(view)
        .filter(suit -> suit != led.card().suit())
        .filter(suit -> FriendReturnSafety.allows(suit, view, facts))
        .flatMap(suit -> returning(ordinary, suit))
        .map(decision -> new PlayDecision(decision.action(),
            "초구를 받은 프렌드는 사이드를 이어가기 전에 공개 공약의 주력 문양을 반환합니다.", true));
  }

  static Optional<PlayDecision> preservePromotedTop(
      View view, PlayFacts facts, List<Action> legal) {
    if (NoTrumpExtraSupport.specialFriend(view).filter(view.hand()::contains).isEmpty()) {
      return Optional.empty();
    }
    var primary = PlaySupport.announcedReturnSuit(view);
    var winner = facts.currentWinner().orElseThrow();
    if (primary.isEmpty()
        || !winner.seat().equals(view.context().declarer())
        || !facts.isSecured(winner)
        || !facts.isSuitTop(winner.action().card())) {
      return Optional.empty();
    }
    var passing = facts.passingActions(PlaySupport.ordinary(legal, view));
    var declarer = view.context().declarer();
    var history = view.context().history();
    var expendable =
        passing.stream()
            .filter(
                action -> {
                  var card = (StandardCard) action.card();
                  return card.suit() == primary.get()
                      || !facts.isSuitTop(card)
                      || history.stream()
                          .noneMatch(
                              trick ->
                                  trick.leader().equals(declarer)
                                      && trick.winner().equals(declarer)
                                      && trick.cards().get(0).action().card()
                                          instanceof StandardCard led
                                      && led.suit() == card.suit()
                                      && !led.equals(Rules.mighty(Trump.NO_TRUMP))
                                      && led.rank().value() > card.rank().value());
                })
            .toList();
    if (expendable.isEmpty() || expendable.size() == passing.size()) {
      return Optional.empty();
    }
    return FollowStrategy.protectAlly(view, facts, expendable)
        .map(decision -> new PlayDecision(decision.action(), "주공이 승격시킨 사이드 탑을 별도 승구로 남깁니다."));
  }

  static Optional<PlayDecision> afterExtraSupportCall(
      View view, PlayFacts facts, List<Action> ordinary) {
    var history = view.context().history();
    int i = history.size() - 1;
    while (i >= 0 && history.get(i).leader().equals(view.self())
        && history.get(i).winner().equals(view.self())) i--;
    if (i >= 0 && NoTrumpExtraSupport.ordinaryJokerSupport(view, history.get(i), view.self())
        && view.hand().contains(Joker.INSTANCE)) {
      var led = ((StandardPlay) history.get(i).cards().get(0).action()).card().suit();
      var target = NoTrumpExtraSupport.jokerReturn(view, led, i);
      var next = returning(ordinary, target);
      if (next.isPresent()) {
        var side = ordinary.stream().filter(a -> ((StandardCard) a.card()).suit() != target).toList();
        return FriendSideCash.choose(view, facts, side).or(() -> next);
      }
    }
    return NoTrumpExtraSupport.takenCall(view, view.self())
        .flatMap(
            call -> {
              var requested = NoTrumpExtraSupport.returnSuits(view, call);
              // 반환에 쓸 문양은 승구를 먼저 처리하는 동안에도 손에 남깁니다.
              var returning =
                  requested.stream()
                      .flatMap(suit -> returning(ordinary, suit).stream())
                      .findFirst();
              if (returning.isEmpty()) {
                return Optional.empty();
              }
              var returnSuit = ((StandardCard) returning.get().action().card()).suit();
              var side =
                  ordinary.stream()
                      .filter(action -> ((StandardCard) action.card()).suit() != returnSuit)
                      .toList();
              return FriendSideCash.choose(view, facts, side).or(() -> returning);
            });
  }

  /** 조커로 선을 받은 직후 공개 공약과 주공이 낸 호출 카드로 반환 문양을 읽습니다. */
  static Optional<PlayDecision> afterJokerConversionCall(View view, PlayFacts facts, List<Action> ordinary) {
    var history=view.context().history();
    if(FriendSupportIntent.jokerNoTrumpPriorSuit(view).isEmpty()||history.isEmpty()) return Optional.empty();
    int index=history.size()-1;
    while(index>=0&&history.get(index).leader().equals(view.self())
        &&history.get(index).winner().equals(view.self())) index--;
    if(index<0) return Optional.empty();
    var request=history.get(index);
    if(!request.leader().equals(view.context().declarer())||!request.winner().equals(view.self())
        ||!(request.cards().get(0).action() instanceof StandardPlay lead)||lead.call()
        ||request.cards().stream().noneMatch(p->p.seat().equals(view.self())&&p.action().card() instanceof Joker))
      return Optional.empty();
    var target=NoTrumpExtraSupport.jokerConversionTarget(view,lead.card().suit(),index,lead.card().points()==0);
    if(target.isEmpty()) return Optional.empty();
    // Keep the completed call's target across independent friend cashes;
    // if we already led that target, do not impose it a second time.
    for(int i=index+1;i<history.size();i++){
      if(Rules.conditionsFor(Trump.NO_TRUMP,history.get(i).number(),history.get(i).cards().get(0).action())
          .leadSuit()==target.get()) return Optional.empty();
    }
    var answer=returningWhenUsable(view,facts,ordinary,target.get());
    if(answer.isPresent()) return answer;
    // No legal/usable return in that suit: the existing fallback policy
    // must decide rather than conjuring an absent or contradicted card.
    return Optional.empty();
  }

  static Optional<StandardCard> fullDesignatedCard(View view) {
    if (view.contract().trump() == Trump.NO_TRUMP
        && view.contract().points() == Bid.MAX_POINTS
        && view.friendSelection() instanceof CardFriend friend
        && friend.card() instanceof StandardCard card
        && !card.equals(Rules.mighty(Trump.NO_TRUMP))) {
      return Optional.of(card);
    }
    return Optional.empty();
  }

  /** 공개 주력과 주공 쪽 마이티로 사이드에서 선을 넘기는 의도를 읽습니다. */
  static Optional<Suit> fullMightyHandoff(View view, PlayFacts facts, StandardCard lead) {
    if (fullDesignatedCard(view).isEmpty()
        || (lead.points() != 0
            && (lead.rank().value() < Rank.JACK.value() || !facts.isSuitTop(lead)))) {
      return Optional.empty();
    }
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!facts.cards().outsideCards().contains(mighty)
        || !facts.locations().possibleHolders(mighty).contains(view.context().declarer())) {
      return Optional.empty();
    }
    var requests = PublicContractHistory.fullNoTrumpReturns(view.context().contractHistory());
    var requested =
        requests.isEmpty()
            ? FriendSupportIntent.disclosedPrimary(view).stream()
            : requests.stream();
    return requested
        .filter(suit -> suit != lead.suit())
        .filter(
            suit ->
                view.hand().stream()
                    .anyMatch(
                        card ->
                            card instanceof StandardCard c
                                && c.suit() == suit
                                && !c.equals(mighty)))
        .findFirst();
  }

  static Optional<PlayDecision> afterFullFriendCall(
      View view, PlayFacts facts, List<Action> ordinary) {
    var called = fullDesignatedCard(view);
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    boolean mightyFriend =
        view.contract().equals(new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP))
            && view.friendSelection().equals(new CardFriend(mighty));
    var history = view.context().history();
    if ((called.isEmpty() && !mightyFriend) || history.isEmpty()) {
      return Optional.empty();
    }
    // 직접 선을 잡아 탑을 사용하는 동안에는 최초의 지정 프렌드 호출을 계속 기억합니다.
    int index = history.size() - 1;
    while (index >= 0
        && history.get(index).leader().equals(view.self())
        && history.get(index).winner().equals(view.self())) {
      index--;
    }
    if (index < 0) {
      return Optional.empty();
    }
    var call = history.get(index);
    if (!call.leader().equals(view.context().declarer())
        || !call.winner().equals(view.self())
        || !(call.cards().get(0).action() instanceof StandardPlay lead)) {
      return Optional.empty();
    }
    if (mightyFriend) {
      // 낮은 사이드로 마이티를 부른 문양과, 선을 돌려줄 문양은 서로 다를 수 있습니다.
      if (!call.number().isFirst()
          || lead.call()
          || lead.card().points() != 0
          || call.cards().stream()
              .noneMatch(
                  play -> play.seat().equals(view.self()) && play.action().card().equals(mighty))) {
        return Optional.empty();
      }
      return PublicContractHistory.fullNoTrumpReturns(view.context().contractHistory()).stream()
          .flatMap(suit -> returning(ordinary, suit).stream())
          .findFirst();
    }
    boolean tookWithDesignated =
        lead.card().suit() == called.get().suit()
            && call.cards().stream()
                .anyMatch(
                    play ->
                        play.seat().equals(view.self())
                            && play.action().card().equals(called.get()));
    var mightyHandoff = fullMightyHandoff(view, facts, lead.card());
    if (!tookWithDesignated && mightyHandoff.isEmpty()) {
      return Optional.empty();
    }
    var requested = new LinkedHashSet<Suit>();
    if (tookWithDesignated) {
      var ordinaryRequests = fullReturnRequests(view);
      requested.addAll(preferAwardedFullReturn(
          view, facts, ordinaryRequests, lead.card().suit(), index));
      FriendSupportIntent.disclosedPrimary(view).ifPresent(requested::add);
    } else {
      mightyHandoff.ifPresent(requested::add);
    }
    return requested.stream()
        .flatMap(suit -> returning(ordinary, suit).stream())
        .findFirst()
        .map(decision -> new PlayDecision(decision.action(), "안전한 승리 카드를 처리한 뒤 주공의 주력 문양을 반환합니다."));
  }

  static Optional<PlayDecision> choose(View view, PlayFacts facts, List<Action> ordinary) {
    var history = view.context().history();
    int points = view.contract().points();
    if (view.contract().trump() != Trump.NO_TRUMP || history.isEmpty()) {
      return Optional.empty();
    }
    var declarer = view.context().declarer();
    var last = history.get(history.size() - 1);
    var longSuit = jokerFriendInitialReturn(view, facts, ordinary);
    if (longSuit.isPresent()) {
      return longSuit;
    }
    var explicitJokerReturn = confirmedReturnAfterOwnJoker(view, ordinary);
    if (explicitJokerReturn.isPresent()) return explicitJokerReturn;
    var probeReturn = ordinaryOpeningProbeReturn(view, facts, ordinary);
    if (probeReturn.isPresent()) return probeReturn;
    var requested = new LinkedHashSet<Suit>();
    var first = history.get(0).cards().get(0).action().card();
    requested.addAll(fullReturnRequests(view));
    if (last.leader().equals(declarer) && last.winner().equals(view.self())
        && last.cards().get(0).action() instanceof StandardPlay lead && !lead.call()) {
      var announced = PlaySupport.announcedReturnSuit(view);
      if (announced.filter(suit -> suit != lead.card().suit()
              && NoTrumpExtraSupport.cashedAnnouncedRun(view, last, suit)).isPresent()) {
        return returning(ordinary, lead.card().suit());
      }
      announced.ifPresent(requested::add);
    }
    if (points == 17) {
      view.context().contractHistory().stream()
          .filter(bid -> bid.points() == 16)
          .flatMap(bid -> PublicContractHistory.suitOf(bid.trump()).stream())
          .forEach(requested::add);
    }
    for (int i = view.context().auction().size() - 1; i >= 0; i--) {
      var entry = view.context().auction().get(i);
      if (entry.seat().equals(declarer)
          && entry.action() instanceof BidOffer offer
          && offer.bid().points() == 16) {
        PublicContractHistory.suitOf(offer.bid().trump()).ifPresent(requested::add);
        break;
      }
    }
    if (view.friendSelection() instanceof CardFriend friend
        && friend.card() instanceof StandardCard called
        && called.rank() == Rank.ACE
        && called.suit() != Suit.SPADE
        && first instanceof StandardCard probe
        && probe.suit() == called.suit()
        && probe.points() == 0
        && view.context().auction().stream()
            .anyMatch(
                entry ->
                    !entry.seat().equals(declarer)
                        && entry.action() instanceof BidOffer offer
                        && offer.bid().points() >= 16
                        && offer.bid().trump().matches(called.suit()))) {
      if (last.leader().equals(view.self())) {
        var lead = last.cards().get(0).action().card();
        for (var play : last.cards()) {
          if (play.seat().equals(declarer)
              && play.action().card() instanceof StandardCard signal
              && lead instanceof StandardCard led
              && signal.suit() != led.suit()
              && signal.points() == 0) {
            var answer = returning(ordinary, signal.suit());
            if (answer.isPresent()) {
              return answer;
            }
          }
        }
      }
      if (requested.isEmpty()) {
        var suits =
            ordinary.stream()
                .map(a -> ((StandardCard) a.card()).suit())
                .distinct()
                .filter(s -> s != called.suit() && s != Suit.SPADE)
                .sorted()
                .toList();
        if (!suits.isEmpty()) {
          // 자기 패와 공개 차례로 재현 가능한 추첨을 하며 문양별 카드 장수로 가중하지 않습니다.
          var seed = view.hand().stream().map(Card::toCode).sorted().toList().hashCode();
          requested.add(suits.get(new Random(31L * seed + history.size()).nextInt(suits.size())));
        }
      }
    }
    for (var suit : requested) {
      var answer = returning(ordinary, suit);
      if (answer.isPresent()) {
        return answer;
      }
    }
    return Optional.empty();
  }

  /** 조커로 받은 낮은 주력 요청을 우선하고, 그 문양이 없으면 초구의 연결 상위 신호를 읽습니다. */
  private static Optional<PlayDecision> jokerFriendInitialReturn(
      View view, PlayFacts facts, List<Action> ordinary) {
    var history = view.context().history();
    if (view.contract().points() < 17
        || view.contract().points() >= Bid.MAX_POINTS
        || history.size() < 2
        || !(view.friendSelection() instanceof CardFriend friend)
        || !(friend.card() instanceof Joker)) {
      return Optional.empty();
    }
    var declarer = view.context().declarer();
    var opening = history.get(0);
    var request = history.get(1);
    if (!opening.winner().equals(declarer)
        || !opening.leader().equals(declarer)
        || !(opening.cards().get(0).action() instanceof StandardPlay first)
        || first.card().points() == 0
        || first.card().equals(Rules.mighty(Trump.NO_TRUMP))
        || !request.leader().equals(declarer)
        || !request.winner().equals(view.self())
        || !(request.cards().get(0).action() instanceof StandardPlay probe)
        || probe.call()
        || probe.card().points() > 0
        || probe.card().suit() == first.card().suit()
        || request.cards().stream()
            .noneMatch(
                play -> play.seat().equals(view.self()) && play.action().card() instanceof Joker)) {
      return Optional.empty();
    }
    var openingSuit = first.card().suit();
    var primary = probe.card().suit();
    if (history.stream()
        .skip(2)
        .anyMatch(
            trick ->
                !trick.leader().equals(view.self())
                    || !trick.winner().equals(view.self())
                    || trick.cards().get(0).action().card() instanceof StandardCard returned
                        && (returned.suit() == primary || returned.suit() == openingSuit))) {
      return Optional.empty();
    }
    return returning(ordinary, primary)
        .or(
            () ->
                facts.behavior().holdingHints().stream()
                        .filter(
                            h ->
                                h.seat().equals(declarer)
                                    && h.card() instanceof StandardCard upper
                                    && upper.suit() == first.card().suit()
                                    && upper.rank().value() > first.card().rank().value())
                        .anyMatch(
                            h -> facts.locations().suggestedHolders(h.card()).contains(declarer))
                    ? returning(ordinary, openingSuit)
                        .map(
                            decision ->
                                new PlayDecision(
                                    decision.action(),
                                    "주력 반환 카드가 없어 초구의 연결 상위 보유 신호 문양으로 선을 돌립니다."))
                    : Optional.empty());
  }

  private static Optional<PlayDecision> confirmedReturnAfterOwnJoker(
      View view, List<Action> ordinary) {
    if (!isJokerFriend(view)) return Optional.empty();
    var history = view.context().history();
    var last = history.get(history.size() - 1);
    if (!last.leader().equals(view.self()) || !last.winner().equals(view.self())
        || !(last.cards().get(0).action() instanceof JokerLead joker)) return Optional.empty();
    var suit = joker.declaredSuit();
    // Following the suit called by us is compulsory, not a declarer request.
    // Require independent public support before repeating it from the top.
    boolean supported = FriendSupportIntent.disclosedPrimary(view).filter(suit::equals).isPresent()
        || FriendSupportIntent.sideRequest(view).filter(suit::equals).isPresent()
        || FriendSupportIntent.supportedSuit(view).filter(suit::equals).isPresent();
    return supported ? returning(ordinary, suit) : Optional.empty();
  }

  private static Optional<PlayDecision> ordinaryOpeningProbeReturn(
      View view, PlayFacts facts, List<Action> ordinary) {
    var history = view.context().history();
    if (!isJokerFriend(view) || view.contract().points() >= Bid.MAX_POINTS || history.size() > 2)
      return Optional.empty();
    var first = history.get(0);
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!first.leader().equals(view.context().declarer()) || !first.winner().equals(view.self())
        || !(first.cards().get(0).action() instanceof StandardPlay opener)
        || opener.call() || opener.card().points() != 0
        || first.cards().stream().noneMatch(play -> play.seat().equals(view.self())
            && play.action().card() instanceof StandardCard win && !win.equals(mighty)))
      return Optional.empty();
    if (history.size() == 2) {
      var last = history.get(1);
      if (!last.leader().equals(view.self()) || !last.winner().equals(view.self())
          || !(last.cards().get(0).action() instanceof JokerLead)) return Optional.empty();
    }
    var suit = opener.card().suit();
    if (FriendSupportIntent.disclosedPrimary(view).filter(primary -> primary != suit).isPresent())
      return Optional.empty();
    var answer = returning(ordinary, suit);
    if (answer.isEmpty()) return answer;
    var returned = (StandardCard) answer.orElseThrow().action().card();
    // Prefer the visible opening signal over guessing a Joker suit only after
    // multiple ordinary blockers were removed. The possible remaining blocker
    // is not treated as known to belong to the declarer.
    long removed = first.cards().stream().map(play -> play.action().card())
        .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(card -> card.suit() == suit && !card.equals(mighty)
            && card.rank().value() > returned.rank().value())
        .count();
    long blockers = facts.cards().outsideCards(suit).stream()
        .filter(card -> !card.equals(mighty) && card.rank().value() > returned.rank().value())
        .count();
    if (removed < 2 || blockers > 1) return Optional.empty();
    return answer.map(decision -> new PlayDecision(decision.action(),
        "주공이 연 문양의 상위가 여러 장 빠져 그 문양을 높은 카드로 돌려줍니다."));
  }

  private static boolean isJokerFriend(View view) {
    return view.friendSelection() instanceof CardFriend friend && friend.card() instanceof Joker;
  }


  private static List<Suit> fullReturnRequests(View view) {
    if (view.contract().points() != 20
        || view.context().history().isEmpty()
        || !(view.context().history().get(0).cards().get(0).action().card()
            instanceof StandardCard lead)
        || lead.points() != 0
        || !(view.friendSelection() instanceof CardFriend friend)
        || !(friend.card() instanceof StandardCard called)
        || called.suit() != lead.suit()) {
      return List.of();
    }
    var full = view.context().contractHistory().stream().filter(bid -> bid.points() == 20).toList();
    var declarations = PublicContractHistory.suitsMostRecentFirst(full);
    var requested = PublicContractHistory.fullNoTrumpReturns(view.context().contractHistory());
    if (hasRepeatedEighteenRequest(view, requested)) {
      return requested;
    }
    // 두 문양을 알렸다면 프렌드를 찾은 초구 문양을 먼저 돌립니다.
    var suits = new LinkedHashSet<Suit>();
    if (declarations.contains(lead.suit())) {
      suits.add(lead.suit());
    }
    suits.addAll(declarations);
    return List.copyOf(suits);
  }

  private static boolean hasRepeatedEighteenRequest(View view, List<Suit> requested) {
    return !requested.isEmpty()
        && view.context().contractHistory().stream()
            .anyMatch(bid -> bid.points() == 18 && bid.trump().matches(requested.get(0)));
  }

  /** Try an evidenced awarded suit without replacing later clear calls or fallback suits. */
  private static List<Suit> preferAwardedFullReturn(
      View view, PlayFacts facts, List<Suit> requested, Suit call, int callIndex) {
    if (!Boolean.parseBoolean(System.getProperty(FULL_AWARD_EXPERIMENT, "true"))
        || requested.isEmpty() || requested.get(0) == call
        || hasRepeatedEighteenRequest(view,
            PublicContractHistory.fullNoTrumpReturns(view.context().contractHistory()))) {
      return requested;
    }
    var suit = PublicContractHistory.awardedFullNoTrumpSuit(
        view.context().contractHistory(), view.context().auction(), view.context().declarer());
    if (suit.isEmpty() || !requested.contains(suit.get())
        || NoTrumpExtraSupport.cashedBefore(view, callIndex, suit.get())) {
      return requested;
    }
    var declarer = view.context().declarer();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (facts.locations().voidEvidence(declarer, suit.get()) == VoidEvidence.OBSERVED
        && !facts.locations().possibleHolders(mighty).contains(declarer)) {
      return requested;
    }
    var ordered = new LinkedHashSet<Suit>();
    ordered.add(suit.get());
    ordered.addAll(requested);
    return List.copyOf(ordered);
  }

  private static Optional<PlayDecision> returning(List<Action> legal, Suit suit) {
    var cards = legal.stream().filter(a -> ((StandardCard) a.card()).suit() == suit).toList();
    return cards.isEmpty()
        ? Optional.empty()
        : Optional.of(new PlayDecision(PlaySupport.highest(cards), "주공이 공개적으로 요청한 문양을 반환합니다."));
  }
}
