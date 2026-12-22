package mighty.ai.bidding;

import java.util.*;
import mighty.ai.PersonalStrategyDefaults;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.preparation.*;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.model.*;

public final class F02Probe {
  private static final Bid NT = new Bid(16,Trump.NO_TRUMP);
  private static final Seat DECLARER = new Seat(0);
  private static final List<Seat> SEATS = java.util.stream.IntStream.range(0,5).mapToObj(Seat::new).toList();
  private static final PlayOrder ORDER = PlayOrder.from(
      new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  private record Result(Bid bid, FriendSelection friend, List<Card> buried, Card opening,
                        int points, int chips, List<mighty.game.trick.PublicTrick> history) {}
  public static void main(String[] args) {
    var requested = Integer.parseInt(args[0]);
    int count=0;
    for (long seed=116170001; count<requested; seed++) {
      var deck = new ArrayList<>(DeckFactory.create());
      Collections.shuffle(deck,new Random(seed));
      var seen=new ArrayList<Card>(deck.subList(0,10));seen.addAll(deck.subList(50,53));
      // Recruit the observations at risk of a Joker-friend choice without
      // filtering on any policy output or the hidden opposing allocations.
      if (seen.contains(Joker.INSTANCE) || !seen.contains(mighty.game.rule.Rules.mighty(Trump.NO_TRUMP)))
        continue;
      count++;
      var off = replay(deck,false);
      var on = replay(deck,true);
      System.out.printf("FRESH\t%d\t%s\t%s\t%s\t%d\t%s\t%s\t%d\t%s\t%b%n",seed,
          seen,off.friend(),off.opening(),off.chips(),on.friend(),on.opening(),on.chips(),on.bid(),
          !off.equals(on));
    }
  }
  private static Result replay(List<Card> deck, boolean enabled) {
    System.setProperty(PersonalStrategyDefaults.F02, Boolean.toString(enabled));
    var hands=new HashMap<Seat,List<Card>>();
    for(int i=0;i<5;i++)hands.put(SEATS.get(i),List.copyOf(deck.subList(i*10,i*10+10)));
    var kitty=List.copyOf(deck.subList(50,53));
    var balances = new LinkedHashMap<Seat,Integer>();
    SEATS.forEach(s->balances.put(s,40));
    var table = new ChipEvaluation.Table(SEATS,balances,0);
    var round = RoundState.start(ORDER,new BiddingResult(DECLARER,NT),hands,kitty);
    var service = RoundService.strategic();
    var trial = new RoundService(new RuleDiscardPolicy(),new RuleFriendPolicy(),
        new RulePlayPolicy()::chooseForContractTrial);
    try(var ledger = ChipEvaluation.bind(table,DECLARER)) {
      service.advance(round);
      service.advance(round);
      var view=round.friendView(DECLARER);
      service.advance(round);
      while(round.phase()!=GamePhase.FINISHED)
        (round.phase()==GamePhase.PLAY ? trial : service).advance(round);
      var result=round.result().orElseThrow();
      var friend=round.friendSelection().orElseThrow();
      var lead=round.history().get(0).cards().get(0).action().card();
      if(enabled && NoTrumpJokerOpening.requiresWinner(result.contract(),friend)
          && (!(lead instanceof StandardCard s)||!NoTrumpJokerOpening.wins(view.hand(),view.discardedCards(),s)))
        throw new AssertionError("illegal F02 opening "+lead+" "+friend);
      try(var draw = ChipEvaluation.withDraw(hands,kitty)) {
        return new Result(result.contract(),friend,view.discardedCards(),lead,result.teamPoints(),
            ChipEvaluation.projection(result,friend==SpecialFriend.NONE,DECLARER).immediate(),round.history());
      }
    }
  }
}
