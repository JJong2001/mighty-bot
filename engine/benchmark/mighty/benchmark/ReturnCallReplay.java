package mighty.benchmark;

import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.play.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.CardFriend;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** 검수 C0과 초구 조커 충돌을 같은 배패로 재생한다. */
public final class ReturnCallReplay {
  static final List<Seat> seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  static final PlayOrder order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), Set.copyOf(seats));
  static final Seat me = seats.get(0);
  static final RulePlayPolicy policy = new RulePlayPolicy();

  record Deal(Map<Seat,List<Card>> hands, List<Card> buried, String target) {
    RoundState start() {
      boolean full = target.equals("SA");
      var bid = full ? new Bid(16, Trump.SPADE) : new Bid(17, Trump.NO_TRUMP);
      var r = RoundState.start(order, new BiddingResult(me, bid), hands, buried);
      r.takeKitty(me);
      r.discard(me, buried);
      if (full) r.reviseContract(me, new Bid(20, Trump.NO_TRUMP));
      r.chooseFriend(me, new CardFriend(CardParser.parse(target)));
      return r;
    }
  }

  static Deal deal(String own, String partner, String target, int seed) {
    var pool = new ArrayList<>(DeckFactory.create());
    var h = new LinkedHashMap<Seat,List<Card>>();
    h.put(me, CardParser.parseList(own));
    var friend = new ArrayList<>(CardParser.parseList(partner));
    pool.removeAll(h.get(me));
    pool.removeAll(friend);
    if (h.get(me).size() != 10 || friend.size() > 10 || pool.size() != 43 - friend.size())
      throw new IllegalArgumentException("중복 또는 장수 오류");
    Collections.shuffle(pool, new Random(seed));
    var buried = List.copyOf(pool.subList(0,3));
    friend.addAll(pool.subList(3, pool.size()-30));
    h.put(seats.get(1),friend);
    for (int i=2; i<5; i++) {
      int start = pool.size() - (5-i)*10;
      h.put(seats.get(i),List.copyOf(pool.subList(start,start+10)));
    }
    return new Deal(h, buried, target);
  }

  static String play(Deal d, int seed, String variant, Map<Integer,String> changes, boolean trace) {
    var r = d.start();
    var line = new StringJoiner("-");
    String recommended = "";
    int call = 0, reveal = 0, i = 0;
    while (r.result().isEmpty()) {
      var v = r.currentView();
      var decision = policy.recommend(v);
      var a = decision.action();
      if (i == 1) recommended = a.card().toCode();
      String code = changes.get(i);
      if (code != null) {
        int expected = switch (i) {
          case 0, 14 -> 0;
          case 1, 10 -> 1;
          default -> throw new IllegalArgumentException("unknown intervention");
        };
        if (v.self().index() != expected) throw new IllegalStateException("수순 변경 " + i);
        a = new PlayFacts(v).legalActions().stream()
            .filter(x -> x.card().toCode().equals(code) && !(x instanceof StandardPlay s && s.call()))
            .findFirst().orElseThrow(() -> new IllegalArgumentException(code+" "+v.hand()));
      }
      if (trace && v.self().index()<2) System.err.println(i+" "+v.self().index()+" "+decision.reason());
      if (a instanceof StandardPlay s && s.call() && call==0) call=v.trickNumber().value();
      if (a.card().toCode().equals(d.target())) reveal=v.trickNumber().value();
      line.add(v.self().index()+a.card().toCode());
      r.play(new PublicPlay(v.self(),a));
      i++;
    }
    if (i != 50 || reveal == 0) throw new IllegalStateException("미완주 또는 미공개");
    var result = r.result().orElseThrow();
    var net = RoundSettlement.nominal(result,false);
    if (trace) System.err.println(d);
    System.out.println(seed+","+variant+","+result.teamPoints()+","+net.get(me)+","+net.get(seats.get(1))
        +","+call+","+reveal+","+line+","+recommended);
    return line.toString();
  }

  static Deal exchange(Deal d, String left, String right) {
    Card a = CardParser.parse(left), b = CardParser.parse(right);
    var h = new LinkedHashMap<Seat,List<Card>>();
    d.hands().forEach((seat,hand) -> h.put(seat,hand.stream()
        .map(c -> c.equals(a) ? b : c.equals(b) ? a : c).toList()));
    return new Deal(h,d.buried().stream().map(c -> c.equals(a) ? b : c.equals(b) ? a : c).toList(),d.target());
  }

  static void samePrefix(String baseline, String candidate, int count) {
    if (!Arrays.equals(Arrays.copyOf(baseline.split("-"), count),
        Arrays.copyOf(candidate.split("-"), count)))
      throw new IllegalStateException("개입 전 공개 수순 불일치");
  }

  public static void main(String[] args) {
    if (args.length > 2 || args.length == 2 && !args[1].equals("strong")
        || args.length > 0 && Integer.parseInt(args[0]) <= 0)
      throw new IllegalArgumentException("[seedCount [strong]]");
    if (args.length == 0) {
      var d = deal("S3 S5 S7 S8 S10 SQ SK JK DA C5", "SA", "SA", 0);
      String base = play(d,0,"base",Map.of(),true);
      for (String a: List.of("C2","D3","D6","D10","DJ","H5","HJ","HQ")) {
        samePrefix(base, play(d,0,a,Map.of(10,a),false),10);
        samePrefix(base, play(exchange(d,"DA","HA"),0,"swap"+a,Map.of(10,a),false),10);
      }
      for (String a: List.of("S5","S7","S8","S10","SQ","SK","DA"))
        samePrefix(base, play(d,0,"save"+a,Map.of(14,a),false),14);
      return;
    }
    for (int seed=0; seed<Integer.parseInt(args[0]); seed++) {
      for (String target:List.of("CA","CK")) {
        String own = args.length == 1 ? "SA HA DK DQ DJ D10 D9 D8 D7 C3" : "SA HA DA DK DQ D10 D9 D8 D7 C3";
        var d = deal(own,
            target+" C4 S4 JK D2 D4 H2 H6 S6 S8", target, seed);
        for (boolean gun: List.of(true,false)) {
          var sample = gun ? d : exchange(d,"C3","C5");
          for (String a:List.of("JK","H2")) {
            play(sample,seed,target+(gun?"gun":"none")+a,Map.of(0,"HA",1,a),false);
          }
        }
      }
    }
  }
}
