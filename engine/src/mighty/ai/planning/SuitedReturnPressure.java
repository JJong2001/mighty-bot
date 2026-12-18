package mighty.ai.planning;

/** Visible lengths give a distribution, not knowledge of an opponent's actual cards. */
public record SuitedReturnPressure(
    int outsideTrump, double friendMayReturn, double threeRoundsGivenReturn, int usualRounds) {

  private static final int FRIEND_UNSEEN_SLOTS = 9; // Named ordinary side K occupies the tenth.
  private static final int ENEMY_SLOTS = 10;
  private static final int UNKNOWN_SLOTS = FRIEND_UNSEEN_SLOTS + 3 * ENEMY_SLOTS;
  private static final SuitedReturnPressure[] TABLE = new SuitedReturnPressure[14];

  static {
    for (int outside = 0; outside < TABLE.length; outside++) TABLE[outside] = distribution(outside);
  }

  public static SuitedReturnPressure forOutside(int outside) {
    if (outside < 0 || outside >= TABLE.length) throw new IllegalArgumentException("Invalid trump count");
    return TABLE[outside];
  }

  public int expectedConcessions(int availableControls) {
    return Math.max(0, usualRounds - availableControls);
  }

  private static SuitedReturnPressure distribution(int outside) {
    long total = choose(UNKNOWN_SLOTS, outside);
    long possibleReturn = 0;
    long[] longestEnemy = new long[ENEMY_SLOTS + 1];
    for (int f = 1; f <= Math.min(FRIEND_UNSEEN_SLOTS, outside); f++) {
      for (int a = 0; a <= Math.min(ENEMY_SLOTS, outside - f); a++) {
        for (int b = 0; b <= Math.min(ENEMY_SLOTS, outside - f - a); b++) {
          int c = outside - f - a - b;
          if (c > ENEMY_SLOTS) continue;
          long weight = choose(FRIEND_UNSEEN_SLOTS, f) * choose(ENEMY_SLOTS, a)
              * choose(ENEMY_SLOTS, b) * choose(ENEMY_SLOTS, c);
          longestEnemy[Math.max(a, Math.max(b, c))] += weight;
          possibleReturn += weight;
        }
      }
    }
    long withinThree = 0;
    long cumulative = 0;
    int usual = 0;
    for (int r = 0; r <= ENEMY_SLOTS; r++) {
      if (r <= 3) withinThree += longestEnemy[r];
    }
    for (int r = 0; r <= ENEMY_SLOTS; r++) {
      cumulative += longestEnemy[r];
      if (2 * cumulative >= possibleReturn) {
        usual = r;
        break;
      }
    }
    return new SuitedReturnPressure(outside, (double) possibleReturn / total,
        possibleReturn == 0 ? 0 : (double) withinThree / possibleReturn, usual);
  }

  private static long choose(int n, int k) {
    if (k < 0 || k > n) return 0;
    k = Math.min(k, n - k);
    long result = 1;
    for (int i = 1; i <= k; i++) result = result * (n - i + 1) / i;
    return result;
  }
}