package mighty.ai.bidding;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;
import java.util.function.Supplier;
import mighty.application.round.RoundService;
import mighty.game.Seat;
import mighty.game.bidding.BiddingResult;
import mighty.game.deal.DeckFactory;
import mighty.game.observation.DeclarerInfo;
import mighty.game.round.ChipEvaluation;
import mighty.game.round.RoundState;

/** 비교할 정책에는 전달하지 않는 준비 완료 상태의 재생 도구. */
public record PlaySample(String id, int seed, ChipEvaluation.Table table, Supplier<RoundState> start) {
  public static PlaySample auction(int seed) {
    var random = new Random(seed);
    var deck = new ArrayList<>(DeckFactory.create());
    Collections.shuffle(deck, random);
    var initial = ChipSeries.newGame();
    var auction = OpeningPairReplay.auction(deck, new Seat(seed % initial.active().size()),
        initial.balances(), initial.pot(), null, random.nextLong());
    var original = auction.round();
    var actor = original.declarer();
    var award = new BiddingResult(actor, original.contract());
    var service = RoundService.strategic();
    int beforeKitty, beforeDiscard;
    try (var scope = ChipEvaluation.bind(auction.table(), actor)) {
      service.advance(original);
      beforeKitty = original.contractHistory().size();
      service.advance(original);
      beforeDiscard = original.contractHistory().size();
      service.advance(original);
    }
    var opening = original.currentView();
    var info = (DeclarerInfo) opening.privateInfo();
    var bids = original.contractHistory();
    String id = "seed=" + seed + ":miss=" + auction.misses()
        + ":soft=" + auction.soft() + ":hard=" + auction.hard();
    return new PlaySample(id, seed, auction.table(), () -> {
      var copy = RoundState.start(opening.context().playOrder(), award, auction.hands(),
          auction.kitty(), original.publicBids());
      bids.subList(1, beforeKitty).forEach(b -> copy.reviseContract(actor, b));
      copy.takeKitty(actor);
      bids.subList(beforeKitty, beforeDiscard).forEach(b -> copy.reviseContract(actor, b));
      copy.discard(actor, info.discardedCards());
      bids.subList(beforeDiscard, bids.size()).forEach(b -> copy.reviseContract(actor, b));
      copy.chooseFriend(actor, opening.friendSelection());
      info.openingLead().ifPresent(card -> copy.planOpeningLeads(actor, card, info.secondLead()));
      if (!opening.equals(copy.currentView())) throw new IllegalStateException("준비 재생 불일치 " + id);
      return copy;
    });
  }
}
