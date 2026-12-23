package mighty.benchmark;

import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.play.*;
import mighty.ai.play.declarer.NoTrumpTrial;
import mighty.game.*;
import mighty.game.action.Action;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** 합성 배패에서 같은 공개 진행의 한 수만 바꾼다. 인자는 실험, 시작 시드, 종료 시드, 선택적 policy. */
public final class SupportReplay {
  private static final List<Seat> SEATS = IntStream.range(0, 5).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER =
      PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, SEATS), Set.copyOf(SEATS));
  private static final RulePlayPolicy BASE = new RulePlayPolicy();

  private static RoundState round(int seed) {
    var deck = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck, new Random(seed));
    var hands = new LinkedHashMap<Seat, List<Card>>();
    for (int i = 0; i < 5; i++) hands.put(SEATS.get(i), deck.subList(i * 10, i * 10 + 10));
    var kitty = deck.subList(50, 53);
    var me = SEATS.get(0);
    var trump = seed % 2 == 0 ? Trump.NO_TRUMP : Trump.values()[(seed / 2) % 4];
    var r = RoundState.start(ORDER, new BiddingResult(me, new Bid(16, trump)), hands, kitty);
    r.takeKitty(me);
    r.discard(me, kitty);
    r.chooseFriend(me, SpecialFriend.FIRST_TRICK);
    return r;
  }

  private static int net(int seed, List<PublicPlay> prefix, Seat who, Action action) {
    var r = round(seed);
    prefix.forEach(r::play);
    r.play(new PublicPlay(who, action));
    while (r.result().isEmpty()) {
      var v = r.currentView();
      r.play(new PublicPlay(v.self(), BASE.choose(v)));
    }
    return RoundSettlement.nominal(r.result().orElseThrow(), false).get(who);
  }

  public static void main(String[] args) {
    var trial = SupportTrial.valueOf(args[0]);
    var policy = new RulePlayPolicy(true, NoTrumpTrial.OFF, Set.of(trial));
    int changed = 0, gain = 0, loss = 0, sum = 0;
    for (int seed = Integer.parseInt(args[1]); seed < Integer.parseInt(args[2]); seed++) {
      var r = round(seed);
      var prefix = new ArrayList<PublicPlay>();
      var random = new Random(seed + 100000L);
      for (int i = 0; i <= 44; i++) {
        var v = r.currentView();
        var legal = new PlayFacts(v).legalActions();
        boolean inspect = (trial == SupportTrial.C30 ? i == 44 : i < 40) && legal.size() > 1;
        Action original = inspect || args.length > 3 ? BASE.choose(v)
            : legal.get(random.nextInt(legal.size()));
        if (inspect) {
          var next = policy.recommend(v);
          if (!original.equals(next.action())) {
            if (!next.reason().contains(trial.name())) throw new AssertionError(next);
            int old = net(seed, prefix, v.self(), original);
            int updated = net(seed, prefix, v.self(), next.action());
            changed++;
            if (updated > old) gain++;
            if (updated < old) loss++;
            sum += updated - old;
            System.out.println(seed + "," + i + "," + v.role() + "," + original.card().toCode()
                + "," + next.action().card().toCode() + "," + old + "," + updated);
            break;
          }
        }
        var play = new PublicPlay(v.self(), original);
        r.play(play);
        prefix.add(play);
      }
    }
    System.out.printf("%s changed=%d gain=%d loss=%d net=%d%n", trial, changed, gain, loss, sum);
  }
}
