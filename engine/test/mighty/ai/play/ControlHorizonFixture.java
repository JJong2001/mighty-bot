package mighty.ai.play;

import static mighty.ai.play.PlayTestFixture.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.trick.PublicTrick;
import mighty.model.*;

final class ControlHorizonFixture {
  // 합법적인 여섯 구를 구성합니다. 원본 대국이 아니라 7구 선출 판단을 위한 대표 진행입니다.
  static List<PublicTrick> beforeSeventh() {
    return List.of(
        row(1, Trump.HEART, p(0, "DK"), p(1, "D4"), p(2, "D6"), p(3, "D9"), p(4, "D8")),
        row(2, Trump.HEART, p(0, "H2"), p(1, "HA"), p(2, "H6"), p(3, "JK"), p(4, "C7")),
        row(3, Trump.HEART, p(3, "C3"), p(4, "DJ"), p(0, "H7"), p(1, "C5"), p(2, "CA")),
        row(4, Trump.HEART, p(0, "D3"), p(1, "DA"), p(2, "DQ"), p(3, "D7"), p(4, "S3")),
        row(5, Trump.HEART, p(1, "S7"), p(2, "SK"), p(3, "H4"), p(4, "S8"), p(0, "H9")),
        row(6, Trump.HEART, p(0, "H8"), p(1, "C9"), p(2, "SA"), p(3, "C6"), p(4, "SQ")));
  }

  static View seventh() {
    return view(
        2,
        0,
        Trump.HEART,
        15,
        "D10 D2 C2 C4",
        "",
        SpecialFriend.NONE,
        NoFriend.INSTANCE,
        beforeSeventh(),
        List.of());
  }
}
