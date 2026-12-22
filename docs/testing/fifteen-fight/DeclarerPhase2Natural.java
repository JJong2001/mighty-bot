package mighty.ai.bidding;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import mighty.ai.play.RulePlayPolicy;
import mighty.game.GamePhase;
import mighty.game.friend.SpecialFriend;
import mighty.game.round.ChipEvaluation;
import mighty.game.round.RoundState;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;

/** Replay naturally won auctions with the archived preparation fixed. */
public final class DeclarerPhase2Natural {
  public static void main(String[] args) throws Exception {
    var names = List.of(args).subList(1, args.length);
    var policy = new RulePlayPolicy();
    for (var line : Files.readAllLines(Path.of(args[0]))) {
      if (!line.startsWith("PREP\t")) continue;
      var p = O05Natural.read(line);
      var d = O05Natural.deal(p.seed());
      var self = p.award().declarer();
      for (boolean cheap : List.of(false, true)) {
        List<String> original = null;
        for (int arm = 0; arm <= names.size()+1; arm++) {
          var r = RoundState.start(O05Natural.ORDER,p.award(),d.hands(),d.kitty(),p.publicBids());
          if (!r.contract().equals(p.beforeKitty())) r.reviseContract(self,p.beforeKitty());
          r.takeKitty(self);
          for (var b:p.fromDiscard()) r.reviseContract(self,b);
          r.discard(self,p.buried());
          for (var b:p.atFriend()) r.reviseContract(self,b);
          r.chooseFriend(self,p.named());
          if (p.opening().isPresent()) r.planOpeningLeads(self,p.opening().orElseThrow(),p.second(),p.tossMain());
          if (!p.finalBid().equals(r.contract())) throw new IllegalStateException("preparation mismatch");
          var actions = new ArrayList<String>();
          var think = new ArrayList<Long>();
          try (var ledger=ChipEvaluation.bind(O05Natural.TABLE,self);
               var draw=ChipEvaluation.withDraw(d.hands(),d.kitty())) {
            while (r.phase()==GamePhase.PLAY) {
              var v=r.currentView();
              if (SettingProof.canDeclare(v)) {r.declareSetting(v.self()); break;}
              boolean focal = self.equals(v.self());
              for (int i=0;i<names.size();i++) System.setProperty(names.get(i),
                  Boolean.toString(focal && (arm==i+1 || arm==names.size()+1)));
              long start=System.nanoTime();
              var a=cheap?policy.chooseForContractTrial(v):policy.choose(v);
              if(focal)think.add(System.nanoTime()-start);
              actions.add(v.self().index()+":"+a);
              r.play(new PublicPlay(v.self(),a));
            }
            var result=r.result().orElseThrow();
            var cash=ChipEvaluation.projection(result,p.named()==SpecialFriend.NONE,self);
            if(arm==0) original=List.copyOf(actions);
            int diverges=0;
            for(int i=0;i<Math.max(original.size(),actions.size());i++){
              if(i>=original.size() || i>=actions.size() || !original.get(i).equals(actions.get(i))){diverges=i+1;break;}
            }
            System.out.printf("NAT\t%d\t%s\t%d\t%s\t%d\t%d\t%b\t%d\t%d\t%s\t%s%n",
                p.seed(),cheap?"trial":"live",arm,O05Natural.bid(p.finalBid()),self.index(),
                result.teamPoints(),result.succeeded(),cash.immediate(),diverges,think,actions);
          } finally {for(var key:names) System.clearProperty(key);}
        }
      }
    }
  }
}
