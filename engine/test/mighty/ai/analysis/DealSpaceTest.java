package mighty.ai.analysis;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import mighty.data.CardParser;
import mighty.model.Card;
import org.junit.jupiter.api.Test;

class DealSpaceTest {
  @Test
  void everyDeckRowMatchesTheMultiplicativeIdentity() {
    for (int n = 0; n <= 53; n++) {
      long expected = 1;
      for (int k = 0; k <= n; k++) {
        assertEquals((double) expected, Combinations.choose(n, k));
        expected = expected * (n - k) / (k + 1);
      }
    }
    assertEquals(0, Combinations.choose(5, 6));
    assertEquals(0, Combinations.choose(5, -1));
  }

  @Test
  void allSmallDomainsAgreeWithEnumerationIncludingBurial() {
    var cards = CardParser.parseList("SK SQ D3 JK");
    // 두 장, 한 장, 미확인 묻기 한 장. 전수 열거한 12개 물리 배분과 비교한다.
    for (int mask = 0; mask < 4096; mask++) {
      Map<Card, Integer> domains = new LinkedHashMap<>();
      for (int i = 0; i < 4; i++) domains.put(cards.get(i), (mask >> (3 * i)) & 7);
      var space = new DealSpace(new int[] {2, 1, 1}, domains);
      int valid = 0;
      int together = 0;
      for (int second = 0; second < 4; second++) {
        for (int buried = 0; buried < 4; buried++) {
          if (second == buried) continue;
          boolean fits = true;
          for (int i = 0; i < 4; i++) {
            int bit = i == second ? 2 : i == buried ? 4 : 1;
            if ((domains.get(cards.get(i)) & bit) == 0) fits = false;
          }
          if (!fits) continue;
          valid++;
          if (second >= 2 && buried >= 2) together++;
        }
      }
      assertEquals(valid, space.count());
      var joint = space.probability(Map.of(cards.get(0), 1, cards.get(1), 1));
      if (valid == 0) {
        assertTrue(joint.isEmpty());
        assertTrue(space.sample(new Random(1)).isEmpty());
      } else {
        assertEquals((double) together / valid, joint.orElseThrow(), 1e-12);
        var deal = space.sample(new Random(mask)).orElseThrow();
        assertEquals(2, Collections.frequency(deal.values(), 0));
        assertEquals(1, Collections.frequency(deal.values(), 1));
        assertEquals(1, Collections.frequency(deal.values(), 2));
        deal.forEach((c, row) -> assertNotEquals(0, domains.get(c) & (1 << row)));
      }
    }
  }
}
