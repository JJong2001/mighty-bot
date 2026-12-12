package mighty.ai.preparation;

import static mighty.ai.preparation.PreparationDeclarations.declarationSequence;
import static mighty.ai.preparation.PreparationDeclarations.highRoute;

import java.util.*;
import mighty.ai.bidding.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.ai.planning.BidderSupportPlan;
import mighty.ai.planning.HighNoTrumpPlan;
import mighty.ai.planning.NoTrumpOpeningPlanner;
import mighty.ai.planning.NoTrumpPlanner;
import mighty.ai.planning.NoTrumpSoloPlan;
import mighty.ai.planning.SpreadNoTrumpPlan;
import mighty.ai.planning.distribution.NoTrumpDistribution;
import mighty.ai.planning.distribution.NoTrumpDistributionEvaluator;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.friend.FriendSelection;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 합법 공약별로 남길 패를 탐색하고, 실제 지불할 공약 안에서만 변경을 제안합니다. */
public final class PreparationPlanner {

  private static final Bid FIFTEEN_NO_TRUMP = new Bid(15, Trump.NO_TRUMP);
  private static final Bid FULL_NO_TRUMP = new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP);

  private final RuleDiscardPolicy discard = new RuleDiscardPolicy();
  private final RuleFriendPolicy friend = new RuleFriendPolicy();
  private final BiddingHandEvaluator bids = new BiddingHandEvaluator();
  private final BidExpectedScoreEvaluator expectedScores = new BidExpectedScoreEvaluator();
  private final PreparedRoundEvaluator preparedScores = new PreparedRoundEvaluator();

  /** 낙찰 뒤에는 공개 입찰을 반영하되 바닥을 받기 전까지 열 장만 사용합니다. */
  public Bid beforeKittyContract(List<Card> hand, Bid awarded, Bid current) {
    return beforeKittyContract(hand, awarded, current, new Seat(0), List.of());
  }

  public Bid beforeKittyContract(
      List<Card> hand, Bid awarded, Bid current, Seat self, List<PublicBid> auction) {
    var cards = BiddingHand.from(hand);
    var candidates = new LinkedHashSet<Bid>();
    candidates.add(current);
    var assessments = bids.assess(cards);
    for (var assessment : assessments) {
      firstChange(awarded, current, GamePhase.BEFORE_KITTY, assessment)
          .ifPresent(candidates::add);
    }
    var planned = beforePublicBid(cards, awarded, current, self, auction)
        .filter(bid -> ContractChangeRules.canChange(awarded, current, bid, GamePhase.BEFORE_KITTY));
    planned.ifPresent(candidates::add);
    java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
        () -> "BEFORE_KITTY candidates=" + candidates);
    boolean fifteenNoTrump = FIFTEEN_NO_TRUMP.equals(awarded) && FIFTEEN_NO_TRUMP.equals(current);
    boolean supportedNoTrump = fifteenNoTrump
        && assessments.stream().anyMatch(assessment -> supports(assessment, current));
    // 복원 신호가 있어도 닷노 자체가 수행 가능하면 현재 공약도 함께 비교합니다.
    if (!supportedNoTrump && planned.isPresent()) {
      return planned.orElseThrow();
    }
    if (fifteenNoTrump && !supportedNoTrump && candidates.size() == 2) {
      return candidates.stream().filter(bid -> !bid.equals(current)).findFirst().orElseThrow();
    }
    if (candidates.size() == 1) {
      return current;
    }
    var relative = DiscardCandidateComparison.relativeAuction(self, auction);
    Bid best = current;
    double bestScore = Double.NEGATIVE_INFINITY;
    for (Bid candidate : candidates) {
      double score = expectedScores.expectedConfirmedScore(cards, candidate, relative);
      if (score > bestScore) {
        best = candidate;
        bestScore = score;
      }
    }
    return best;
  }

  private static Optional<Bid> firstChange(
      Bid awarded, Bid current, GamePhase phase, BidAssessment assessment) {
    if (!assessment.canCompete()) {
      return Optional.empty();
    }
    for (int points = Math.max(assessment.openingPoints(), current.points());
         points <= assessment.ceilingPoints(); points++) {
      var bid = new Bid(points, assessment.trump());
      if (!bid.equals(current) && ContractChangeRules.canChange(awarded, current, bid, phase)) {
        return Optional.of(bid);
      }
    }
    return Optional.empty();
  }

  /** 비딩 표본에서는 공약을 다시 탐색하지 않고 한 공약의 준비만 근사합니다. */
  public PreparationPlan chooseSampled(DiscardView view, List<Bid> history) {
    var buried = discard.sampledDiscard(view);
    var selection = friend.choose(
        new FriendView(view.self(), view.contract(), retained(view.hand(), buried), buried,
            history, view.auction()));
    return plan(view.contract(), buried, selection);
  }

  public PreparationPlan choose(DiscardView view) {
    return choose(view, view.contract());
  }

  /** 최초 낙찰이 풀인지 여부도 보존하여 준비 중 인상을 풀 낙찰과 혼동하지 않습니다. */
  public PreparationPlan choose(DiscardView view, Bid awarded) {
    return choose(view, awarded, List.of(awarded, view.contract()));
  }

  public PreparationPlan choose(DiscardView view, Bid awarded, List<Bid> history) {
    if (canSetUpSideAce(view)) {
      var canonical = DeckFactory.create().stream().filter(view.hand()::contains).toList();
      view = new DiscardView(view.self(), view.contract(), canonical, view.auction());
    }
    var selected = chooseWithJokerControl(view, awarded, history);
    var promoted = keepClubCallPromotion(view, awarded, history, selected);
    selected = qualifyNoTrump(view.hand(), promoted).orElse(selected);
    selected = compareFirstFriendPromotion(view, selected);
    return compareSideAceBeforeNoTrumpFriend(view, selected);
  }

  private static boolean canSetUpSideAce(DiscardView view) {
    var contract = view.contract();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (contract.trump() != Trump.NO_TRUMP || contract.points() < 17 || contract.points() == Bid.MAX_POINTS
        || !view.hand().contains(mighty) || !view.hand().contains(Joker.INSTANCE)) return false;
    var hand = BiddingHand.from(view.hand());
    boolean canCallForPromotion = Arrays.stream(Suit.values())
        .filter(suit -> suit != mighty.suit())
        .map(hand::holding)
        .anyMatch(holding -> holding.size() >= 4
            && holding.contains(Rank.KING) && !holding.contains(Rank.ACE));
    return canCallForPromotion && view.hand().stream()
        .filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .anyMatch(card -> card.rank() == Rank.ACE && !card.equals(mighty)
            && !view.hand().contains(new StandardCard(card.suit(), Rank.KING)));
  }

  private PreparationPlan compareSideAceBeforeNoTrumpFriend(
      DiscardView view, PreparationPlan baseline) {
    var contract = baseline.contract();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!contract.equals(view.contract()) || contract.trump() != Trump.NO_TRUMP
        || contract.points() < 17 || contract.points() == Bid.MAX_POINTS
        || !(baseline.friend() instanceof CardFriend friend)
        || !(friend.card() instanceof StandardCard called)
        || called.rank() != Rank.ACE || called.equals(mighty)
        || view.hand().contains(called)) return baseline;
    var kept = retained(view.hand(), baseline.discarded());
    if (!kept.contains(mighty) || !kept.contains(Joker.INSTANCE)) return baseline;
    var main = kept.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(card -> card.suit() == called.suit()).toList();
    var call = main.stream().filter(card -> card.points() == 0)
        .filter(card -> !card.equals(Rules.gun(Trump.NO_TRUMP)))
        .min(Comparator.comparingInt(card -> card.rank().value()));
    if (main.size() < 4 || !main.contains(new StandardCard(called.suit(), Rank.KING))
        || call.isEmpty()) return baseline;

    var aces = kept.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(ace -> ace.rank() == Rank.ACE && !ace.equals(mighty) && ace.suit() != called.suit())
        .filter(ace -> !view.hand().contains(new StandardCard(ace.suit(), Rank.KING))).toList();
    if (aces.isEmpty()) return baseline;

    var candidates = new ArrayList<PreparationPlan>();
    for (var ace : aces) {
      candidates.add(sideAcePlan(baseline, baseline.discarded(), ace, call.orElseThrow()));
    }
    long baselineProtected = coveredSideWaterSuits(kept, called.suit());
    var upgradedBurials = new HashSet<Suit>();
    for (var buried : discard.ranked(view, Integer.MAX_VALUE)) {
      if (buried.contains(mighty) || buried.contains(Joker.INSTANCE)
          || buried.stream().anyMatch(main::contains)) continue;
      var alternative = retained(view.hand(), buried);
      if (coveredSideWaterSuits(alternative, called.suit()) <= baselineProtected) continue;
      for (var ace : aces) {
        if (!buried.contains(ace) && upgradedBurials.add(ace.suit())) {
          candidates.add(sideAcePlan(baseline, buried, ace, call.orElseThrow()));
        }
      }
      if (upgradedBurials.size() == aces.size()) break;
    }

    var auction = DiscardCandidateComparison.relativeAuction(view.self(), view.auction());
    var best = baseline;
    for (var candidate : candidates) {
      if (preparedScores.compareContracts(contract, view.hand(), candidate, best, auction) > 0) {
        best = candidate;
      }
    }
    return best;
  }

  private static long coveredSideWaterSuits(List<Card> hand, Suit main) {
    return hand.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(card -> card.points() == 0 && card.suit() != main)
        .map(StandardCard::suit).distinct()
        .filter(suit -> hand.contains(new StandardCard(suit, Rank.ACE))).count();
  }

  private static PreparationPlan sideAcePlan(
      PreparationPlan baseline, List<Card> buried, StandardCard ace, StandardCard call) {
    return new PreparationPlan(baseline.contract(), buried, baseline.friend(),
        "사이드 A로 초구를 확보한 다음 지정 프렌드를 찾아 승격 기회를 넘깁니다.",
        Optional.of(ace), Optional.of(call));
  }

  private PreparationPlan compareFirstFriendPromotion(DiscardView view, PreparationPlan baseline) {
    var contract = baseline.contract();
    var trump = contract.trump();
    var mighty = Rules.mighty(trump);
    if (trump == Trump.NO_TRUMP || !contract.equals(view.contract())
        || !view.hand().contains(mighty)
        || promotionOpeners(view.hand(), view.hand(), trump).isEmpty()) return baseline;

    var originalHand = retained(view.hand(), baseline.discarded());
    long originalTrumps = originalHand.stream()
        .filter(c -> c instanceof StandardCard card && trump.matches(card.suit())).count();
    var byOpening = new LinkedHashMap<PromotionOpening, PreparationPlan>();
    for (var buried : discard.ranked(view, Integer.MAX_VALUE)) {
      var kept = retained(view.hand(), buried);
      if (buried.contains(mighty)
          || buried.contains(Joker.INSTANCE)
          || !kept.contains(Joker.INSTANCE) && buried.contains(Rules.gun(trump))
          || kept.stream().filter(c -> c instanceof StandardCard card && trump.matches(card.suit()))
              .count() < originalTrumps) continue;
      for (var opening : promotionOpeners(kept, view.hand(), trump)) {
        boolean keepsCall = kept.contains(Rules.gun(trump));
        var first = SpecialFriend.FIRST_TRICK;
        var purpose = new PromotionOpening(opening.suit(), keepsCall, first);
        byOpening.putIfAbsent(purpose, new PreparationPlan(
            contract, buried, first, "초구 프렌드가 사이드 상위를 소모할 기회를 남깁니다.",
            Optional.of(opening)));
        var ace = new StandardCard(opening.suit(), Rank.ACE);
        var king = new StandardCard(opening.suit(), Rank.KING);
        if ((view.hand().contains(ace) || ace.equals(mighty))
            && !view.hand().contains(king) && !king.equals(mighty)) {
          var designated = new CardFriend(king);
          var key = new PromotionOpening(opening.suit(), keepsCall, designated);
          byOpening.putIfAbsent(key, new PreparationPlan(
              contract, buried, designated,
              "사이드 K가 필요해 그 카드를 지정하는 경우도 비교합니다.", Optional.of(opening)));
        }
      }
    }
    var auction = DiscardCandidateComparison.relativeAuction(view.self(), view.auction());
    var best = baseline;
    for (var candidate : byOpening.values()) {
      if (preparedScores.compareContracts(contract, view.hand(), candidate, best, auction) > 0) {
        best = candidate;
      }
    }
    return best;
  }

  private record PromotionOpening(Suit suit, boolean keepsJokerCall, FriendSelection friend) {}

  private static List<StandardCard> promotionOpeners(List<Card> kept, List<Card> seen, Trump trump) {
    var mightyCard = Rules.mighty(trump);
    var ordinary = kept.stream().filter(StandardCard.class::isInstance).map(StandardCard.class::cast)
        .filter(card -> !trump.matches(card.suit()) && !card.equals(mightyCard)).toList();
    var result = new ArrayList<StandardCard>();
    for (Suit suit : Suit.values()) {
      var holding = ordinary.stream().filter(card -> card.suit() == suit).toList();
      var highest = holding.stream().max(Comparator.comparingInt(card -> card.rank().value()));
      if (highest.isEmpty() || highest.get().points() == 0) continue;
      long missingHigher = Arrays.stream(Rank.values())
          .filter(rank -> rank.value() > highest.get().rank().value())
          .map(rank -> new StandardCard(suit, rank))
          .filter(card -> !seen.contains(card) && !card.equals(mightyCard)).count();
      if (missingHigher != 1) continue;
      holding.stream().filter(card -> card.points() == 0 && !card.equals(Rules.gun(trump)))
          .min(Comparator.comparingInt(card -> card.rank().value())).ifPresent(result::add);
    }
    return result;
  }

  private static Optional<PreparationPlan> qualifyNoTrump(
      List<Card> seen, PreparationPlan candidate) {
    if (candidate.contract().trump() != Trump.NO_TRUMP) return Optional.of(candidate);
    var kept = retained(seen, candidate.discarded());
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    var joker = Joker.INSTANCE;
    if (kept.contains(mighty) && kept.contains(joker)) return Optional.of(candidate);
    if (kept.contains(mighty) && !candidate.discarded().contains(joker)) {
      if (candidate.friend().equals(new CardFriend(joker))) return Optional.of(candidate);
      var gun = Rules.gun(Trump.NO_TRUMP);
      // 초구 조커는 무효이고, 노기루에서 자기 마이티를 제외한 일반 A는 간을 맞지 않습니다.
      var opener = kept.stream().filter(StandardCard.class::isInstance)
          .map(StandardCard.class::cast).filter(card -> card.rank() == Rank.ACE)
          .filter(card -> !card.equals(mighty)).findFirst();
      if (kept.contains(gun) && opener.isPresent()) {
        return Optional.of(new PreparationPlan(candidate.contract(), candidate.discarded(),
            candidate.friend(), "초구 일반 A로 선을 확보하고 2구에 조커콜을 실행합니다.",
            opener, Optional.of(gun)));
      }
      return Optional.of(plan(candidate.contract(), candidate.discarded(), new CardFriend(joker)));
    }
    if (kept.contains(joker) && !candidate.discarded().contains(mighty)) {
      return Optional.of(candidate.friend().equals(new CardFriend(mighty)) ? candidate
          : plan(candidate.contract(), candidate.discarded(), new CardFriend(mighty)));
    }
    return Optional.empty();
  }

  private Optional<PreparationPlan> qualified(
      List<Card> seen, PreparationPlan candidate) {
    var qualifying = qualifyNoTrump(seen, candidate);
    if (qualifying.isEmpty()) {
      java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
          () -> "FINAL_NO_TRUMP_INELIGIBLE candidate=" + candidate.contract());
    }
    return qualifying;
  }

  private PreparationPlan suitedFallback(
      ContractContext context, List<Card> seen, Optional<List<Card>> fixed,
      java.util.function.Supplier<PreparationPlan> unqualified) {
    var hand = BiddingHand.from(seen);
    for (Trump trump : Arrays.stream(Trump.values()).filter(t -> t != Trump.NO_TRUMP)
        .sorted(Comparator.comparingInt(hand::trumpCount).reversed()).toList()) {
      for (int points = context.current().points(); points <= Bid.MAX_POINTS; points++) {
        var bid = new Bid(points, trump);
        if (!ContractChangeRules.canChange(context.awarded(), context.current(), bid,
            context.phase())) continue;
        var buried = fixed.orElseGet(
            () -> discard.choose(new DiscardView(context.self(), bid, seen, context.auction())));
        return prepare(context, evaluate(retained(seen, buried), buried, EnumSet.of(trump)), bid);
      }
    }
    java.util.logging.Logger.getLogger("mighty.ai.contract").warning(
        () -> "FINAL_NO_TRUMP_FORCED_NO_LEGAL_ALTERNATIVE current=" + context.current());
    return unqualified.get();
  }

  private PreparationPlan chooseWithJokerControl(DiscardView view, Bid awarded, List<Bid> history) {
    var selected = chooseUnrestricted(view, awarded, history);
    if (selected.contract().trump() == Trump.NO_TRUMP) return selected;
    var buried = selected.discarded();
    if (Arrays.stream(Trump.values()).noneMatch(trump -> buried.contains(Rules.gun(trump)))
        || (view.hand().contains(Joker.INSTANCE) && !buried.contains(Joker.INSTANCE))) {
      return selected;
    }

    var finalView = afterDeclarations(view, awarded, history, selected);
    if (!RetainedHandEvaluator.losesJokerControl(finalView, friend.choose(finalView))) {
      return selected;
    }

    // 기존 공약의 버림 순서를 유지하며 제한 후보 밖에서도 조커콜을 살리는 대안을 찾습니다.
    var draft = new DiscardView(view.self(), selected.contract(), view.hand(), view.auction());
    for (var alternative : discard.ranked(draft, Integer.MAX_VALUE)) {
      if (alternative.equals(buried)) {
        continue;
      }
      var candidate = plan(selected.contract(), alternative, selected.friend());
      var candidateView = afterDeclarations(view, awarded, history, candidate);
      if (!alternative.contains(Rules.gun(candidateView.contract().trump()))) {
        return plan(selected.contract(), alternative, friend.choose(candidateView));
      }
    }
    return selected;
  }

  private PreparationPlan keepClubCallPromotion(
      DiscardView view, Bid awarded, List<Bid> history, PreparationPlan selected) {
    if (selected.contract().trump() != Trump.NO_TRUMP
        || NoTrumpPlanner.clubCallPromotions(BiddingHand.from(view.hand()), List.of()).isEmpty()) {
      return selected;
    }
    if (selected.secondLead().filter(Rules.gun(Trump.NO_TRUMP)::equals).isPresent()) return selected;
    var finalView = afterDeclarations(view, awarded, history, selected);
    if (finalView.contract().trump() != Trump.NO_TRUMP) {
      return selected;
    }
    var selection = friend.choose(finalView);
    var original = plan(selected.contract(), selected.discarded(), selection);
    if (usesClubCallPromotion(finalView, selection)) {
      return original;
    }

    var draft = new DiscardView(view.self(), selected.contract(), view.hand(), view.auction());
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    for (var alternative : discard.ranked(draft, Integer.MAX_VALUE)) {
      // 같은 최종 공약과 마이티 자원을 가진 기존 버림 순서에서 실행 가능한 연결을 찾습니다.
      if (alternative.contains(mighty) != selected.discarded().contains(mighty)
          || NoTrumpPlanner.clubCallPromotions(
                  BiddingHand.from(retained(view.hand(), alternative)), alternative)
              .isEmpty()) {
        continue;
      }
      var candidate = plan(selected.contract(), alternative, selection);
      var candidateView = afterDeclarations(view, awarded, history, candidate);
      if (!candidateView.contract().equals(finalView.contract())) {
        continue;
      }
      var candidateFriend = friend.choose(candidateView);
      if (usesClubCallPromotion(candidateView, candidateFriend)) {
        return plan(selected.contract(), alternative, candidateFriend);
      }
    }
    return original;
  }

  private static boolean usesClubCallPromotion(
      FriendView view, mighty.game.friend.FriendSelection selection) {
    return selection instanceof mighty.game.friend.CardFriend called
        && NoTrumpPlanner.clubCallPromotions(BiddingHand.from(view.hand()), view.discardedCards())
            .stream()
            .anyMatch(promotion -> promotion.friend().equals(called.card()));
  }

  private FriendView afterDeclarations(
      DiscardView view, Bid awarded, List<Bid> history, PreparationPlan plan) {
    var published = new ArrayList<>(history);
    appendDeclarations(
        published, PreparationDeclarations.discardDeclarations(view, awarded, history, plan));
    var kept = retained(view.hand(), plan.discarded());
    var afterDiscard =
        DiscardCandidateComparison.friendView(
            view, plan.contract(), published, kept, plan.discarded());
    var friendDeclarations =
        resolvePreparedContract(afterDiscard, awarded, published, plan.contract()).declarations();
    appendDeclarations(published, friendDeclarations);
    var finalBid =
        friendDeclarations.isEmpty()
            ? plan.contract()
            : friendDeclarations.get(friendDeclarations.size() - 1);
    return DiscardCandidateComparison.friendView(view, finalBid, published, kept, plan.discarded());
  }

  private static void appendDeclarations(List<Bid> history, List<Bid> declarations) {
    // RoundState.reviseContract와 같이 현 공약을 다시 선언한 경우 이력에 추가하지 않습니다.
    for (Bid declaration : declarations) {
      if (history.isEmpty() || !history.get(history.size() - 1).equals(declaration)) {
        history.add(declaration);
      }
    }
  }

  private PreparationPlan chooseUnrestricted(DiscardView view, Bid awarded, List<Bid> history) {
    var context =
        new ContractContext(
            view.self(), awarded, view.contract(), history, GamePhase.DISCARD, view.auction());
    var shortlist = discardShortlist(context, view.hand());
    var own = BiddingHand.from(view.hand());
    if (!own.hasMighty(Trump.NO_TRUMP) && !own.hasJoker()) {
      shortlist.remove(Trump.NO_TRUMP);
      if (view.contract().trump() == Trump.NO_TRUMP) {
        var suited = suitedFallback(context, view.hand(), Optional.empty(), () -> {
          var buried = discard.choose(view);
          return plan(view.contract(), buried,
              friend.choose(context.friendView(
                  view.contract(), retained(view.hand(), buried), buried)));
        });
        var alternatives = new ArrayList<PreparationPlan>();
        for (var trump : shortlist) {
          if (trump == suited.contract().trump()) continue;
          var bid = firstChange(awarded, view.contract(), GamePhase.DISCARD, bids.suited(own, trump));
          if (bid.isPresent()) {
            var draft = new DiscardView(view.self(), bid.get(), view.hand(), view.auction());
            var alternativeBurial = discard.choose(draft);
            alternatives.add(prepare(context,
                evaluate(retained(view.hand(), alternativeBurial), alternativeBurial,
                    EnumSet.of(trump)), bid.get()));
          }
        }
        return alternatives.isEmpty() ? suited
            : bestBySettlement(context, view.hand(), suited, alternatives);
      }
    }
    if (isFifteenNoTrump(context)) {
      return compareAfterFifteenNoTrump(context, view.hand(), Optional.empty(), shortlist);
    }
    var seen = own;
    boolean unresolvedDisguise = unresolvedShortFifteen(context, seen);
    var support =
        unresolvedDisguise
            ? Optional.<BidderSupportPlan>empty()
            : BidderSupportPlan.forContract(seen, view.self(), view.auction(), view.contract());
    if (support.isPresent() && !view.hand().contains(support.get().called())) {
      // 묻은 뒤에도 연결 물패와 내 회수 자원이 남는 버리기 중 기존 평가가 가장 좋은 것을 택합니다.
      for (var buried : discard.ranked(view, 286)) {
        var kept = BiddingHand.from(retained(view.hand(), buried));
        var preserved =
            BidderSupportPlan.forContract(
                kept, view.self(), view.auction(), view.contract(), buried);
        if (preserved.equals(support)) {
          if (HighNoTrumpPlan.find(kept).filter(p -> p.canRun(kept)).isPresent()) {
            break;
          }
          // 납치용 물패를 살린 뒤 프렌드만 바꾸는 대안도 같은 공약에서 운영할 수 있습니다.
          var selection =
              support.get().callsNextHonor()
                  ? friend.choose(
                      new FriendView(
                          view.self(),
                          view.contract(),
                          retained(view.hand(), buried),
                          buried,
                          history,
                          view.auction()))
                  : new mighty.game.friend.CardFriend(support.get().called());
          var eligible = qualified(view.hand(), plan(view.contract(), buried, selection));
          if (eligible.isPresent()) return eligible.get();
        }
      }
    }
    var initialBuried = discard.choose(view);
    var initial = evaluate(retained(view.hand(), initialBuried), initialBuried,
        EnumSet.of(context.current().trump()));
    var baseline = prepare(context, initial, context.current());
    var alternativesByPurpose = new LinkedHashMap<SupportPurpose, PreparationPlan>();
    var alternativesToCompare = new LinkedHashSet<PreparationPlan>();
    highPreparation(view, awarded, history).ifPresent(alternativesToCompare::add);
    for (Trump trump : shortlist) {
      var draft =
          new DiscardView(view.self(), new Bid(view.contract().points(), trump), view.hand());
      boolean noTrumpOpening =
          trump == Trump.NO_TRUMP
              && (unresolvedDisguise || PublicContractHistory.latestSuit(history).isEmpty());
      var choices = discard.ranked(draft, noTrumpOpening ? 8 : 1);
      if (trump == Trump.NO_TRUMP) {
        choices = addSideWaterDiscards(view.hand(), choices);
        choices = addDevelopmentDiscards(draft, choices);
        var expanded = new LinkedHashSet<>(choices);
        for (int points : List.of(16, 17)) {
          var soloBid = new Bid(points, Trump.NO_TRUMP);
          if (ContractChangeRules.canChange(awarded, view.contract(), soloBid, GamePhase.DISCARD))
            NoTrumpSoloPlan.discard(view.hand(), soloBid).ifPresent(expanded::add);
        }
        choices = List.copyOf(expanded);
      }
      for (var buried : choices) {
        var hand =
            trump == context.current().trump() && buried.equals(initialBuried)
                ? initial
                : evaluate(retained(view.hand(), buried), buried, EnumSet.of(trump));
        if (trump == Trump.NO_TRUMP) {
          for (int soloPoints : List.of(16, 17)) {
            var soloBid = new Bid(soloPoints, Trump.NO_TRUMP);
            if (ContractChangeRules.canChange(
                    context.awarded(), context.current(), soloBid, context.phase())
                && NoTrumpSoloPlan.find(hand.kept(), buried, soloBid).isPresent())
              alternativesToCompare.add(plan(soloBid, buried, mighty.game.friend.SpecialFriend.NONE));
          }
        }
        var alternatives = new ArrayList<Candidate>();
        candidate(context, hand, hand.assessment(trump), unresolvedDisguise)
            .ifPresent(alternatives::add);
        if (trump == Trump.NO_TRUMP && hand.assessment(trump).ceilingPoints() == Bid.MAX_POINTS)
          candidateFrom(context, hand, hand.assessment(trump), unresolvedDisguise, Bid.MAX_POINTS)
              .filter(c -> alternatives.stream().noneMatch(a -> a.bid().equals(c.bid())))
              .ifPresent(alternatives::add);
        if (trump != Trump.NO_TRUMP) {
          var developed =
              mighty.ai.planning.SuitFriendPlan.choose(hand.cards(), buried, trump)
                  .filter(
                      route ->
                          trump.matches(route.openingSuit())
                              && route.selection() instanceof mighty.game.friend.CardFriend);
          var full = new Bid(Bid.MAX_POINTS, trump);
          if (developed.isPresent()
              && ContractChangeRules.canChange(
                  context.awarded(), context.current(), full, context.phase()))
            alternatives.add(new Candidate(full, developed.get().selection()));
        }
        for (var next : alternatives) {
          var nextPlan = plan(next.bid(), buried, next.friend());
          if (trump != Trump.NO_TRUMP) {
            alternativesToCompare.add(nextPlan);
            continue;
          }
          var main = NoTrumpPlanner.withFriend(
              hand.cards(), buried,
              next.friend() instanceof mighty.game.friend.CardFriend called
                  ? called.card()
                  : Rules.mighty(Trump.NO_TRUMP)).primary();
          // 버림은 기존 탐색 순서에서 첫 후보를 사용하며, 같은 운영을 반복해서 재대국하지 않습니다.
          alternativesByPurpose.putIfAbsent(new SupportPurpose(next.bid(), next.friend(), main),
              nextPlan);
        }
      }
    }
    alternativesToCompare.addAll(alternativesByPurpose.values());
    return bestBySettlement(context, view.hand(), baseline, alternativesToCompare);
  }

  private PreparationPlan bestBySettlement(
      ContractContext context, List<Card> seen, PreparationPlan baseline,
      Collection<PreparationPlan> alternatives) {
    var auction = DiscardCandidateComparison.relativeAuction(context.self(), context.auction());
    var best = qualified(seen, baseline).orElse(null);
    var eligible = new LinkedHashSet<PreparationPlan>();
    alternatives.forEach(candidate -> qualified(seen, candidate).ifPresent(eligible::add));
    if (best == null) {
      best = suitedFallback(context, seen,
          context.phase() == GamePhase.FRIEND ? Optional.of(baseline.discarded()) : Optional.empty(),
          () -> baseline);
      if (best.equals(baseline) && eligible.isEmpty()) return best;
      if (best.equals(baseline)) {
        best = eligible.iterator().next();
      }
    }
    for (var alternative : eligible) {
      if (alternative.equals(best)) continue;
      double gain = preparedScores.compareContracts(context.current(), seen, alternative, best, auction);
      var compared = best.contract();
      java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
          () -> "FINAL_SETTLEMENT candidate=" + alternative.contract() + " baseline=" + compared
              + " gain=" + gain);
      if (gain > 0) best = alternative;
    }
    return best;
  }

  /** 버리기 뒤에는 확정된 열 장을 한 번 평가해 공약 후보를 비교합니다. */
  public Bid finalContract(FriendView view, Bid awarded) {
    return finalContract(view, awarded, List.of(awarded, view.contract()));
  }

  public Bid finalContract(FriendView view, Bid awarded, List<Bid> history) {
    var soloContract = oneLossSoloContract(awarded, view.contract(), GamePhase.FRIEND);
    if (qualified(view.hand(), plan(soloContract, view.discardedCards(), SpecialFriend.NONE))
            .filter(p -> p.friend() == SpecialFriend.NONE
                && p.secondLead().isEmpty()).isPresent()
        && NoTrumpSoloPlan.find(view.hand(), view.discardedCards(), soloContract).isPresent()) {
      return soloContract;
    }
    var context =
        new ContractContext(
            view.self(), awarded, view.contract(), history, GamePhase.FRIEND, view.auction());
    if (isFifteenNoTrump(context)) {
      List<Card> seen = new ArrayList<>(view.hand());
      seen.addAll(view.discardedCards());
      if (!view.hand().contains(Joker.INSTANCE)
          && !view.hand().contains(Rules.mighty(Trump.NO_TRUMP))) {
        var fallback = plan(view.contract(), view.discardedCards(), friend.choose(view));
        return suitedFallback(context, seen, Optional.of(view.discardedCards()), () -> fallback)
            .contract();
      }
      return compareAfterFifteenNoTrump(
              context, seen, Optional.of(view.discardedCards()), EnumSet.allOf(Trump.class))
          .contract();
    }
    if (FIFTEEN_NO_TRUMP.equals(awarded)
        && context.current().points() == 17
        && context.current().trump() != Trump.NO_TRUMP) {
      return context.current();
    }
    var kept = BiddingHand.from(view.hand());
    var seen = new ArrayList<>(view.hand());
    seen.addAll(view.discardedCards());
    boolean unresolvedDisguise = unresolvedShortFifteen(context, BiddingHand.from(seen));
    var support =
        unresolvedDisguise
            ? Optional.<BidderSupportPlan>empty()
            : BidderSupportPlan.forContract(
                kept, view.self(), view.auction(), view.contract(), view.discardedCards());
    if (view.contract().trump() != Trump.NO_TRUMP && support.isPresent()
        && !view.discardedCards().contains(support.get().called())
        && HighNoTrumpPlan.find(kept).filter(p -> p.canRun(kept)).isEmpty()) {
      return view.contract();
    }
    var route = highRoute(kept, awarded);
    if (route.isPresent()) {
      var selected =
          retainedContract(route.get(), kept, awarded, view.contract(), GamePhase.FRIEND);
      var retainedPlan = prepare(context,
          evaluate(view.hand(), view.discardedCards(), EnumSet.of(selected.trump())), selected);
      if (qualified(view.hand(), retainedPlan).isPresent()
          && (!selected.equals(FULL_NO_TRUMP)
          || view.contract().points() == Bid.MAX_POINTS
          || approvedFullUpgrade(
              context,
              evaluate(view.hand(), view.discardedCards()),
              retainedPlan.friend()))) {
        return selected;
      }
    }
    var hand = evaluate(view.hand(), view.discardedCards());
    var baseline = prepare(context, hand, view.contract());
    var alternatives = hand.assessments().stream()
        .map(assessment -> candidate(context, hand, assessment, unresolvedDisguise))
        .flatMap(Optional::stream)
        .map(candidate -> plan(candidate.bid(), hand.buried(), candidate.friend()))
        .toList();
    return bestBySettlement(context, seen, baseline, alternatives).contract();
  }

  private static Bid oneLossSoloContract(Bid awarded, Bid current, GamePhase phase) {
    // 바닥 뒤 닷노에서만 기존 규칙의 합법적인 곱노 인상을 검토합니다.
    var seventeen = new Bid(17, Trump.NO_TRUMP);
    return current.equals(FIFTEEN_NO_TRUMP)
            && ContractChangeRules.canChange(awarded, current, seventeen, phase)
        ? seventeen
        : current;
  }

  public static Optional<Bid> beforePublicBid(
      BiddingHand hand, Bid awarded, Bid current, Seat self, List<PublicBid> auction) {
    return beforePublicBid(
        hand,
        awarded,
        current,
        self,
        auction,
        EarlyAuctionPlan.beforeKitty(hand, awarded, current));
  }

  public static Optional<Bid> beforePublicBid(
      BiddingHand hand,
      Bid awarded,
      Bid current,
      Seat self,
      List<PublicBid> auction,
      Optional<Bid> restored) {
    if (restored.isPresent()) {
      return restored;
    }
    if (BidderSupportPlan.forContract(hand, self, auction, current).isPresent()) {
      return Optional.of(current);
    }
    return highBeforeKitty(hand, awarded, current);
  }

  public static Optional<Bid> highBeforeKitty(BiddingHand hand, Bid awarded, Bid current) {
    return highRoute(hand, awarded)
        .filter(plan -> plan.competitiveShape(hand) || plan.hasTwoSources(hand))
        .map(
            plan ->
                current.equals(new Bid(17, Trump.NO_TRUMP)) && !plan.mighty() && plan.joker()
                    ? new Bid(18, plan.suited())
                    : current);
  }

  private static Bid retainedContract(
      HighNoTrumpPlan plan, BiddingHand hand, Bid awarded, Bid current, GamePhase phase) {
    if (current.trump() != Trump.NO_TRUMP && current.points() > 16 && current.points() < 20) {
      return current;
    }
    int points = plan.canRun(hand) ? 20 : current.trump() == Trump.NO_TRUMP ? current.points() : 17;
    var proposed = new Bid(points, Trump.NO_TRUMP);
    return ContractChangeRules.canChange(awarded, current, proposed, phase) ? proposed : current;
  }

  private Optional<PreparationPlan> highPreparation(
      DiscardView view, Bid awarded, List<Bid> history) {
    var seen = BiddingHand.from(view.hand());
    var route = highRoute(seen, awarded);
    if (route.isEmpty()) {
      return Optional.empty();
    }
    var line = route.get();
    List<Card> buried;
    if (view.contract().trump() == Trump.NO_TRUMP || view.contract().points() == 16) {
      // 두 주력 문양을 살리고 같은 옆 문양을 비웁니다. 점수패는 묻어 회수합니다.
      var outside =
          view.hand().stream()
              .filter(StandardCard.class::isInstance)
              .map(StandardCard.class::cast)
              .filter(c -> c.suit() != Suit.SPADE && c.suit() != line.primary())
              .sorted(
                  Comparator.<StandardCard>comparingInt(c -> seen.holding(c.suit()).size())
                      .reversed()
                      .thenComparing(Comparator.comparingInt(StandardCard::points).reversed())
                      .thenComparingInt(c -> c.rank().value()))
              .limit(3)
              .toList();
      if (line.hasTwoSources(seen) && outside.size() == 3) {
        buried = List.copyOf(outside);
      } else {
        var preserved =
            discard.ranked(view, 286).stream()
                .filter(
                    choice ->
                        highRoute(BiddingHand.from(retained(view.hand(), choice)), awarded)
                            .isPresent())
                .findFirst();
        if (preserved.isEmpty()) {
          return Optional.empty();
        }
        buried = preserved.get();
      }
    } else {
      buried = discard.choose(view);
    }
    var kept = retained(view.hand(), buried);
    var hand = BiddingHand.from(kept);
    var retained = highRoute(hand, awarded);
    if (retained.isEmpty()) {
      return Optional.empty();
    }
    var bid = retainedContract(retained.get(), hand, awarded, view.contract(), GamePhase.DISCARD);
    var called =
        friend.choose(new FriendView(view.self(), bid, kept, buried, history, view.auction()));
    if (bid.equals(FULL_NO_TRUMP) && view.contract().points() < Bid.MAX_POINTS) {
      var context =
          new ContractContext(
              view.self(), awarded, view.contract(), history, GamePhase.DISCARD, view.auction());
      if (!approvedFullUpgrade(context, evaluate(kept, buried), called)) {
        return Optional.empty();
      }
    }
    return Optional.of(plan(bid, buried, called));
  }

  private static boolean supports(BidAssessment assessment, Bid bid) {
    return assessment.trump() == bid.trump()
        && assessment.canCompete()
        && assessment.ceilingPoints() >= bid.points();
  }

  private static boolean isFifteenNoTrump(ContractContext context) {
    return FIFTEEN_NO_TRUMP.equals(context.awarded()) && FIFTEEN_NO_TRUMP.equals(context.current());
  }

  private PreparationPlan compareAfterFifteenNoTrump(
      ContractContext context, List<Card> seen, Optional<List<Card>> fixedDiscards,
      Set<Trump> shortlist) {
    var noTrumpHands = handsFor(context, seen, fixedDiscards, FIFTEEN_NO_TRUMP);
    PreparationPlan bestFull = null;
    NoTrumpDistribution bestFullEvidence = null;
    var fullOrder =
        Comparator.comparingInt(NoTrumpDistribution::twentyWins)
            .thenComparingDouble(NoTrumpDistribution::meanPoints);
    for (var hand : noTrumpHands) {
      var assessment = hand.assessment(Trump.NO_TRUMP);
      // 실제 바닥으로 풀노 운영이 완성된 경우의 기존 준비 경로는 별도로 유지합니다.
      if (supports(assessment, FULL_NO_TRUMP)
          && assessment.openingPoints() == Bid.MAX_POINTS
          && ContractChangeRules.canChange(
              context.awarded(), context.current(), FULL_NO_TRUMP, context.phase())) {
        var eligible = qualified(seen, prepare(context, hand, FULL_NO_TRUMP));
        if (eligible.isEmpty()) continue;
        var candidate = eligible.get();
        var evidence = fullUpgradeEvidence(context, hand, candidate.friend());
        if (evidence.isPresent()
            && (bestFullEvidence == null
                || fullOrder.compare(evidence.get(), bestFullEvidence) > 0)) {
          bestFull = candidate;
          bestFullEvidence = evidence.get();
        }
      }
    }
    if (bestFull != null
        && !hasLongJokerRoute(
            bestFull.friend(), retained(seen, bestFull.discarded()), bestFull.discarded())) {
      return bestFull;
    }
    var noTrump = bestRetained(noTrumpHands, FIFTEEN_NO_TRUMP);
    if (fixedDiscards.isEmpty()) {
      // 상위 여덟 개 버리기에 들지 않아도, 탑이 없는 물패 문양을 통째로 비우는 운영을 봅니다.
      for (Suit suit : Suit.values()) {
        List<Card> buried =
            seen.stream()
                .filter(card -> card instanceof StandardCard c && c.suit() == suit)
                .toList();
        if (buried.size() == 3 && buried.stream().allMatch(card -> card.points() == 0)) {
          var kept = retained(seen, buried);
          if (SpreadNoTrumpPlan.available(BiddingHand.from(kept))) {
            noTrump = evaluate(kept, buried, EnumSet.of(Trump.NO_TRUMP));
            break;
          }
        }
      }
    }
    var baseline = prepare(context, noTrump, FIFTEEN_NO_TRUMP);
    PreparationPlan best = qualified(seen, baseline).orElseGet(
        () -> noTrumpHands.stream().map(hand -> prepare(context, hand, FIFTEEN_NO_TRUMP))
            .map(candidate -> qualified(seen, candidate)).flatMap(Optional::stream).findFirst()
            .orElseGet(() -> suitedFallback(context, seen, fixedDiscards, () -> baseline)));
    var baselineBuried = noTrump.buried();
    var earlyReturn =
        noTrumpHands.stream()
            .filter(hand -> !hand.buried().equals(baselineBuried))
            .filter(
                hand ->
                    NoTrumpPlanner.lowOpeningFriendReturn(hand.cards(), hand.buried()).isPresent())
            .max(
                Comparator.comparingInt(
                    hand -> hand.buried().stream().mapToInt(Card::points).sum()));
    if (earlyReturn.isPresent()) {
      var candidate = prepare(context, earlyReturn.get(), FIFTEEN_NO_TRUMP);
      if (qualified(seen, candidate).filter(candidate::equals).isPresent()
          && candidate.friend() == SpecialFriend.FIRST_TRICK
          && preparedScores.prefers(
              context.current(),
              seen,
              candidate,
              best,
              DiscardCandidateComparison.relativeAuction(context.self(), context.auction()))) {
        best = candidate;
      }
    }
    for (Trump trump : shortlist) {
      // 닷노로 낙찰받았어도 바닥 이후 곱노가 가능하면 같은 배분에서 비교합니다.
      // 문양 전환만 후보로 만들면 노기루 상향은 평가 전에 탈락합니다.
      var bid = new Bid(17, trump);
      if (!ContractChangeRules.canChange(
          context.awarded(), context.current(), bid, context.phase())) {
        continue;
      }
      var suited = bestRetained(handsFor(context, seen, fixedDiscards, bid), bid);
      if (!supports(suited.assessment(trump), bid)) {
        continue;
      }
      var eligible = qualified(seen, prepare(context, suited, bid));
      if (eligible.isEmpty()) continue;
      var candidate = eligible.get();
      boolean preferred =
          preparedScores.prefers(
              context.current(),
              seen,
              candidate,
              best,
              DiscardCandidateComparison.relativeAuction(context.self(), context.auction()));
      if (preferred) {
        best = candidate;
      }
    }
    var longJokerDiscards =
        fixedDiscards.isEmpty() ? longJokerDiscards(seen) : Optional.<List<Card>>empty();
    var seventeenNoTrump = new Bid(17, Trump.NO_TRUMP);
    if (longJokerDiscards.isPresent()
        && ContractChangeRules.canChange(
            context.awarded(), context.current(), seventeenNoTrump, context.phase())) {
      var buried = longJokerDiscards.get();
      var candidate = prepare(context, evaluate(retained(seen, buried), buried, EnumSet.of(Trump.NO_TRUMP)), seventeenNoTrump);
      var eligible = qualified(seen, candidate);
      if (eligible.isPresent()) candidate = eligible.get();
      if (eligible.isPresent() && !candidate.equals(best)
          && hasLongJokerRoute(candidate.friend(), retained(seen, buried), buried)
          && preparedScores.prefers(
              context.current(),
              seen,
              candidate,
              best,
              DiscardCandidateComparison.relativeAuction(context.self(), context.auction()))) {
        best = candidate;
      }
    }
    if (bestFull != null
        && preparedScores.prefers(
            context.current(),
            seen,
            bestFull,
            best,
            DiscardCandidateComparison.relativeAuction(context.self(), context.auction()))) {
      return bestFull;
    }
    return best;
  }

  private static boolean hasLongJokerRoute(
      mighty.game.friend.FriendSelection friend, List<Card> kept, List<Card> buried) {
    if (!(friend instanceof mighty.game.friend.CardFriend called)
        || !(called.card() instanceof Joker)) {
      return false;
    }
    var hand = BiddingHand.from(kept);
    return NoTrumpPlanner.jokerLongSuitOpening(hand, buried, NoTrumpPlanner.signallingSuit(hand))
        .isPresent();
  }

  private static Optional<List<Card>> longJokerDiscards(List<Card> seen) {
    var hand = BiddingHand.from(seen);
    var main = NoTrumpPlanner.signallingSuit(hand);
    var opening = NoTrumpPlanner.jokerLongSuitOpening(hand, List.of(), main);
    if (opening.isEmpty()) {
      return Optional.empty();
    }
    var keptLoss =
        seen.stream()
            .filter(
                card ->
                    card instanceof StandardCard c
                        && c.suit() != main
                        && card.points() == 0
                        && hand.ordinaryHolding(c.suit(), Trump.NO_TRUMP).size() == 1)
            .findFirst();
    if (keptLoss.isEmpty()) {
      return Optional.empty();
    }
    var bury =
        seen.stream()
            .filter(
                card ->
                    card instanceof StandardCard c
                        && c.suit() != main
                        && !card.equals(keptLoss.get())
                        && hand.ordinaryHolding(c.suit(), Trump.NO_TRUMP).ranks().indexOf(c.rank())
                            >= hand.ordinaryTopRunLength(c.suit(), Trump.NO_TRUMP))
            .sorted(Comparator.comparingInt(Card::points).reversed())
            .limit(3)
            .toList();
    return bury.size() == 3 ? Optional.of(bury) : Optional.empty();
  }

  private List<EvaluatedHand> handsFor(
      ContractContext context, List<Card> seen, Optional<List<Card>> fixedDiscards, Bid bid) {
    var discardChoices =
        fixedDiscards
            .map(List::of)
            .orElseGet(
                () ->
                    discard.ranked(
                        context.discardView(bid, seen), bid.trump() == Trump.NO_TRUMP ? 8 : 1));
    if (bid.trump() == Trump.NO_TRUMP && fixedDiscards.isEmpty()) {
      discardChoices = addSideWaterDiscards(seen, discardChoices);
      discardChoices = addDevelopmentDiscards(context.discardView(bid, seen), discardChoices);
    }
    return discardChoices.stream()
        .map(buried -> evaluate(retained(seen, buried), buried, EnumSet.of(bid.trump())))
        .toList();
  }

  /** 각 문양의 상위 지원으로 개발할 길이를 보존하는 후보를 정적 순위 밖에서도 남깁니다. */
  private List<List<Card>> addDevelopmentDiscards(DiscardView view, List<List<Card>> choices) {
    var all = discard.ranked(view, Integer.MAX_VALUE);
    var result = new LinkedHashSet<>(choices);
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    for (Suit suit : Suit.values()) {
      var line =
          view.hand().stream()
              .filter(c -> c instanceof StandardCard s && s.suit() == suit && !c.equals(mighty))
              .toList();
      if (line.size() < 2 || line.stream().noneMatch(c -> c.points() > 0)) continue;
      // 보존 목적이 다른 문양별 대표 하나만 추가합니다. 전체 조합에 대국을 돌리지 않습니다.
      all.stream()
          .filter(buried -> Collections.disjoint(buried, line))
          .filter(buried -> !buried.contains(mighty) && !buried.contains(Joker.INSTANCE))
          .findFirst()
          .ifPresent(result::add);
      for (Suit supporting : Suit.values()) {
        if (supporting.ordinal() <= suit.ordinal()) continue;
        var other =
            view.hand().stream()
                .filter(
                    c -> c instanceof StandardCard s && s.suit() == supporting && !c.equals(mighty))
                .toList();
        if (other.size() < 2 || other.stream().noneMatch(c -> c.points() > 0)) continue;
        all.stream()
            .filter(
                buried -> Collections.disjoint(buried, line) && Collections.disjoint(buried, other))
            .filter(buried -> !buried.contains(mighty) && !buried.contains(Joker.INSTANCE))
            .findFirst()
            .ifPresent(result::add);
      }
    }
    return List.copyOf(result);
  }

  /** 특수카드 둘이 있으면 사이드 탑을 남기고 같은 문양의 물패를 모두 비워 보는 대안도 평가합니다. */
  private static List<List<Card>> addSideWaterDiscards(List<Card> seen, List<List<Card>> choices) {
    var hand = BiddingHand.from(seen);
    if (!hand.hasMighty(Trump.NO_TRUMP) || !hand.hasJoker()) {
      return choices;
    }
    var primary = NoTrumpPlanner.signallingSuit(hand);
    var alternatives = new LinkedHashSet<>(choices);
    for (Suit side : Suit.values()) {
      if (side == primary || hand.ordinaryTopRunLength(side, Trump.NO_TRUMP) == 0) continue;
      List<Card> water =
          seen.stream()
              .filter(card -> card instanceof StandardCard c && c.suit() == side && c.points() == 0)
              .toList();
      if (water.size() == 3) alternatives.add(water);
    }
    NoTrumpPlanner.lowOpeningFriendReturn(hand, List.of())
        .ifPresent(
            suit -> {
              var sideLosses =
                  seen.stream()
                      .filter(
                          card ->
                              card instanceof StandardCard c
                                  && c.suit() != suit
                                  && !c.equals(Rules.mighty(Trump.NO_TRUMP)))
                      .map(StandardCard.class::cast)
                      .filter(
                          card ->
                              hand.ordinaryHolding(card.suit(), Trump.NO_TRUMP)
                                      .ranks()
                                      .indexOf(card.rank())
                                  >= hand.ordinaryTopRunLength(card.suit(), Trump.NO_TRUMP))
                      .sorted(
                          Comparator.comparingInt(StandardCard::points)
                              .reversed()
                              .thenComparingInt(card -> card.rank().value()))
                      .limit(3)
                      .map(Card.class::cast)
                      .toList();
              if (sideLosses.size() == 3) alternatives.add(sideLosses);
            });
    return List.copyOf(alternatives);
  }

  private EvaluatedHand bestRetained(List<EvaluatedHand> hands, Bid bid) {
    return hands.stream()
        .filter(hand -> supports(hand.assessment(bid.trump()), bid))
        .findFirst()
        .orElseGet(() -> hands.get(0));
  }

  private PreparationPlan prepare(ContractContext context, EvaluatedHand hand, Bid bid) {
    var selection = friend.choose(context.friendView(bid, hand.kept(), hand.buried()));
    if (!bid.equals(context.current())) {
      selection = friend.choose(publishedCandidate(context, hand, bid, selection));
    }
    return plan(bid, hand.buried(), selection);
  }

  private boolean approvedFullUpgrade(
      ContractContext context,
      EvaluatedHand hand,
      mighty.game.friend.FriendSelection proposedFriend) {
    return context.current().points() == Bid.MAX_POINTS
        || fullUpgradeEvidence(context, hand, proposedFriend).isPresent();
  }

  private Optional<NoTrumpDistribution> fullUpgradeEvidence(
      ContractContext context,
      EvaluatedHand hand,
      mighty.game.friend.FriendSelection proposedFriend) {
    var qualified = qualifyNoTrump(hand.kept(), plan(FULL_NO_TRUMP, hand.buried(), proposedFriend));
    if (qualified.isEmpty()) return Optional.empty();
    var plan = qualified.get();
    var published = publishedCandidate(context, hand, FULL_NO_TRUMP, plan.friend());
    var opening =
        NoTrumpOpeningPlanner.plan(
            hand.cards(),
            hand.buried(),
            plan.friend(),
            Bid.MAX_POINTS,
            published.contractHistory());
    return NoTrumpDistributionEvaluator.fullUpgradeEvidence(hand.cards(), hand.buried(), opening);
  }

  private FriendView publishedCandidate(
      ContractContext context,
      EvaluatedHand hand,
      Bid bid,
      mighty.game.friend.FriendSelection proposedFriend) {
    var history = new ArrayList<>(context.history());
    var current = context.current();
    if (context.phase() == GamePhase.DISCARD) {
      var seen = new ArrayList<>(hand.kept());
      seen.addAll(hand.buried());
      var draft = new DiscardView(context.self(), current, seen, context.auction());
      var upgrade = plan(bid, hand.buried(), proposedFriend);
      var declarations =
          PreparationDeclarations.discardDeclarations(draft, context.awarded(), history, upgrade);
      appendDeclarations(history, declarations);
      current = bid;
    }
    var before =
        new FriendView(
            context.self(), current, hand.kept(), hand.buried(), history, context.auction());
    appendDeclarations(history, declarationSequence(before, context.awarded(), history, bid));
    return new FriendView(
        context.self(), bid, hand.kept(), hand.buried(), history, context.auction());
  }

  private Optional<Candidate> candidate(
      ContractContext context,
      EvaluatedHand hand,
      BidAssessment assessment,
      boolean unresolvedDisguise) {
    return candidateFrom(context, hand, assessment, unresolvedDisguise, 0);
  }

  private Optional<Candidate> candidateFrom(
      ContractContext context,
      EvaluatedHand hand,
      BidAssessment assessment,
      boolean unresolvedDisguise,
      int minimum) {
    if (!assessment.canCompete()) {
      return Optional.empty();
    }
    Trump trump = assessment.trump();
    if (!unresolvedDisguise
        && context.phase() == GamePhase.DISCARD
        && abandonsTrump(context.current().trump(), trump, hand)) {
      return Optional.empty();
    }
    // 신규 진입 기본값이 현재 공약보다 높아도 이미 낙찰된 합법 공약의 운영은 비교합니다.
    int start =
        context.current().trump() == trump
            ? context.current().points()
            : Math.max(context.current().points(), assessment.openingPoints());
    for (int points = Math.max(start, minimum); points <= assessment.ceilingPoints(); points++) {
      var bid = new Bid(points, trump);
      if (!ContractChangeRules.canChange(
          context.awarded(), context.current(), bid, context.phase())) {
        continue;
      }
      var selection = friend.choose(context.friendView(bid, hand.kept(), hand.buried()));
      if (!bid.equals(context.current())) {
        selection = friend.choose(publishedCandidate(context, hand, bid, selection));
      }
      if (bid.equals(FULL_NO_TRUMP) && !approvedFullUpgrade(context, hand, selection)) {
        continue;
      }
      java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
          () -> "AFTER_KITTY qualifying=" + bid);
      // 문양별로 조건을 충족한 첫 공약의 점수를 사용합니다.
      return Optional.of(new Candidate(bid, selection));
    }
    return Optional.empty();
  }

  private static boolean unresolvedShortFifteen(ContractContext context, BiddingHand seen) {
    var current = context.current();
    return current.equals(context.awarded())
        && current.points() == 15
        && current.trump() != Trump.NO_TRUMP
        && seen.trumpCount(current.trump()) <= 2;
  }

  private static boolean abandonsTrump(Trump current, Trump candidate, EvaluatedHand hand) {
    if (current == Trump.NO_TRUMP || current == candidate) {
      return false;
    }
    boolean allKnownTrumpBuried =
        hand.kept().stream()
            .noneMatch(
                card ->
                    card instanceof StandardCard standard
                        && current.matches(standard.suit())
                        && !standard.equals(mighty.game.rule.Rules.mighty(candidate)));
    return allKnownTrumpBuried
        && PublicContractHistory.suitOf(candidate)
            .map(suit -> hand.cards().ordinaryTopRunLength(suit, candidate) == 0)
            .orElse(true);
  }

  /** 풀노 확정 전에 합법적인 풀 문양 선언으로 반환받을 주력을 공개합니다. */
  public List<Bid> declarations(FriendView view, Bid awarded, List<Bid> history) {
    return resolveContract(view, awarded, history).declarations();
  }

  public ContractResolution resolveContract(FriendView view, Bid awarded, List<Bid> history) {
    Bid selected = finalContract(view, awarded, history);
    return resolvePreparedContract(view, awarded, history, selected);
  }

  /** 버림만 입력받은 경우에도 최종 노기루의 프렌드와 조커콜 계획을 같은 패로 확정합니다. */
  public PreparationPlan finalNoTrumpFriend(FriendView view) {
    var candidate = plan(view.contract(), view.discardedCards(), friend.choose(view));
    return qualifyNoTrump(view.hand(), candidate).orElse(candidate);
  }

  /** 이미 버림과 함께 평가한 공약의 공개 순서만 확정합니다. 다른 공약을 다시 탐색하지 않습니다. */
  public ContractResolution resolvePreparedContract(
      FriendView view, Bid awarded, List<Bid> history, Bid selected) {
    return new ContractResolution(selected, declarationSequence(view, awarded, history, selected));
  }

  private static PreparationPlan plan(
      Bid bid, List<Card> buried, mighty.game.friend.FriendSelection selection) {
    return new PreparationPlan(bid, buried, selection, "자기 패의 회수·상위 연결과 합법 변경 비용을 비교했습니다.");
  }

  private static List<Card> retained(List<Card> original, List<Card> buried) {
    var kept = new ArrayList<>(original);
    kept.removeAll(buried);
    return List.copyOf(kept);
  }

  private Set<Trump> discardShortlist(ContractContext context, List<Card> seen) {
    var hand = BiddingHand.from(seen);
    var shortlist = EnumSet.of(context.current().trump());
    for (Trump trump : Trump.values()) {
      if (trump == context.current().trump()) {
        continue;
      }
      if (trump == Trump.NO_TRUMP) {
        if (BiddingHandEvaluator.hasNoTrumpControl(hand)
            && ContractChangeRules.canChange(context.awarded(), context.current(), FULL_NO_TRUMP,
                context.phase())) {
          shortlist.add(trump);
        }
        continue;
      }
      // 풀 지원은 버림으로 사이드 물패를 비우면 새로 가능해질 수 있습니다.
      boolean fullSupport = !isFifteenNoTrump(context) && canDevelopSuitedFull(hand, trump)
          && ContractChangeRules.canChange(context.awarded(), context.current(),
              new Bid(Bid.MAX_POINTS, trump), context.phase());
      if (fullSupport || firstChange(context.awarded(), context.current(), context.phase(),
          bids.suited(hand, trump)).isPresent()) {
        shortlist.add(trump);
      }
    }
    java.util.logging.Logger.getLogger("mighty.ai.contract").fine(
        () -> "AFTER_KITTY current=" + context.current() + " denominations=" + shortlist);
    return shortlist;
  }

  private static boolean canDevelopSuitedFull(BiddingHand hand, Trump trump) {
    // 지정 프렌드 풀 운영은 상위 장벽보다 긴 기루와 제어된 사이드가 필요합니다.
    return hand.hasMighty(trump) && hand.hasJoker() && hand.trumpCount(trump) >= 4
        && Arrays.stream(Suit.values())
            .filter(suit -> !trump.matches(suit))
            .mapToInt(suit -> hand.ordinaryHolding(suit, trump).size()
                - hand.ordinaryTopRunLength(suit, trump))
            .sum() <= 3;
  }

  private EvaluatedHand evaluate(List<Card> kept, List<Card> buried, Set<Trump> shortlist) {
    var cards = BiddingHand.from(kept);
    return new EvaluatedHand(kept, buried, cards, bids.assess(cards, buried, shortlist));
  }

  private EvaluatedHand evaluate(List<Card> kept, List<Card> buried) {
    var cards = BiddingHand.from(kept);
    return new EvaluatedHand(kept, buried, cards, bids.assess(cards, buried));
  }

  private record ContractContext(
      Seat self,
      Bid awarded,
      Bid current,
      List<Bid> history,
      GamePhase phase,
      List<PublicBid> auction) {

    DiscardView discardView(Bid bid, List<Card> cards) {
      return new DiscardView(self, bid, cards, auction);
    }

    FriendView friendView(Bid bid, List<Card> kept, List<Card> buried) {
      return new FriendView(self, bid, kept, buried, history, auction);
    }
  }

  private record EvaluatedHand(
      List<Card> kept, List<Card> buried, BiddingHand cards, List<BidAssessment> assessments) {

    BidAssessment assessment(Trump trump) {
      return assessments.stream().filter(value -> value.trump() == trump).findFirst().orElseThrow();
    }
  }

  private record Candidate(Bid bid, mighty.game.friend.FriendSelection friend) {}

  private record SupportPurpose(
      Bid contract, mighty.game.friend.FriendSelection friend, Suit main) {}
}
