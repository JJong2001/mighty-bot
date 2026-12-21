package mighty.ai.analysis;

public final class Combinations {
  private static final double[][] TABLE = table(53);

  private static double[][] table(int size) {
    double[][] rows = new double[size + 1][];
    for (int n = 0; n <= size; n++) {
      rows[n] = new double[n + 1];
      rows[n][0] = rows[n][n] = 1;
      for (int k = 1; k < n; k++) rows[n][k] = rows[n - 1][k - 1] + rows[n - 1][k];
    }
    return rows;
  }

  private Combinations() {
  }

  public static double choose(int n, int k) {
    if (k < 0 || k > n) {
      return 0;
    }
    if (n < TABLE.length) return TABLE[n][k];
    double result = 1;
    for (int i = 1; i <= Math.min(k, n - k); i++) {
      result = result * (n - i + 1) / i;
    }
    return result;
  }
}
