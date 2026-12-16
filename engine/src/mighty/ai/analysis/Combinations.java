package mighty.ai.analysis;

public final class Combinations {

  private Combinations() {
  }

  public static double choose(int n, int k) {
    if (k < 0 || k > n) {
      return 0;
    }
    double result = 1;
    for (int i = 1; i <= Math.min(k, n - k); i++) {
      result = result * (n - i + 1) / i;
    }
    return result;
  }
}
