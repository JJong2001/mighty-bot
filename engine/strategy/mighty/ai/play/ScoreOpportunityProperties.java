package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import mighty.game.Seat;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.trick.PublicPlay;
import mighty.game.trick.PublicTrick;
import mighty.model.Trump;
import net.jqwik.api.ForAll;
import net.jqwik.api.GenerationMode;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;

class ScoreOpportunityProperties {
  // 전원의 절대 좌석을 함께 옮기면 선출 순서와 각 역할이 볼 수 있는 정보는 같다.
  @Property(generation = GenerationMode.EXHAUSTIVE)
  void rotatingTableAndReorderingHandPreservesCapture(
      @ForAll @IntRange(min = 0, max = 4) int offset, @ForAll boolean reverse) {
    var history = ScoreOpportunityTest.history().stream().map(t -> rotate(t, offset)).toList();
    var position = view(offset, (3 + offset) % 5, Trump.HEART, 16,
        reverse ? "C3 CA" : "CA C3", "", new CardFriend(card("D2")),
        new RevealedFriend(new Seat((4 + offset) % 5)), history, List.of());
    var decision = new RulePlayPolicy().recommend(position);
    assertEquals(card("CA"), decision.action().card(), decision::reason);
  }

  private static PublicTrick rotate(PublicTrick trick, int offset) {
    var plays = trick.cards().stream()
        .map(p -> new PublicPlay(new Seat((p.seat().index() + offset) % 5), p.action()))
        .toArray(PublicPlay[]::new);
    return row(trick.number().value(), Trump.HEART, plays);
  }
}
