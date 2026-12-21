package mighty.ai.bidding;

import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.preparation.RuleDiscardPolicy;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.play.opposition.OppositionSuitSharing;
import mighty.game.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.game.rule.*;
import mighty.model.*;

public class O04Replay extends D05 {
  static final RulePlayPolicy PLAY = new RulePlayPolicy();
  static final String FLAG = OppositionSuitSharing.EXPERIMENT;
  record Route(Bid initial, Bid end, List<Card> mud, Card friend, List<String> prefix, boolean signal) {}
  record Outcome(int points, List<Integer> chips, boolean made, String[] actions, long nanos) {}

  static BiddingState award(Bid bid) {
    if (bid.equals(AWARD)) return auction();
    var s = BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING,SEATS),ME)
        .submit(new PublicBid(ME,new BidOffer(bid)));
    for (int j=1;j<5 && s.result().isEmpty();j++) s=s.submit(new PublicBid(SEATS.get(j),BidPass.INSTANCE));
    return s;
  }

  static Outcome replay(Map<Seat,List<Card>> hands,List<Card> kitty,Route route,int mode,boolean cheap,
                        boolean print, String name) {
    var a=award(route.initial());
    var round=RoundState.start(ORDER,(BiddingResult)a.result().orElseThrow(),hands,kitty,a.history());
    round.takeKitty(ME);
    if(route.signal()) round.reviseContract(ME,C20);
    if(!route.end().equals(route.initial())) round.reviseContract(ME,route.end());
    round.discard(ME,route.mud()); round.chooseFriend(ME,new CardFriend(route.friend()));
    int friend=holder(hands,route.friend().toCode());
    if(friend<1) throw new IllegalStateException("friend missing");
    int firstOpp=IntStream.range(1,5).filter(i->i!=friend).findFirst().orElseThrow();
    int ix=0; long nanos=0; String[] actions=new String[50];
    int taken=0;
    while(round.phase()==GamePhase.PLAY) {
      var v=round.currentView();
      boolean opp=v.self().index()!=0&&v.self().index()!=friend;
      boolean on=opp&&(mode==1||mode==2&&v.self().index()==firstOpp);
      System.setProperty(FLAG,Boolean.toString(on));
      var begin=System.nanoTime();
      if (v.self().equals(ME) && v.trick().isEmpty() && v.context().history().size()==taken
          && taken<route.prefix().size()) {
        round.play(new PublicPlay(v.self(),p(route.prefix().get(taken++))));
      } else {
        if(cheap&&opp) round.play(new PublicPlay(v.self(),PLAY.chooseForContractTrial(v)));
        else LIVE.advance(round);
      }
      if(opp) nanos+=System.nanoTime()-begin;
      var last=round.currentTrick().isEmpty()
          ? round.history().get(round.history().size()-1).cards().get(4)
          : round.currentTrick().get(round.currentTrick().size()-1);
      actions[ix++]=last.seat().index()+":"+last.action();
    }
    var result=round.result().orElseThrow();
    var chips=new ArrayList<Integer>();
    try(var ledger=ChipEvaluation.bind(LEDGER,ME)) {
      for(var s:SEATS) chips.add(ChipEvaluation.projection(result,false,s).immediate());
    }
    if(print) {
      System.out.printf("DEAL\t%s\t%d\t%s\t%s%n", name,mode,hands,kitty);
      for (var t:round.history()) System.out.printf("TR\t%s\t%d\t%d\t%d\t%s%n",name,mode,t.number().value(),t.winner().index(), t.cards());
    }
    return new Outcome(result.teamPoints(),chips,result.succeeded(),actions,nanos);
  }

  static void pair(Map<Seat,List<Card>> hands,List<Card> kitty,Route plan,String cohort,int row,
                   String name,boolean cheap, boolean print){
    var baseline=replay(hands,kitty,plan,0,cheap,print,name);
    for(int mode=0;mode<3;mode++) {
      var result=mode==0?baseline:replay(hands,kitty,plan,mode,cheap,print,name);
      int first=0;String delta="-";
      for (int i=0;i<50;i++) if(!Objects.equals(result.actions()[i],baseline.actions()[i])){
        first=i+1; delta=baseline.actions()[i]+" -> "+result.actions()[i];break;
      }
      System.out.printf("O04\t%s\t%d\t%s\t%d\t%d\t%d\t%b\t%s\t%d\t%s\t%d\t%s%n",
          cohort,row,name,plan.end().points(),mode,result.points(),result.made(),
          result.chips(),first,delta,result.nanos(),holder(hands,plan.friend().toCode()));
    }
  }

  public static void main(String[] args){
    String cohort=args[0];int n=Integer.parseInt(args[1]);
    int skip=args.length>2?Integer.parseInt(args[2]):0;
    boolean cheap=cohort.equals("cheap");
    String trace=args.length>3?args[3]:"";
    var rng=new Random(40160531);
    var d=new ArrayList<>(DeckFactory.create());Collections.shuffle(d,new Random(17501482));
    var own=List.copyOf(d.subList(0,10));var kitty=List.copyOf(d.subList(50,53));
    var unseen=new ArrayList<>(DeckFactory.create());unseen.removeAll(own);unseen.removeAll(kitty);
    var base=new LinkedHashMap<Seat,List<Card>>();base.put(ME,own);
    for(int i=0;i<n+skip;i++) {
      if(cohort.equals("natural")) {
        int selected=i%5+16;
        Bid b=new Bid(selected,Trump.NO_TRUMP);
        List<Card> pre;
        do { Collections.shuffle(d,new Random(40170997+rng.nextLong()));
          pre=List.copyOf(d.subList(0,13));
        } while(pre.stream().filter(c->c.equals(card("SA"))||c==Joker.INSTANCE
            ||c instanceof StandardCard a&&a.rank()==Rank.ACE).count()<4);
        if(i<skip) continue;
        var local=new LinkedHashMap<Seat,List<Card>>();
        local.put(ME,List.copyOf(d.subList(0,10)));
        for(int j=1;j<5;j++) local.put(SEATS.get(j),List.copyOf(d.subList(13+(j-1)*10,13+j*10)));
        var localKitty=List.copyOf(d.subList(10,13));
        var a=award(b);
        var round=RoundState.start(ORDER,(BiddingResult)a.result().orElseThrow(),local,localKitty,a.history());round.takeKitty(ME);
        // Fast ordinary preparation, fixed across paired arms; no hidden information enters it.
        var mud=new RuleDiscardPolicy().choose(round.discardView(ME));
        var first13=pre;
        var legalFriend=List.of("CA","HA","DA","CK","HQ","SK","DQ").stream().map(D05::card)
            .filter(c->!first13.contains(c)).findFirst().orElseThrow();
        pair(local,localKitty,new Route(b,b,mud,legalFriend,List.of(),false),cohort,i,"natural",false,false);
        continue;
      }
      do {
        if(!cohort.equals("exact")) Collections.shuffle(unseen,rng);
        for(int j=1;j<5;j++)base.put(SEATS.get(j),List.copyOf(cohort.equals("exact")
            ? d.subList(j*10,j*10+10):unseen.subList((j-1)*10,j*10)));
      } while(!cohort.equals("exact")&&!cases.stream().allMatch(cs->
          new FirstBidPolicy(BiddingHand.from(morph(base,cs).get(RIVAL))).genuine(THREAT)));
      if(i<skip)continue;
      for(var cs:List.of("1","2","3","4","5")){
        var hands=morph(base,cs);
        String low=hands.get(ME).contains(card("C4"))?"C4":"C8";
        pair(hands,kitty,new Route(AWARD,N20,MUD,card("CA"),List.of("DA",low),true),
            cohort,i,cs+"-CA",cheap,cohort.equals("exact")||trace.equals(cs+"-CA"));
        if(cs.equals("2")&&!cheap) {
          pair(hands,kitty,new Route(AWARD,N20,MUD,card("HA"),List.of("DA","HK"),true),
              cohort,i,cs+"-HA-K",false,cohort.equals("exact"));
          pair(hands,kitty,new Route(AWARD,N20,List.of(card("D8"),card("HK"),card("SJ")),
              card("HA"),List.of("H4"),true),cohort,i,cs+"-HA-4",false,cohort.equals("exact"));
          if(hands.get(SEATS.get(1)).contains(card("C6")) && hands.get(SEATS.get(3)).contains(card("SK"))
              && hands.get(SEATS.get(3)).contains(card("HA")) && hands.get(SEATS.get(4)).contains(card("CA"))) {
            System.out.printf("FIXTURE\t%d\t%s\t%s%n",i,hands,kitty);
            pair(hands,kitty,new Route(AWARD,N20,MUD,card("CA"),List.of("DA",low),true),cohort,i,"2-FIXTURE",false,true);
          }
        }
      }
    }
    System.clearProperty(FLAG);
  }
}
