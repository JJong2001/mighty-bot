package mighty.ai.bidding;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import mighty.game.GamePhase;
import mighty.game.bidding.Bid;
import mighty.game.bidding.ContractChangeRules;
import mighty.model.Trump;

/** 같은 손패 구간 표를 자기 입찰과 상대 공개 입찰의 해석에 사용합니다. */
public final class EarlyAuctionPlan {

  private static final int PERCENT = 100;

  enum Band {
    BELOW_FIFTEEN, SUIT_15, NO_TRUMP_15, SUIT_16, NO_TRUMP_16, SUIT_17, HIGH_NO_TRUMP
  }

  private record Offer(Bid bid, int weight) {}

  record HandPlan(Band band, BidAssessment main, Optional<Trump> disguise) {
    boolean applies() {
      return band != Band.HIGH_NO_TRUMP;
    }

    Optional<Bid> select(Bid standing, int roll) {
      for (var offer : offers(standing)) {
        if (roll < offer.weight()) {
          return Optional.of(offer.bid());
        }
        roll -= offer.weight();
      }
      return Optional.empty();
    }

    double likelihood(Bid standing, Bid observed) {
      return offers(standing).stream()
          .filter(offer -> offer.bid().equals(observed))
          .mapToInt(Offer::weight).sum() / (double) PERCENT;
    }

    private List<Offer> offers(Bid standing) {
      if (!applies()) {
        return List.of();
      }
      if (standing == null || standing.points() < 15) {
        return mixed(15, switch (band) {
          case NO_TRUMP_15, SUIT_16 -> 50;
          case NO_TRUMP_16, SUIT_17 -> 60;
          default -> 0;
        });
      }
      if (standing.points() == 15) {
        if (standing.trump() != Trump.NO_TRUMP) {
          return between(Band.NO_TRUMP_15, Band.SUIT_17) ? noTrump(15) : List.of();
        }
        return switch (band) {
          case SUIT_16 -> mixed(16, 0);
          case NO_TRUMP_16 -> mixed(16, 25);
          case SUIT_17 -> mixed(16, 20);
          default -> List.of();
        };
      }
      if (standing.points() == 16 && standing.trump() != Trump.NO_TRUMP) {
        return between(Band.NO_TRUMP_16, Band.SUIT_17) ? noTrump(16) : List.of();
      }
      return standing.points() == 16 && band == Band.SUIT_17 ? mixed(17, 0) : List.of();
    }

    private boolean between(Band first, Band last) {
      return band.ordinal() >= first.ordinal() && band.ordinal() <= last.ordinal();
    }

    private List<Offer> mixed(int points, int hiddenWeight) {
      boolean suited = main.canCompete() && main.ceilingPoints() >= points;
      boolean noTrump = band == Band.NO_TRUMP_16
          || (points == 15 && band == Band.NO_TRUMP_15);
      if (!suited && !noTrump) {
        return List.of();
      }
      Bid genuine = new Bid(points, suited ? main.trump() : Trump.NO_TRUMP);
      if (hiddenWeight == 0 || disguise.isEmpty()) {
        return List.of(new Offer(genuine, PERCENT));
      }
      return List.of(
          new Offer(genuine, PERCENT - hiddenWeight),
          new Offer(new Bid(points, disguise.orElseThrow()), hiddenWeight));
    }

    private List<Offer> noTrump(int points) {
      return List.of(new Offer(new Bid(points, Trump.NO_TRUMP), PERCENT));
    }

    Optional<Bid> restoration(Bid awarded) {
      if (!applies()) {
        return Optional.empty();
      }
      Bid target;
      if (awarded.trump() == Trump.NO_TRUMP) {
        if (!(awarded.points() == 15 && band == Band.SUIT_16
            || awarded.points() == 16 && band == Band.SUIT_17)) {
          return Optional.empty();
        }
        target = new Bid(awarded.points() + 1, main.trump());
      } else {
        int points = awarded.points();
        if ((points != 15 && points != 16)
            || disguise.filter(awarded.trump()::equals).isEmpty()
            || likelihood(points == 15 ? null : new Bid(15, Trump.NO_TRUMP), awarded) == 0) {
          return Optional.empty();
        }
        // 실제 문양 인상이 막힌 닷노·엿노 후보는 같은 숫자의 노기루로 복원합니다.
        target = main.ceilingPoints() > points
            ? new Bid(points + 1, main.trump())
            : new Bid(band == Band.NO_TRUMP_16 ? 16 : points, Trump.NO_TRUMP);
      }
      return ContractChangeRules.canChange(awarded, awarded, target, GamePhase.BEFORE_KITTY)
          ? Optional.of(target) : Optional.empty();
    }
  }

  static HandPlan assess(BiddingHand hand) {
    var suits = Arrays.stream(Trump.values()).filter(t -> t != Trump.NO_TRUMP)
        .map(t -> SuitBidEvaluator.assess(CandidateResources.from(hand, t))).toList();
    var main = suits.stream().max(Comparator.comparingInt(BidAssessment::ceilingPoints)
        .thenComparingInt(BidAssessment::preference)).orElseThrow();
    var noTrump = NoTrumpBidEvaluator.assess(CandidateResources.from(hand, Trump.NO_TRUMP), List.of());
    int nt = noTrump.canCompete() ? noTrump.ceilingPoints() : 0;
    int suited = main.canCompete() ? main.ceilingPoints() : 0;
    var disguise = suits.stream()
        .filter(suit -> !suit.canCompete() || suit.ceilingPoints() < 15)
        .map(BidAssessment::trump)
        .min(Comparator.comparingInt(hand::trumpCount));
    return new HandPlan(band(suited, nt), main, disguise);
  }

  private static Band band(int suited, int noTrump) {
    if (noTrump >= 17) return Band.HIGH_NO_TRUMP;
    if (suited >= 17) return Band.SUIT_17;
    if (noTrump >= 16) return Band.NO_TRUMP_16;
    if (suited >= 16) return Band.SUIT_16;
    if (noTrump >= 15) return Band.NO_TRUMP_15;
    return suited >= 15 ? Band.SUIT_15 : Band.BELOW_FIFTEEN;
  }

  public static Optional<Bid> beforeKitty(BiddingHand hand, Bid awarded, Bid current) {
    if (awarded.equals(current) && awarded.points() == Bid.MAX_POINTS
        && awarded.trump() != Trump.NO_TRUMP) {
      return new FirstBidPolicy(hand).fullOpening()
          .filter(offer -> offer.bid().equals(awarded))
          .map(offer -> new Bid(Bid.MAX_POINTS, Trump.NO_TRUMP));
    }
    if (!awarded.equals(current) || awarded.points() < 15 || awarded.points() > 16) {
      return Optional.empty();
    }
    if (awarded.trump() != Trump.NO_TRUMP) {
      var assessment = SuitBidEvaluator.assess(CandidateResources.from(hand, awarded.trump()));
      if (assessment.canCompete() && assessment.ceilingPoints() >= awarded.points()) {
        return Optional.empty();
      }
      return assess(hand).restoration(awarded)
          .or(() -> new FirstBidPolicy(hand).restoreDisguise(awarded));
    }
    return assess(hand).restoration(awarded);
  }
}
