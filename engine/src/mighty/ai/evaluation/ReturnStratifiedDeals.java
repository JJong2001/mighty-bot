package mighty.ai.evaluation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Random;
import mighty.ai.preparation.PreparationPlan;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.rule.Rules;
import mighty.model.Card;
import mighty.model.StandardCard;

/** Matched random deals stratified on the proposed return card and its holder's suit length. */
public final class ReturnStratifiedDeals {
  private static final int SEATS = 4;
  private static final int HAND = 10;
  private static final int BINS = 8;
  private final Random random;
  private final StandardCard anchor;
  private final List<Card> sameSuit;
  private final List<Card> other;
  private final int[][] stratum = new int[SEATS][BINS];
  private final int[][] seatOrder = new int[BINS][SEATS];
  private int index;

  public static Optional<ReturnStratifiedDeals> create(
      List<Card> seen13, PreparationPlan alternate, long seed) {
    if (seen13.size() != 13 || new HashSet<>(seen13).size() != 13
        || !(alternate.friend() instanceof CardFriend called)
        || !(called.card() instanceof StandardCard anchor)
        || anchor.equals(Rules.mighty(alternate.contract().trump()))
        || seen13.contains(anchor)
        || !(alternate.openingLead().filter(c -> c.suit() == anchor.suit()).isPresent()
            || alternate.secondLead().filter(c -> c.suit() == anchor.suit()).isPresent()))
      return Optional.empty();
    var unseen = DeckFactory.create().stream().filter(c -> !seen13.contains(c)).toList();
    if (unseen.size() != SEATS * HAND || !unseen.contains(anchor)) return Optional.empty();
    return Optional.of(new ReturnStratifiedDeals(unseen, anchor, seed));
  }

  private ReturnStratifiedDeals(List<Card> unseen, StandardCard anchor, long seed) {
    this.anchor = anchor;
    random = new Random(seed);
    sameSuit = unseen.stream().filter(c -> !c.equals(anchor))
        .filter(c -> c instanceof StandardCard s && s.suit() == anchor.suit()).toList();
    other = unseen.stream().filter(c -> !c.equals(anchor) && !sameSuit.contains(c)).toList();
    for (int seat = 0; seat < SEATS; seat++) {
      var quartiles = shuffledIndices(BINS / 2);
      for (int q = 0; q < quartiles.size(); q++) {
        int half = random.nextInt(2);
        stratum[seat][q] = quartiles.get(q) * 2 + half;
        stratum[seat][q + BINS / 2] = quartiles.get(q) * 2 + (1 - half);
      }
    }
    for (int round = 0; round < BINS; round++) {
      var seats = shuffledIndices(SEATS);
      for (int i = 0; i < SEATS; i++) seatOrder[round][i] = seats.get(i);
    }
  }

  /** First 16 samples cover four quartiles per seat; all 32 cover all eight bins per seat. */
  public List<Card> next() {
    if (index >= SEATS * BINS) throw new NoSuchElementException();
    int round = index / SEATS;
    int seat = seatOrder[round][index % SEATS];
    index++;
    double quantile = (stratum[seat][round] + random.nextDouble()) / BINS;
    int same = additionalSuitCount(sameSuit.size(), other.size(), quantile);
    var suited = new ArrayList<>(sameSuit);
    var rest = new ArrayList<>(other);
    Collections.shuffle(suited, random);
    Collections.shuffle(rest, random);
    var holder = new ArrayList<Card>(HAND);
    holder.add(anchor);
    holder.addAll(suited.subList(0, same));
    holder.addAll(rest.subList(0, HAND - 1 - same));
    Collections.shuffle(holder, random);
    var remaining = new ArrayList<Card>(SEATS * HAND);
    remaining.addAll(suited.subList(same, suited.size()));
    remaining.addAll(rest.subList(HAND - 1 - same, rest.size()));
    Collections.shuffle(remaining, random);
    remaining.addAll(seat * HAND, holder);
    return List.copyOf(remaining);
  }

  private List<Integer> shuffledIndices(int count) {
    var values = new ArrayList<Integer>(count);
    for (int i = 0; i < count; i++) values.add(i);
    Collections.shuffle(values, random);
    return values;
  }

  /** Nine partners for the already-fixed anchor, from thirty-nine unassigned cards. */
  static int additionalSuitCount(int successes, int others, double quantile) {
    int samples = HAND - 1;
    int first = Math.max(0, samples - others);
    int last = Math.min(samples, successes);
    double remaining = quantile * combinations(successes + others, samples);
    for (int k = first; k < last; k++) {
      remaining -= combinations(successes, k) * combinations(others, samples - k);
      if (remaining < 0) return k;
    }
    return last;
  }

  private static double combinations(int n, int k) {
    double result = 1;
    for (int i = 1; i <= k; i++) result *= (double) (n - i + 1) / i;
    return result;
  }
}
