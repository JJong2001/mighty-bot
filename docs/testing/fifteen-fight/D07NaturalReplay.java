package mighty.ai.bidding;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import mighty.game.round.ChipEvaluation;
import mighty.ai.play.RulePlayPolicy;
import mighty.game.GamePhase;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.RoundState;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;

/** Reuse awards and preparation previously selected by natural O05 auctions. */
public final class D07NaturalReplay {
  public static void main(String[] args) throws Exception {
    var policy = new RulePlayPolicy();
    for (var line : Files.readAllLines(Path.of(args[0]))) {
      if (!line.startsWith("PREP\t")) continue;
      var p = O05Natural.read(line);
      var d = O05Natural.deal(p.seed());
      List<String> original = List.of();
      for (int mask : D07Cohort.ARMS) {
        D07Cohort.flags(mask, false);
        var r = RoundState.start(O05Natural.ORDER,p.award(),d.hands(),d.kitty(),p.publicBids());
        var dec = p.award().declarer();
        if (!r.contract().equals(p.beforeKitty())) r.reviseContract(dec,p.beforeKitty());
        r.takeKitty(dec);
        for (var b:p.fromDiscard()) r.reviseContract(dec,b);
        r.discard(dec,p.buried());
        for (var b:p.atFriend()) r.reviseContract(dec,b);
        r.chooseFriend(dec,p.named());
        if (p.opening().isPresent()) r.planOpeningLeads(dec,p.opening().orElseThrow(),p.second(),p.tossMain());
        if (!p.finalBid().equals(r.contract())) throw new IllegalStateException("preparation mismatch");
        var actions = new ArrayList<String>();
        int use = 0;
        try (var ledger=ChipEvaluation.bind(O05Natural.TABLE,dec);
             var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())) {
          while(r.phase()==GamePhase.PLAY) {
            var view=r.currentView();
            var a=policy.choose(view);
            if(a.card()==Joker.INSTANCE)use=view.trickNumber().value();
            actions.add(view.self().index()+":"+a);
            r.play(new PublicPlay(view.self(),a));
          }
          var result=r.result().orElseThrow();
          var chips=ChipEvaluation.projection(result,p.named()==SpecialFriend.NONE,dec);
          if(mask==0)original=List.copyOf(actions);
          System.out.printf("NAT\t%d\t%d\t%s\t%b\t%d\t%d\t%d\t%d\t%b%n",
              p.seed(),mask,O05Natural.bid(p.finalBid()),result.succeeded(),result.teamPoints(),
              chips.immediate(),chips.nominal(),use,!original.equals(actions));
        }
      }
    }
  }
}
