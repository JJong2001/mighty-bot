package mighty.ai.play;

import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.game.Role;
import mighty.game.GamePhase;
import mighty.game.bidding.BiddingResult;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.observation.Context;
import mighty.game.round.RoundState;
import mighty.game.round.ChipEvaluation;
import mighty.game.trick.PublicPlay;
import mighty.game.Seat;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.friend.NoFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.observation.View;
import mighty.game.round.RoundResult;
import mighty.game.rule.Rules;
import mighty.game.rule.TrickConditions;
import mighty.model.*;

/** D18: pay for the last loose card before defenders can concentrate their points. */
final class EarlyLossTiming {
  static final String OPTION = PersonalStrategyDefaults.D18;
  static final String EXTENDED_OPTION = "mighty.experimental.declarerEarlyLossTimingExtended";
  private static final int SAMPLES = 16;
  private EarlyLossTiming() {}

  static PlayDecision prefer(View view, PlayFacts facts, List<Action> legal, PlayDecision baseline) {
    boolean extended = PersonalStrategyDefaults.enabled(EXTENDED_OPTION) && view.hand().size() > 5;
    if (!(extended || PersonalStrategyDefaults.enabled(OPTION)) || view.role() != Role.DECLARER
        || !view.trick().isEmpty() || !extended && view.trickNumber().isFirst()
        || view.hand().size() < 2 || !extended && view.hand().size() > 5 || view.contract().points() == 20
        || !(view.context().friendStatus() instanceof RevealedFriend
            || view.context().friendStatus() instanceof NoFriend)) return baseline;
    var trump = view.contract().trump();
    var mighty = Rules.mighty(trump);
    var outside = facts.cards().outsideCards();
    // An unseen live special could invalidate the assumption that every other
    // trick is controlled. Do not turn a promotion attempt into a concession.
    if (outside.contains(mighty) || outside.contains(Joker.INSTANCE)) return baseline;
    if (!facts.isMasterLead(baseline.action())) return baseline;
    var normal = view.hand().stream().filter(c -> c instanceof StandardCard && !c.equals(mighty))
        .map(StandardCard.class::cast).toList();
    var loose = normal.stream().filter(c -> !facts.isSuitTop(c)
        || trump != Trump.NO_TRUMP && !trump.matches(c.suit())).toList();
    if (loose.size() != 1) return baseline;
    var loser = loose.get(0);
    if (trump.matches(loser.suit()) || facts.isSuitTop(loser)
        || normal.stream().filter(c -> c.suit() == loser.suit()).count() != 1) return baseline;
    // A possible enemy stopper is needed; a wholly friendly topper is not a
    // planned loss. Strong ordinary side winners in trump are not counted as water.
    if (facts.cards().outsideCards(loser.suit()).stream()
        .filter(c -> c.rank().value() > loser.rank().value())
        .noneMatch(c -> facts.locations().possibleHolders(c).stream().anyMatch(s -> !facts.teams().isAlly(s))))
      return baseline;
    var candidate = legal.stream().filter(a -> a instanceof StandardPlay p && !p.call()
        && p.card().equals(loser)).findFirst();
    if (candidate.isEmpty()) return baseline;
    boolean joker = view.hand().contains(Joker.INSTANCE);
    boolean ownMighty = view.hand().contains(mighty);
    // Joker is inactive in the last trick; a live gun may also force it out
    // before its intended recovery. Reserve a genuine legal way back to lead.
    if (joker && (view.hand().size() < 3 || (!extended || !ownMighty) && outside.contains(Rules.gun(trump)))) return baseline;
    if (ownMighty && joker && normal.size() == 1) return baseline;
    if (trump == Trump.NO_TRUMP && !ownMighty && !joker) return baseline;
    if (trump != Trump.NO_TRUMP && !ownMighty && !joker
        && normal.stream().noneMatch(c -> trump.matches(c.suit()))) return baseline;
    int budget = RoundResult.TOTAL_CARD_POINTS - view.contract().points()
        - view.context().history().stream().filter(t -> !facts.teams().isAlly(t.winner()))
            .mapToInt(t -> t.points()).sum();
    if (budget <= 0) return baseline;
    var seats = view.context().playOrder().seats().stream().filter(s -> !s.equals(view.self())).toList();
    var now = Rules.conditionsFor(trump, view.trickNumber(), candidate.orElseThrow());
    // Hard ceiling independent of the sampled distributions. A point card can
    // be contributed at most once, and each seat can contribute at most one.
    int maskSet = 1;
    for (var card : outside) if (card.points() > 0) {
      int expanded = maskSet;
      for (int mask = 0; mask < (1 << seats.size()); mask++) if ((maskSet & (1 << mask)) != 0)
        for (int s = 0; s < seats.size(); s++) if ((mask & (1 << s)) == 0
            && facts.locations().mayPlay(seats.get(s), card, now))
          expanded |= 1 << (mask | (1 << s));
      maskSet = expanded;
    }
    int ceiling = loser.points();
    for (int mask = 0; mask < (1 << seats.size()); mask++) if ((maskSet & (1 << mask)) != 0)
      ceiling = Math.max(ceiling, loser.points() + Integer.bitCount(mask));
    if (ceiling > budget || ceiling == 0 && outside.stream().noneMatch(c -> c.points() > 0)) return baseline;

    var cash = cashSuits(view, baseline.action(), loser);
    if (cash.size() != view.hand().size() - 1) return baseline;
    var late = Rules.conditionsFor(trump, new TrickNumber(10), candidate.orElseThrow());
    // Compare the same public-compatible residual deals. This is a defense
    // opportunity model (maximum possible point exposure), not a chip EV.
    var domains = new HashMap<Card,List<Integer>>();
    for (var c : outside) {
      var holders = new ArrayList<Integer>();
      for (int s=0;s<seats.size();s++) if (facts.locations().possibleHolders(c).contains(seats.get(s)))
        holders.add(s);
      if (holders.isEmpty() || !(c instanceof StandardCard)) return baseline;
      domains.put(c, holders);
    }
    if (outside.size() != seats.size() * view.hand().size()) return baseline;
    var random = new Random(31L * outside.toString().hashCode() + view.hand().stream().map(Card::toCode).sorted().toList().hashCode());
    var unique = new HashSet<String>();
    int gain = 0, improvements = 0, regressions = 0;
    var worlds = new ArrayList<List<List<StandardCard>>>();
    for (int attempt=0; attempt<SAMPLES*2 && unique.size()<SAMPLES; attempt++) {
      var cards = new ArrayList<>(outside);
      Collections.shuffle(cards, random);
      cards.sort(Comparator.comparingInt(c -> domains.get(c).size()));
      var hands = new ArrayList<List<StandardCard>>();
      for (int s=0;s<seats.size();s++) hands.add(new ArrayList<>());
      if (!assign(cards, domains, hands, 0, view.hand().size(), random, new int[]{256})) continue;
      var key = hands.stream().map(h -> h.stream().map(Card::toCode).sorted().toList().toString()).toList().toString();
      if (!unique.add(key)) continue;
      worlds.add(hands.stream().map(List::copyOf).toList());
      var earlyChoices = hands.stream().map(h -> following(h, loser.suit())).toList();
      var lateChoices = hands.stream().map(h -> h.stream().filter(c -> canKeep(h, c, cash, 0)).toList()).toList();
      if (lateChoices.stream().anyMatch(List::isEmpty)) return baseline;
      int early = exposure(seats, facts, loser, now, earlyChoices);
      int delayed = exposure(seats, facts, loser, late, lateChoices);
      gain += delayed - early;

      if (delayed > early) improvements++;
      if (delayed < early) regressions++;
    }
    int count = unique.size();
    boolean known = domains.values().stream().allMatch(h -> h.size() == 1);
    if ((!known && count < 4) || count == 0 || gain*2 < count || improvements <= regressions)
      return baseline;
    // A point-pressure signal proposes the arm; real-policy continuations
    // decide whether the ally/defender reactions make it worthwhile.
    int pairedGain = 0, best = 0, paired = 0, favorable = 0, unfavorable = 0;
    var policy = new RulePlayPolicy();
    int confirmationSamples = extended ? 4 : 6;
    for (var world : worlds.subList(0, Math.min(confirmationSamples, worlds.size()))) {
      int[] pair = replayPair(view, seats, world, baseline.action(), candidate.orElseThrow(), policy);
      if (pair == null) continue;
      if (pair[2] < pair[1]) return baseline; // never introduce a contract failure in confirmation
      int delta = pair[0];
      pairedGain += delta;
      if (delta > 0) favorable++;
      if (delta < 0) unfavorable++;
      best = Math.max(best,delta);
      paired++;
    }
    if (paired < Math.min(confirmationSamples, count) || pairedGain <= 0
        || (!known && (pairedGain <= best || favorable <= unfavorable))) return baseline;
    // The pressure estimate only generates an arm; it does not override a
    // better confirmed cash-and-return plan or force concessions on ties.
    return new PlayDecision(candidate.orElseThrow(), (extended ? "D18-R: early loose card before point concentration; " : "D18: last loose card before point concentration; ")
        + count + " public-compatible deals, delayed minus early defensive exposure=" + gain
        + ", current ceiling=" + ceiling + ", budget=" + budget + ", paired chip gain=" + pairedGain + "/" + paired, true);
  }

  private static int[] replayPair(View view, List<Seat> seats, List<List<StandardCard>> world,
      Action baseline, Action early, RulePlayPolicy policy) {
    var full = new LinkedHashMap<Seat,List<Card>>();
    for (var seat : view.context().playOrder().seats()) {
      var h = new ArrayList<Card>();
      view.context().history().forEach(t -> t.cards().stream()
          .filter(p -> p.seat().equals(seat)).forEach(p -> h.add(p.action().card())));
      if (seat.equals(view.self())) h.addAll(view.hand());
      else h.addAll(world.get(seats.indexOf(seat)));
      full.put(seat,List.copyOf(h));
    }
    var buried = ((DeclarerInfo)view.privateInfo()).discardedCards();
    int[] chips = new int[2], made = new int[2];
    try (var draw = ChipEvaluation.withDraw(full,buried)) {
      for (int i=0;i<2;i++) {
        var ctx = view.context();
        var r = RoundState.start(ctx.playOrder(),new BiddingResult(view.self(),view.contract()),
            full,buried,ctx.auction());
        r.takeKitty(view.self()); r.discard(view.self(),buried); r.chooseFriend(view.self(),view.friendSelection());
        try {
          ctx.history().forEach(t -> t.cards().forEach(r::play));
        } catch (IllegalArgumentException incompatible) { return null; }
        if (r.phase()!=GamePhase.PLAY || !r.currentView().self().equals(view.self())) return null;
        r.play(new PublicPlay(view.self(),i==0?baseline:early));
        while (r.phase()==GamePhase.PLAY) {
          var v=r.currentView();
          var c=v.context();
          var observed=new Context(c.playOrder(),c.declarer(),c.friendStatus(),c.history(),
              ctx.contractHistory(),ctx.auction());
          var turn=new View(v.self(),v.privateInfo(),v.role(),v.contract(),v.friendSelection(),observed,v.trick());
          r.play(new PublicPlay(v.self(),policy.chooseForEarlyLossTrial(turn)));
        }
        var result=r.result().orElseThrow();
        chips[i]=ChipEvaluation.score(result,view.friendSelection()==SpecialFriend.NONE,view.self());
        made[i]=result.succeeded()?1:0;
      }
    }
    return new int[]{chips[1]-chips[0],made[0],made[1]};
  }

  private static List<Suit> cashSuits(View view, Action baseline, StandardCard loser) {
    // The usual first cash is authoritative. Approximate the rest by exhausting
    // ordinary top runs; the Joker can choose an existing run rather than an
    // arbitrary suit. No actual other hand is ever used here.
    var result = new ArrayList<Suit>();
    result.add(Rules.conditionsFor(view.contract().trump(), view.trickNumber(), baseline).leadSuit());
    var rest = view.hand().stream().filter(c -> !c.equals(loser) && !c.equals(baseline.card())).toList();
    var ordinary = rest.stream().filter(c -> c instanceof StandardCard).map(StandardCard.class::cast)
        .sorted(Comparator.comparing((StandardCard c) -> c.suit().ordinal())
            .thenComparing(Comparator.comparingInt((StandardCard c) -> c.rank().value()).reversed())).toList();
    if (rest.contains(Joker.INSTANCE)) {
      if (ordinary.isEmpty()) return List.of();
      result.add(ordinary.get(0).suit());
    }
    ordinary.forEach(c -> result.add(c.suit()));
    return result;
  }

  private static boolean assign(List<Card> cards, Map<Card,List<Integer>> domains,
      List<List<StandardCard>> hands, int index, int size, Random random, int[] budget) {
    if (index == cards.size()) return true;
    if (--budget[0] < 0) return false;
    var card = cards.get(index);
    var holders = new ArrayList<>(domains.get(card));
    Collections.shuffle(holders, random);
    for (int s : holders) {
      var h = hands.get(s);
      if (h.size() == size) continue;
      h.add((StandardCard) card);
      if (assign(cards, domains, hands, index+1, size, random, budget)) return true;
      h.remove(h.size()-1);
    }
    return false;
  }

  private static List<StandardCard> following(List<StandardCard> hand, Suit suit) {
    var matching = hand.stream().filter(c -> c.suit() == suit).toList();
    return matching.isEmpty() ? hand : matching;
  }

  private static boolean canKeep(List<StandardCard> hand, StandardCard reserve, List<Suit> cash, int i) {
    int[] counts = new int[Suit.values().length];
    for (var card : hand) counts[card.suit().ordinal()]++;
    counts[reserve.suit().ordinal()]--;
    return keepCounts(counts, reserve.suit().ordinal(), cash, i, new HashMap<>());
  }

  /** Following obligations depend on suits, not ranks. Avoid factorial rank permutations. */
  private static boolean keepCounts(int[] counts, int reserve, List<Suit> cash, int i,
      Map<String, Boolean> memo) {
    if (i == cash.size()) return true;
    int lead = cash.get(i) == null ? -1 : cash.get(i).ordinal();
    String key = i + ":" + Arrays.toString(counts);
    var cached = memo.get(key);
    if (cached != null) return cached;
    boolean follow = lead >= 0 && (counts[lead] > 0 || lead == reserve);
    for (int s=0;s<counts.length;s++) {
      if (counts[s] == 0 || follow && s != lead) continue;
      counts[s]--;
      boolean possible = keepCounts(counts, reserve, cash, i+1, memo);
      counts[s]++;
      if (possible) { memo.put(key,true); return true; }
    }
    memo.put(key,false);
    return false;
  }

  private static int exposure(List<Seat> seats, PlayFacts facts, StandardCard loser,
      TrickConditions conditions, List<List<StandardCard>> choices) {
    int maximum = 0;
    int strength = Rules.strength(loser, conditions);
    for (int winner=0;winner<seats.size();winner++) {
      if (facts.teams().isAlly(seats.get(winner))) continue;
      for (var win : choices.get(winner)) {
        int winStrength = Rules.strength(win, conditions);
        if (winStrength <= strength) continue;
        int total = loser.points() + win.points();
        boolean possible = true;
        for (int s=0;s<seats.size();s++) if (s!=winner) {
          int pts = choices.get(s).stream().filter(c -> Rules.strength(c, conditions)<winStrength)
              .mapToInt(Card::points).max().orElse(-1);
          if (pts<0) { possible=false; break; }
          total+=pts;
        }
        if (possible) maximum=Math.max(maximum,total);
      }
    }
    return maximum;
  }
}
