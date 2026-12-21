package mighty.ai.bidding;

import java.net.*;
import java.nio.file.*;
import java.util.*;
import mighty.ai.AiPolicies;
import mighty.ai.play.PlayPolicy;
import mighty.application.round.RoundService;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.friend.SpecialFriend;
import mighty.game.observation.DeclarerInfo;
import mighty.game.round.*;
import mighty.game.setting.SettingProof;
import mighty.game.trick.PublicPlay;
import mighty.model.*;
import static mighty.ai.bidding.FifteenFightRoundReplay.*;

// Offline only: classload the actual archived strategy while sharing observation/rules types.
public class FifteenFightRoles {
  static final class Legacy extends URLClassLoader {
    Legacy(Path jar) throws Exception {
      super(new URL[]{jar.toUri().toURL()}, FifteenFightRoles.class.getClassLoader());
    }
    @Override protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
      if (!(name.startsWith("mighty.ai.") || name.startsWith("mighty.application."))
          || name.equals(PlayPolicy.class.getName())) return super.loadClass(name, resolve);
      synchronized (getClassLoadingLock(name)) {
        var c = findLoadedClass(name);
        if (c == null) c = findClass(name);
        if (resolve) resolveClass(c);
        return c;
      }
    }
  }

  static final int DECLARER = 1, FRIEND = 2, OPPOSITION = 4;
  public static void main(String[] args) throws Exception {
    int begin=Integer.parseInt(args[1]), end=Integer.parseInt(args[2]);
    var rng=new Random(710036L);
     try(var legacy=new Legacy(Path.of(args[0]))) {
      var oldType=legacy.loadClass("mighty.ai.play.RulePlayPolicy");
      System.out.println("board\tarm\tnew-role-mask\tchips\tpoints\tfinal\tfriend\tunknown-turns\tnew-turns");
      for(int i=0;i<end;i++) {
        var pool=new ArrayList<>(mighty.game.deal.DeckFactory.create());
        pool.removeAll(HAND); pool.removeAll(EXACT_KITTY);
        do {Collections.shuffle(pool,rng);}
        while(!new FirstBidPolicy(BiddingHand.from(pool.subList(0,10))).genuine(THREAT));
        if(i<begin) continue;
        var hands=new LinkedHashMap<Seat,List<Card>>();
        hands.put(SELF,HAND);
        for(int j=1;j<5;j++) hands.put(SEATS.get(j),List.copyOf(pool.subList((j-1)*10,j*10)));
        for(var bid:AWARDS.subList(1,3)) {
          var a=BiddingState.start(TABLE,SELF)
            .submit(new PublicBid(SELF,new BidOffer(FIRST)))
            .submit(new PublicBid(RIVAL,new BidOffer(THREAT)));
          for(int k=2;k<5;k++) a=a.submit(new PublicBid(SEATS.get(k),BidPass.INSTANCE));
          a=a.submit(new PublicBid(SELF,new BidOffer(bid))).submit(new PublicBid(RIVAL,BidPass.INSTANCE));
          var award=(BiddingResult)a.result().orElseThrow();
          try(var scope=ChipEvaluation.bind(LEDGER,SELF)) {
            var initial=RoundState.start(ORDER,award,hands,EXACT_KITTY,a.history());
            var prep=RoundService.strategic();
            prep.advance(initial);
            Bid before=initial.contract();
            int beforeCount=initial.contractHistory().size();
            while(initial.phase()!=GamePhase.PLAY) prep.advance(initial);
            var info=(DeclarerInfo)initial.currentView().privateInfo();
            var selection=initial.friendSelection().orElseThrow();
            var history=initial.contractHistory();
            // Added decisions are isolated by observation role; unknown-role seats
            // keep the legacy policy except in the explicit all-current control.
            for(int mask:new int[]{0,1,2,3,4,7}) {
              var replay=RoundState.start(ORDER,award,hands,EXACT_KITTY,a.history());
              if(!before.equals(bid)) replay.reviseContract(SELF,before);
              replay.takeKitty(SELF);
              replay.discard(SELF,info.discardedCards());
              for(var target:history.subList(beforeCount,history.size())) replay.reviseContract(SELF,target);
              replay.chooseFriend(SELF,selection);
              if(info.openingLead().isPresent()) replay.planOpeningLeads(SELF,info.openingLead().orElseThrow(),
                  info.secondLead(),info.lateTossMain());
              var old=(PlayPolicy)oldType.getConstructor().newInstance();
              var now=(PlayPolicy)AiPolicies.current().play();
              int unknown=0, current=0;
              while(replay.phase()==GamePhase.PLAY) {
                var view=replay.currentView();
                if(SettingProof.canDeclare(view)){replay.declareSetting(view.self());continue;}
                int bit=switch(view.role()){case DECLARER->DECLARER;case FRIEND->FRIEND;
                  case OPPOSITION->OPPOSITION;case UNDETERMINED->0;};
                if(bit==0) unknown++;
                boolean useNew=mask==7 || (mask&bit)!=0;
                if(useNew) current++;
                replay.play(new PublicPlay(view.self(),(useNew?now:old).choose(view)));
              }
              var outcome=replay.result().orElseThrow();
              var settle=ChipEvaluation.projection(outcome,selection==SpecialFriend.NONE,SELF);
              System.out.printf("%d\t%s\t%d\t%d\t%d\t%s\t%d\t%d\t%d%n",i,bid,mask,
                settle.immediate(),outcome.teamPoints(),outcome.contract(),outcome.friend().map(Seat::index).orElse(-1),
                unknown,current);
            }
          }
        }
      }
    }
  }
}
