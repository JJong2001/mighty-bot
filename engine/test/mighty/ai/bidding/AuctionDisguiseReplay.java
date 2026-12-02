package mighty.ai.bidding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.IntStream;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.GameMode;
import mighty.game.PlayOrder;
import mighty.game.Seat;
import mighty.game.TableLayout;
import mighty.game.bidding.*;
import mighty.game.deal.DealFormat;
import mighty.game.deal.DealParticipants;
import mighty.game.deal.DeckFactory;
import mighty.game.observation.BiddingView;
import mighty.model.Card;
import mighty.model.Trump;

/** 동일 시드에서 패스·진실·위장 경로를 끝까지 실행하는 오프라인 재현입니다. */
public final class AuctionDisguiseReplay {
  static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  static final Seat SELF = SEATS.get(2);
  static final Bid TRUTH = new Bid(16, Trump.HEART);
  static final Bid DISGUISE = new Bid(16, Trump.CLUB);
  static final Bid RIVAL_RAISE = new Bid(17, Trump.DIAMOND);
  static final Bid REBID = new Bid(17, Trump.NO_TRUMP);
  private static final List<Card> OWN = CardParser.parseList("S2 SK HA HK H2 H3 DA DK D2 JK");
  private static final PlayOrder ORDER =
      PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));

  record Deal(Map<Seat, List<Card>> hands, List<Card> kitty) {}

  private static final class Totals {
    int raised;
    int won;
    long settled;

    void add(ContestedSuitAuction.AuctionOutcome outcome) {
      raised += outcome.auction().opponentRaised() ? 1 : 0;
      won += outcome.auction().award().declarer().equals(SELF) ? 1 : 0;
      settled += outcome.settlement();
    }

    void print(String label, int count) {
      System.out.printf(Locale.ROOT, "%s n=%d, raised=%d, won=%d, mean=%+.3f%n",
          label, count, raised, won, (double) settled / count);
    }
  }

  static BiddingView view() {
    var state = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, SEATS), SEATS.get(0))
        .submit(new PublicBid(SEATS.get(0), new BidOffer(new Bid(15, Trump.SPADE))))
        .submit(new PublicBid(SEATS.get(1), new BidOffer(new Bid(15, Trump.NO_TRUMP))));
    return new BiddingView(SELF, OWN, 40, state);
  }

  static List<BidOffer> offers() {
    var view = view();
    var legal = LegalBiddingActions.bidAndPassActions(view.bidding()).stream()
        .filter(BidOffer.class::isInstance).map(BidOffer.class::cast).toList();
    return ContestedSuitAuction.sameHeightDisguiseOffers(BiddingHand.from(OWN), 16, legal);
  }

  static Deal deal(long seed) {
    return deal(seed, OWN);
  }

  static Deal deal(long seed, List<Card> own) {
    var deck = new ArrayList<>(DeckFactory.create());
    deck.removeAll(own);
    Collections.shuffle(deck, new Random(seed));
    var hands = new LinkedHashMap<Seat, List<Card>>();
    int offset = 0;
    for (var seat : SEATS) {
      if (seat.equals(SELF)) {
        hands.put(seat, List.copyOf(own));
      } else {
        hands.put(seat, List.copyOf(deck.subList(offset, offset + 10)));
        offset += 10;
      }
    }
    return new Deal(Map.copyOf(hands), List.copyOf(deck.subList(40, 43)));
  }

  static Function<BiddingView, BiddingAction> scripted(boolean rebid) {
    return view -> {
      if (view.self().equals(SEATS.get(3))) return new BidOffer(RIVAL_RAISE);
      if (view.self().equals(SELF) && rebid) return new BidOffer(REBID);
      return BidPass.INSTANCE;
    };
  }

  private static ContestedSuitAuction.AuctionOutcome play(
      BiddingAction action, Deal deal, Function<BiddingView, BiddingAction> reaction) {
    return ContestedSuitAuction.playAward(view(), action, ORDER, deal.hands(), deal.kitty(),
        RoundService.strategic(), reaction);
  }

  public static void main(String[] args) {
    if (args.length > 0 && args[0].equals("fixed")) {
      var deal = deal(1);
      var cases = List.<Function<BiddingView, BiddingAction>>of(
          view -> BidPass.INSTANCE, scripted(false), scripted(true));
      for (var policy : cases) {
        print("fixed", play(new BidOffer(TRUTH), deal, policy));
      }
      return;
    }
    long start = args.length > 0 ? Long.parseLong(args[0]) : 1;
    int samples = args.length > 1 ? Integer.parseInt(args[1]) : 8;
    if (!offers().containsAll(List.of(new BidOffer(TRUTH), new BidOffer(DISGUISE)))) {
      throw new IllegalStateException("대표 손패의 진실·거짓 후보가 달라졌습니다.");
    }
    if (samples < 2) throw new IllegalArgumentException("두 배분 이상이 필요합니다.");
    Totals pass = new Totals();
    Totals truth = new Totals();
    Totals disguise = new Totals();
    double delta = 0;
    double squaredDelta = 0;
    for (long seed = start; seed < start + samples; seed++) {
      var deal = deal(seed);
      var reaction = AuctionContinuation.lightPolicy();
      var passRound = play(BidPass.INSTANCE, deal, reaction);
      print(seed + " pass", passRound);
      var truthRound = play(new BidOffer(TRUTH), deal, reaction);
      print(seed + " truth", truthRound);
      var disguiseRound = play(new BidOffer(DISGUISE), deal, reaction);
      print(seed + " disguise", disguiseRound);
      pass.add(passRound);
      truth.add(truthRound);
      disguise.add(disguiseRound);
      double difference = (double) disguiseRound.settlement() - truthRound.settlement();
      delta += difference;
      squaredDelta += difference * difference;
    }
    pass.print("pass", samples);
    truth.print("truth", samples);
    disguise.print("disguise", samples);
    double mean = delta / samples;
    double se = Math.sqrt(Math.max(0, squaredDelta - delta * mean) / (samples * (samples - 1.0)));
    System.out.printf(Locale.ROOT, "paired disguise minus truth: n=%d, mean=%+.3f, SE=%.3f%n",
        samples, mean, se);
  }

  private static void print(String label, ContestedSuitAuction.AuctionOutcome result) {
    var auction = result.auction();
    System.out.printf(Locale.ROOT, "%s\t%d\t%b\t%d\t%s\t%s\t%s%n",
        label, result.settlement(), auction.opponentRaised(), auction.award().declarer().index(),
        auction.award().contract(), result.contractHistory(), auction.bidding().history());
  }
}
