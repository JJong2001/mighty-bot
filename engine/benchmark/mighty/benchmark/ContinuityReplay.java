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
    if (mask < 0 || mask > 31 || first < 0 || end <= first) throw new IllegalArgumentException();
    var policy = new RulePlayPolicy(true, new mighty.ai.play.declarer.NoTrumpTrial(
        (mask & 1) != 0, (mask & 2) != 0, (mask & 4) != 0, (mask & 8) != 0, (mask & 16) != 0));
    var cases = args.length > 3 && args[3].equals("timing") ? timing() : args.length > 3 && args[3].equals("variants")
        ? variants() : List.of(new Case("2", 2, BASE, KITTY), new Case("5", 5, BASE, KITTY));
    boolean audit = args.length > 3 && args[3].equals("audit");
    if (audit && mask != 0) throw new IllegalArgumentException("audit requires baseline mask 0");
    boolean holdout = audit && args.length > 4 && args[4].equals("holdout");
    if (audit) cases = Stream.of(cases, variants(), timing()).flatMap(List::stream).toList();
    if (holdout) cases = cases.stream().filter(c -> Set.of("beforeGunBuried", "short",
        "safe", "sixHearts", "diamonds", "liveGun", "twoWater", "revealed").contains(c.id())).toList();
    for (var example : cases) {
      int stage = example.stage();
      for (int seed = first; seed < end; seed++) {
        var random = new Random(seed);
        var initial = switch (stage) {
          case 2 -> List.of(example.hand(), "S5", "S8", "SK S7", "S9 H5");
          case 3 -> List.of(example.hand(), "S5 S2", "S8 S4", "SK S7", "S9 H5");
          case 4 -> List.of(example.hand(), "S5 S2 H2 H3 H4 H6", "S8 S4 H7 D2",
              "SK S7 H8 D3", "S9 H5 H9 D4");
          case 5 -> List.of(example.hand(), "S5 S2 H2 H3 H4 HJ", "S8 S4 H6 D2",
              "SK S7 H7 D3", "S9 H5 H10 D4");
          default -> throw new IllegalArgumentException();
        };
        var kitty = CardParser.parseList(example.kitty());
        var hands = new LinkedHashMap<Seat, List<Card>>();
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
        if (!pool.isEmpty() || hands.values().stream().anyMatch(h -> h.size() != 10)) throw new IllegalStateException(example.id());
        var round = RoundState.start(order, new BiddingResult(me, new Bid(17, Trump.NO_TRUMP)), hands, kitty);
        round.takeKitty(me);
        round.discard(me, kitty);
        round.chooseFriend(me, SpecialFriend.FIRST_TRICK);
        var prefix = "S3 S5 S8 SK S9 S7 H5" + (stage == 2 ? "" : " SA S2 S4")
            + (stage == 4 ? " HA H2 H7 H8 H9 HK H3 D2 D3 D4" : "")
            + (stage == 5 ? " HA H2 H6 H7 H10 HK H3 D2 D3 D4" : "");
        for(String code:prefix.split(" ")) round.play(new PublicPlay(round.currentView().self(), ActionConverter.decode(code)));
        if (audit) {
          var cache = new HashMap<List<mighty.game.action.Action>, mighty.game.action.Action>();
          var chips = new HashMap<Seat,Integer>();
          seats.forEach(seat -> chips.put(seat,40));
          for (int bits = 0; bits <= 31; bits++) {
            if (holdout && (bits & ~24) != 0) continue;
            if (Integer.bitCount(bits)>2 && bits!=31) continue;
            var p = new RulePlayPolicy(true, new mighty.ai.play.declarer.NoTrumpTrial(
                (bits&1)!=0,(bits&2)!=0,(bits&4)!=0,(bits&8)!=0,(bits&16)!=0));
            var game = RoundState.start(order, new BiddingResult(me, new Bid(17, Trump.NO_TRUMP)), hands, kitty);
            game.takeKitty(me);
            game.discard(me,kitty);
            game.chooseFriend(me,SpecialFriend.FIRST_TRICK);
            for(String code:prefix.split(" ")) game.play(new PublicPlay(game.currentView().self(), ActionConverter.decode(code)));
            var played = new ArrayList<mighty.game.action.Action>();
            var leads = new StringJoiner("-");
            while (game.result().isEmpty()) {
              var v = game.currentView();
              // Only declarer logic uses these switches. Reuse other seats only on identical prefixes.
              var a = v.self().equals(me) ? p.choose(v)
                  : cache.computeIfAbsent(List.copyOf(played), ignored -> policy.choose(v));
              if (v.self().equals(me)) leads.add(a instanceof mighty.game.action.JokerLead j
                  ? "JK"+j.declaredSuit() : a.card().toCode()+(a instanceof mighty.game.action.StandardPlay st && st.call() ? "!" : ""));
              played.add(a);
              game.play(new PublicPlay(v.self(),a));
            }
            var res=game.result().orElseThrow();
            int actual=mighty.game.round.RoundSettlement.settle(res,false,chips,0,new Random(seed)).net(me);
            System.out.println(example.id()+","+seed+","+bits+","+res.teamPoints()+","+actual+","+leads);
          }
          continue;
        }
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
        System.out.println(example.id() + "," + seed + "," + result.teamPoints() + "," + path
            + "," + elapsed + "," + net);
      }
    }
  }

  private record Case(String id, int stage, String hand, String kitty) {}
  private static final String BASE = "S3 S6 SJ SA H8 H9 HQ HK HA JK";
  private static final String KITTY = "D9 C2 CQ";

  private static List<Case> variants() {
    return List.of(
        new Case("short", 2, "S3 S6 SJ SA H9 HQ HK HA D8 JK", KITTY),
        new Case("diamond", 2, "S3 S6 SJ SA D6 D8 DQ DK DA JK", KITTY),
        new Case("club", 2, "S3 S6 SJ SA C6 C8 CQ CK CA JK", "D9 C2 DQ"),
        new Case("twoTops", 2, "S3 S6 SJ SA H4 H8 H9 HK HA JK", KITTY),
        new Case("sixLong", 2, "S3 S6 SA H4 H8 H9 HQ HK HA JK", KITTY),
        new Case("weak", 2, "S3 S6 SJ SA H4 H6 H8 H9 HQ JK", KITTY),
        new Case("before", 3, BASE, KITTY),
        new Case("beforeGunBuried", 3, BASE, "D9 C3 CQ"),
        new Case("afterGunBuried", 5, BASE, "D9 C3 CQ"),
        new Case("afterConnected", 5, "S3 S10 SJ SA H8 H9 HQ HK HA JK", KITTY),
        new Case("afterQueen", 5, "S3 S6 SQ SA H8 H9 HQ HK HA JK", KITTY));
  }

  private static List<Case> timing() {
    var hand = "S3 SA H10 HJ HQ HK HA CA D5 JK";
    return List.of(
        new Case("safe", 3, hand, "D9 C3 CQ"),
        new Case("liveGun", 3, hand, KITTY),
        new Case("revealed", 4, hand, "D9 C3 CQ"),
        new Case("twoWater", 3, "S3 SA H10 HJ HQ HK HA C4 D5 JK", "D9 C3 CQ"),
        new Case("sixHearts", 3, "S3 SA H9 H10 HJ HQ HK HA D5 JK", "D9 C3 CQ"),
        new Case("diamonds", 3, "S3 SA D9 D10 DJ DQ DK DA H4 JK", "D8 C3 CQ"));
  }
}
