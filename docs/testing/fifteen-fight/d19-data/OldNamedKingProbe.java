import java.util.*;
import mighty.ai.evaluation.PreparedRoundEvaluator;
import mighty.application.round.RoundService;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.model.Trump;
public class OldNamedKingProbe {
 public static void main(String[] args){
 var contract=new Bid(16,Trump.SPADE); var d=new Seat(0);
 var auction=List.of(new PublicBid(new Seat(4),new BidOffer(new Bid(15,Trump.HEART))),new PublicBid(d,new BidOffer(contract)),new PublicBid(new Seat(1),BidPass.INSTANCE),new PublicBid(new Seat(2),BidPass.INSTANCE),new PublicBid(new Seat(3),BidPass.INSTANCE),new PublicBid(new Seat(4),BidPass.INSTANCE));
 for(int i=0;i<3;i++){
 var own=CardParser.parseList("S2 S4 S6 S8 SQ D5 DQ DA JK H9");
 var kitty=CardParser.parseList("C3 C4 CJ");
 var outside=DeckFactory.create().stream().filter(c->!own.contains(c)&&!kitty.contains(c)).toList();
 var r=PreparedRoundEvaluator.createRound(own,contract,kitty,outside,auction);r.takeKitty(d);var service=RoundService.strategic();
 service.advance(r);System.out.println("BURIED "+r.friendView(d).discardedCards());service.advance(r);System.out.println("FRIEND "+r.friendSelection());
 service.advance(r);System.out.println("LEAD "+r.currentView().trick().get(0).action().card());
 }
 }
}
