package mighty.ai.bidding;

import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import mighty.game.GamePhase;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.bidding.BidOffer;
import mighty.game.bidding.ContractChangeRules;
import mighty.game.bidding.PublicBid;
import mighty.game.deal.DealFormat;
import mighty.game.observation.BiddingView;
import mighty.model.Card;
import mighty.model.Rank;
import mighty.model.Suit;
import mighty.model.Trump;

/** B08-R: keep the auction action and the possible contract after award separate. */
public final class NoTrumpRebidRevised {
  public static final String PROPERTY = "mighty.experimental.noTrumpRebidRevised";
  public static final String PRIORITY = mighty.ai.PersonalStrategyDefaults.B08_R2;

  // B08-R2 changes only the first response. Later competition and preparation
  // deliberately use the caller's existing profile, including the B08-R switch.
  static Optional<BidOffer> priorityResponse(BiddingView view, PublicBid standing, List<BidOffer> legal) {
    if (!mighty.ai.PersonalStrategyDefaults.enabled(PRIORITY) || !(standing.action() instanceof BidOffer offer)
        || offer.bid().points() != 16) return Optional.empty();
    return assessDecision(view, standing).filter(Assessment::eligible)
        .map(a -> new BidOffer(a.preemption() ? conversion(a) : SIXTEEN))
        .filter(legal::contains);
  }

  static final Bid SIXTEEN = new Bid(16, Trump.NO_TRUMP);
  private static final Bid FIFTEEN = new Bid(15, Trump.NO_TRUMP);

  private NoTrumpRebidRevised() {}

  public static boolean enabled() { return Boolean.getBoolean(PROPERTY); }

  record Main(Suit suit, int length, int topRun, int exteriorAboveBest,
              int sideWinners, int sideEntries, boolean sideAce, int sideDevelopments) {}

  record Assessment(Main main, boolean mighty, boolean joker, boolean eligible,
                    boolean noTrumpControl, boolean conversion, boolean preemption,
                    boolean continuedCompetition, boolean rivalSupportCandidate) {}

  static Assessment assess(BiddingHand hand, Trump rival) {
    var mains = Arrays.stream(Suit.values()).map(s -> main(hand, s)).toList();
    // An isolated cash card is not a development suit. Keep its actual entry
    // value when selecting a separate plausible (even unformed) main.
    var development = mains.stream().filter(m -> m.length() >= 3).toList();
    var main = (development.isEmpty() ? mains : development).stream().max(Comparator
        .comparingInt((Main m) -> m.topRun() + Math.max(0, m.length() - m.exteriorAboveBest() - 2))
        .thenComparingInt(Main::length).thenComparingInt(Main::topRun)).orElseThrow();
    boolean mighty = hand.hasMighty(Trump.NO_TRUMP);
    boolean joker = hand.hasJoker();
    var suit = Trump.valueOf(main.suit().name());
    var suited = CandidateResources.from(hand, suit);
    var suitedAssessment = SuitBidEvaluator.assess(suited);
    boolean conversion = suited.length() >= 5 && main.exteriorAboveBest() <= 2
        && (suited.hasSideOpening() || suited.mighty() || suited.joker())
        && (suitedAssessment.ceilingPoints() >= 17 || suited.length() >= 6 && suited.has(Rank.ACE)
            && suited.mighty());
    boolean durable = main.length() >= 5 && main.topRun() >= 2
        && (main.sideWinners() > 0 || main.topRun() >= 3 || joker);
    boolean openControls = mighty && joker && (durable || main.sideAce()
        || main.topRun() + main.sideWinners() >= 3 && main.sideEntries() > 0
        || main.topRun() >= 1 && main.sideDevelopments() >= 2
        || main.topRun() >= 2 && main.exteriorAboveBest() == 0
            && main.suit() != Suit.valueOf(rival.name()));
    boolean noTrumpControl = openControls || durable && (mighty || joker)
        || main.topRun() >= 3 && main.sideWinners() >= 2;
    boolean eligible = noTrumpControl || conversion
        || mighty && main.length() >= 5 && main.topRun() >= 1
        || joker && main.length() >= 5 && main.topRun() >= 2;
    // A void devalues the potential trump-friend branch; it does not choose a bid
    // by itself. Pass and 16NT still participate in the same payout comparison.
    var rivalSuit = Suit.valueOf(rival.name());
    boolean continued = noTrumpControl && (main.topRun() + main.sideWinners() >= 4
        || mighty && joker && (durable || main.sideWinners() >= 2));
    boolean preemption = conversion && !continued && hand.ordinaryHolding(rivalSuit, rival).size() == 0;
    var rivalHolding = hand.ordinaryHolding(rivalSuit, Trump.NO_TRUMP);
    boolean supportCandidate = mighty && joker && kingTransfer(hand, rivalSuit, List.of());
    return new Assessment(main, mighty, joker, eligible, noTrumpControl, conversion,
        preemption, continued, supportCandidate);
  }

  private static boolean kingTransfer(BiddingHand hand, Suit suit, List<Card> buried) {
    var holding = hand.ordinaryHolding(suit, Trump.NO_TRUMP);
    var king = new mighty.model.StandardCard(suit, Rank.KING);
    long independentEntries = Arrays.stream(Suit.values()).filter(s -> s != suit)
        .filter(s -> hand.ordinaryTopRunLength(s, Trump.NO_TRUMP) > 0).count();
    return holding.size() >= 3 && holding.contains(Rank.ACE) && !holding.contains(Rank.KING)
        && !buried.contains(king) && independentEntries >= 2
        && holding.ranks().stream().anyMatch(r -> r.value() < Rank.TEN.value());
  }

  /** Public invitation to compare a named friend, never proof of that bidder's holding. */
  public static Optional<mighty.ai.planning.BidderSupportPlan> rivalKingSupport(
      BiddingHand hand, Seat self, List<PublicBid> history, Bid contract, List<Card> buried) {
    if (!enabled() || contract.trump() != Trump.NO_TRUMP || contract.points() < 18
        || contract.points() == Bid.MAX_POINTS || initialAttack(self, history).isEmpty()
        || !hand.hasMighty(Trump.NO_TRUMP) || !hand.hasJoker()) return Optional.empty();
    for (int i = history.size() - 1; i >= 0; i--) {
      var signal = history.get(i);
      if (signal.seat().equals(self) || !(signal.action() instanceof BidOffer offer)
          || offer.bid().points() < 18 || offer.bid().trump() == Trump.NO_TRUMP) continue;
      var suit = Suit.valueOf(offer.bid().trump().name());
      if (kingTransfer(hand, suit, buried)) {
        return Optional.of(new mighty.ai.planning.BidderSupportPlan(signal, suit,
            new mighty.model.StandardCard(suit, Rank.KING)));
      }
    }
    return Optional.empty();
  }

  private static Main main(BiddingHand hand, Suit suit) {
    var nt = Trump.NO_TRUMP;
    var holding = hand.ordinaryHolding(suit, nt);
    int sideWinners = 0, sideEntries = 0, sideDevelopments = 0;
    boolean sideAce = false;
    for (var other : Suit.values()) {
      if (other == suit) continue;
      int run = hand.ordinaryTopRunLength(other, nt);
      sideWinners += run;
      if (run > 0) sideEntries++;
      var side = hand.ordinaryHolding(other, nt);
      sideAce |= side.contains(Rank.ACE);
      if (side.contains(Rank.KING) || (side.contains(Rank.QUEEN) && (side.size() >= 2 || other == Suit.SPADE))) {
        sideDevelopments++;
      }
    }
    int highest = holding.ranks().isEmpty() ? 1 : holding.ranks().get(0).value();
    int highestOrdinary = suit == Suit.SPADE ? Rank.KING.value() : Rank.ACE.value();
    return new Main(suit, holding.size(), hand.ordinaryTopRunLength(suit, nt),
        highestOrdinary - highest, sideWinners, sideEntries, sideAce,
        sideDevelopments);
  }

  // Require this seat's ORIGINAL offer to be 15NT, followed by an opposing
  // suited 16. No reverse attack, no first-bid policy change.
  static Optional<Trump> initialAttack(Seat self, List<PublicBid> history) {
    boolean ownOpened = false;
    for (var item : history) {
      if (!(item.action() instanceof BidOffer offer)) continue;
      if (item.seat().equals(self) && !ownOpened) {
        if (!offer.bid().equals(FIFTEEN)) return Optional.empty();
        ownOpened = true;
      } else if (ownOpened && !item.seat().equals(self) && offer.bid().points() == 16
          && offer.bid().trump() != Trump.NO_TRUMP) {
        return Optional.of(offer.bid().trump());
      }
    }
    return Optional.empty();
  }

  static Optional<Assessment> atDecision(BiddingView view, PublicBid standing) {
    return enabled() ? assessDecision(view, standing) : Optional.empty();
  }

  private static Optional<Assessment> assessDecision(BiddingView view, PublicBid standing) {
    if (view.hand().size() != 10 || standing.seat().equals(view.self())
        || view.bidding().participants().format() != DealFormat.FIVE_PLAYER_OPENING
        || !(standing.action() instanceof BidOffer rival)
        || rival.bid().trump() == Trump.NO_TRUMP || rival.bid().points() < 16
        || rival.bid().points() > 18
        || initialAttack(view.self(), view.bidding().history()).isEmpty()) return Optional.empty();
    if (rival.bid().points() > 16
        && view.bidding().history().stream().noneMatch(entry -> entry.seat().equals(view.self())
            && entry.action() instanceof BidOffer own && own.bid().points() >= 16)) {
      return Optional.empty();
    }
    return Optional.of(assess(BiddingHand.from(view.hand()), rival.bid().trump()));
  }

  static List<BidOffer> offers(Assessment assessment, Bid standing, List<BidOffer> legal,
      List<BidOffer> established) {
    var options = new LinkedHashSet<BidOffer>();
    if (standing.points() == 16) {
      options.addAll(established);
      if (assessment.eligible()) addLegal(options, legal, SIXTEEN);
      if (assessment.preemption()) addLegal(options, legal, conversion(assessment));
    } else if (assessment.continuedCompetition()
        || standing.points() == 18 && assessment.rivalSupportCandidate()) {
      addLegal(options, legal, new Bid(standing.points(), Trump.NO_TRUMP));
    }
    return List.copyOf(options);
  }

  private static void addLegal(LinkedHashSet<BidOffer> options, List<BidOffer> legal, Bid bid) {
    var offer = new BidOffer(bid);
    if (legal.contains(offer)) options.add(offer);
  }

  static Bid conversion(Assessment a) {
    return new Bid(17, Trump.valueOf(a.main().suit().name()));
  }

  public static Optional<Bid> beforeKitty(List<Card> cards, Bid awarded, Bid current, Seat self,
      List<PublicBid> publicHistory, List<PublicBid> relativeHistory) {
    if (!enabled() || cards.size() != 10 || !current.equals(awarded)
        || !NoTrumpRebidPaths.matchesAward(awarded, self, publicHistory)) return Optional.empty();
    var rival = initialAttack(self, publicHistory);
    if (rival.isEmpty()) return Optional.empty();
    var hand = BiddingHand.from(cards);
    var a = assess(hand, rival.orElseThrow());
    var changed = conversion(a);
    if (!a.conversion() || !ContractChangeRules.canChange(awarded, current, changed, GamePhase.BEFORE_KITTY)) {
      return Optional.of(current);
    }
    // Separate pre-kitty comparison. All hands/kitty used are synthetic and joined across arms.
    return Optional.of(BidExpectedScoreEvaluator.bestRebidConversion(hand, awarded,
        List.of(current, changed), relativeHistory));
  }
}
