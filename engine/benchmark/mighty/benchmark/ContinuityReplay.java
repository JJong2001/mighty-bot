package mighty.benchmark;

import java.util.*;
import java.util.stream.*;
import mighty.ai.play.RulePlayPolicy;
import mighty.data.*;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** 17노 초구프의 두 공개 이력을 독립 재생한다. 인자는 실험 비트, 첫 시드, 종료 시드(미포함). */
public final class ContinuityReplay {
  private ContinuityReplay() {}

  public static void main(String[] args) {
    var seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
    var me = seats.get(0);
    int mask = Integer.parseInt(args[0]);
    int first = Integer.parseInt(args[1]);
    int end = Integer.parseInt(args[2]);
    if (mask < 0 || mask > 15 || first < 0 || end <= first) throw new IllegalArgumentException();
    var policy = new RulePlayPolicy(true, new mighty.ai.play.declarer.NoTrumpTrial(
        (mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0, (mask & 8) != 0));
    for (int stage : List.of(2, 5)) {
      for (int seed = first; seed < end; seed++) {
        var random = new Random(seed);
        var hands = new LinkedHashMap<Seat, List<Card>>();
        var initial = stage==2
            ? List.of("S3 S6 SJ SA H8 H9 HQ HK HA JK","S5","S8","SK S7","S9 H5")
            : List.of("S3 S6 SJ SA H8 H9 HQ HK HA JK","S5 S2 H2 H3 H4 HJ","S8 S4 H6 D2","SK S7 H7 D3","S9 H5 H10 D4");
        var kitty = CardParser.parseList("D9 C2 CQ");
        var pool = new ArrayList<Card>();
        for (Suit suit:Suit.values()) for (Rank rank:Rank.values()) pool.add(new StandardCard(suit, rank));
        pool.removeAll(kitty);
        for(var seat:seats) {
          var hand = new ArrayList<>(CardParser.parseList(initial.get(seat.index())));
          hands.put(seat, hand);
          pool.removeAll(hand);
        }
        Collections.shuffle(pool, random);
        // 4번이 2구에 H5를 버렸으므로 그 자리에 남은 스페이드를 배분할 수 없다.
        var last = hands.get(seats.get(4));
        for (var card:pool) if (last.size()<10 && card instanceof StandardCard c && c.suit() != Suit.SPADE) last.add(card);
        pool.removeAll(last);
        for(var hand:hands.values()) while(hand.size()<10) hand.add(pool.remove(0));
        var round = RoundState.start(order, new BiddingResult(me, new Bid(17, Trump.NO_TRUMP)), hands, kitty);
        round.takeKitty(me);
        round.discard(me, kitty);
        round.chooseFriend(me, SpecialFriend.FIRST_TRICK);
        var prefix = "S3 S5 S8 SK S9 S7 H5" + (stage==2 ? "" : " SA S2 S4 HA H2 H6 H7 H10 HK H3 D2 D3 D4");
        for(String code:prefix.split(" ")) round.play(new PublicPlay(round.currentView().self(), ActionConverter.decode(code)));
        var path = new StringJoiner("-");
        long start=System.nanoTime();
        while(round.result().isEmpty()) {
          var v=round.currentView();
          var a=policy.choose(v);
          if (v.self().equals(me)) path.add(a instanceof mighty.game.action.JokerLead j
              ? "JK"+j.declaredSuit() : a.card().toCode());
          round.play(new PublicPlay(v.self(), a));
        }
        long elapsed = System.nanoTime() - start;
        var result = round.result().orElseThrow();
        int net = mighty.game.round.RoundSettlement.nominal(result, false).get(me);
        System.out.println(stage + "," + seed + "," + result.teamPoints() + "," + path
            + "," + elapsed + "," + net);
      }
    }
  }
}
