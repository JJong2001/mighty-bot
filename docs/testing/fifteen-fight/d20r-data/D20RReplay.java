package mighty.ai.play;
import java.util.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.round.*;
import mighty.game.rule.Rules;
import mighty.game.trick.*;
import mighty.model.*;

public class D20RReplay {
  static final List<Phase1Replay.Form> NEW=List.of(
    new Phase1Replay.Form("N1","CA CK CQ CT C9 C8 C6 HQ H7 JK",Suit.CLUB,Trump.NO_TRUMP,17,false,false),
    new Phase1Replay.Form("N2","DA DK DQ DJ D9 D7 D5 CJ C4 JK",Suit.DIAMOND,Trump.NO_TRUMP,17,false,false),
    new Phase1Replay.Form("N3","SK SQ SJ ST S9 S7 S3 HK H6 JK",Suit.SPADE,Trump.NO_TRUMP,17,false,false),
    new Phase1Replay.Form("N4","HA HK HQ HJ H7 H4 H3 DK D2 JK",Suit.HEART,Trump.NO_TRUMP,17,false,false),
    new Phase1Replay.Form("N5","DA DK DQ DJ D9 D8 D7 C8 C4 JK",Suit.DIAMOND,Trump.NO_TRUMP,17,false,false),
    new Phase1Replay.Form("N6","HA HQ HJ HT H9 H8 H7 CK C2 JK",Suit.HEART,Trump.NO_TRUMP,17,false,false));
  static final Seat ME=Phase1Replay.ME;
  static final String R=NoTrumpMainControlMightyCall.OPTION;
  static void flags(String arm){
    Phase1Replay.flags(switch(arm){case "B"->7;case "C","TOPS"->5;default->0;});
    System.setProperty(R,""+(arm.equals("C")||arm.equals("D")||arm.equals("TOPS")));
  }
  // Research-only diagnostic: public master ranks but external lower cards remain.
  // Not an adopted production policy and continuation is still autonomous.
  static Optional<Action> relaxed(View v,Phase1Replay.Form f,boolean called){
    if(called||v.role()!=Role.DECLARER||!v.trick().isEmpty()||v.context().history().isEmpty()
        ||!v.hand().contains(Joker.INSTANCE)||v.hand().size()<4||f.solo()||f.points()>17)return Optional.empty();
    var facts=new PlayFacts(v);
    if(v.context().history().stream().anyMatch(t->!t.leader().equals(ME)||!t.winner().equals(ME)
        ||Rules.conditionsFor(f.trump(),t.number(),t.cards().get(0).action()).leadSuit()!=f.main()))return Optional.empty();
    var main=v.hand().stream().filter(c->c instanceof StandardCard x&&x.suit()==f.main()).toList();
    var outside=facts.cards().outsideCards(f.main()).stream().filter(c->!c.equals(Rules.mighty(f.trump()))).toList();
    if(main.isEmpty()||outside.isEmpty()||main.stream().anyMatch(c->!facts.isSuitTop(c)))return Optional.empty();
    var sides=v.hand().stream().filter(c->c instanceof StandardCard x&&x.suit()!=f.main()).toList();
    if(sides.size()!=2||sides.stream().noneMatch(c->c.points()==0))return Optional.empty();
    return facts.legalActions().stream().filter(a->a instanceof StandardPlay s&&!s.call()
        &&s.card().suit()!=f.main()&&s.card().points()>0&&!facts.isSuitTop(s.card())).findFirst();
  }
  static void replay(String cohort,Phase1Replay.Form f,String arm,boolean live,
      Map<Seat,List<Card>> hands,List<Card> kitty,long seed){
    flags(arm);
    var friend=f.solo()?SpecialFriend.NONE:new CardFriend(Rules.mighty(f.trump()));
    var contract=new Bid(f.points(),f.trump());var award=!f.solo()&&f.trump()==Trump.NO_TRUMP&&f.points()==17?new Bid(15,Trump.DIAMOND):contract;
    try(var l=ChipEvaluation.bind(Phase1Replay.TABLE,ME);var d=ChipEvaluation.withDraw(hands,kitty)){
      var auction=new ArrayList<PublicBid>();auction.add(new PublicBid(ME,new BidOffer(award)));
      for(int s=1;s<5;s++)auction.add(new PublicBid(Phase1Replay.SEATS.get(s),BidPass.INSTANCE));
      var r=RoundState.start(Phase1Replay.ORDER,new BiddingResult(ME,award),hands,kitty,auction);
      r.takeKitty(ME);if(!award.equals(contract))r.reviseContract(ME,contract);r.discard(ME,kitty);r.chooseFriend(ME,friend);
      var policy=new RulePlayPolicy();int call=0,mainAtCall=-1,outAtCall=-1,deplete=-1,opp=0,relaxedOffer=0,forced=0;
      boolean jokerAtCall=false,gunAtCall=false;String callCard="-";long dn=0,fn=0;int dc=0,fc=0;
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();var offer=relaxed(v,f,call>0);
        if(offer.isPresent()&&relaxedOffer==0)relaxedOffer=v.trickNumber().value();
        var start=System.nanoTime();Action a;
        if(arm.equals("TOPS")&&offer.isPresent()){a=offer.get();forced++;}else a=live?policy.choose(v):policy.chooseForContractTrial(v);
        long ns=System.nanoTime()-start;
        if(v.role()==Role.DECLARER){dc++;dn+=ns;}else if(v.role()==Role.FRIEND){fc++;fn+=ns;}
        if(v.role()==Role.DECLARER&&v.trick().isEmpty()&&!f.solo()&&call==0){
          var facts=new PlayFacts(v);int out=(int)facts.cards().outsideCards(f.main()).stream().filter(c->!c.equals(Rules.mighty(f.trump()))).count();
          int main=(int)v.hand().stream().filter(c->c instanceof StandardCard x&&x.suit()==f.main()).count();
          if(out==0&&main>=1&&v.hand().contains(Joker.INSTANCE)&&opp==0)opp=v.trickNumber().value();
          if(a instanceof StandardPlay s&&s.card().suit()!=f.main()&&!s.card().equals(Rules.mighty(f.trump()))){
            call=v.trickNumber().value();callCard=a.card().toCode();mainAtCall=main;outAtCall=out;
            jokerAtCall=v.hand().contains(Joker.INSTANCE);gunAtCall=facts.cards().outsideCards().contains(Rules.gun(f.trump()));
          }
        }
        r.play(new PublicPlay(v.self(),a));
      }
      var result=r.result().orElseThrow();
      var mighty=Rules.mighty(f.trump());
      var outside=new HashSet<Card>(DeckFactory.create());outside.removeAll(hands.get(ME));outside.removeAll(kitty);
      outside.removeIf(c->!(c instanceof StandardCard x)||x.suit()!=f.main()||c.equals(mighty));
      if(outside.isEmpty())deplete=0;
      int callMighty=0,jAttempt=0,jWin=0,jBlocked=0,extra=0;boolean priorFriendEntry=false,beforeRecovery=true,water=false;int waterTrick=0;
      var low=hands.get(ME).stream().filter(c->c instanceof StandardCard x&&x.suit()!=f.main()&&c.points()==0&&!c.equals(mighty))
          .min(Comparator.comparingInt(c->((StandardCard)c).rank().value()));
      for(var t:r.history()){
        int number=t.number().value();for(var p:t.cards())outside.remove(p.action().card());
        if(outside.isEmpty()&&deplete==-1)deplete=number;
        boolean government=t.winner().equals(ME)||result.friend().filter(s->s.equals(t.winner())).isPresent();
        var played=t.cards().stream().filter(p->p.seat().equals(ME)).findFirst().orElseThrow();
        if(low.filter(c->c.equals(played.action().card())).isPresent()){water=government;waterTrick=number;}
        if(number==call && result.friend().filter(s->s.equals(t.winner())).isPresent()
            &&t.cards().stream().anyMatch(p->p.seat().equals(t.winner())&&p.action().card().equals(mighty))){
          callMighty=1;priorFriendEntry=true;
        }
        if(number>call&&call>0){
          if(priorFriendEntry&&beforeRecovery&&result.friend().filter(s->s.equals(t.winner())).isPresent())extra++;
          if(t.winner().equals(ME))beforeRecovery=false;
          if(played.action().card()==Joker.INSTANCE&&!t.leader().equals(ME)){
            jAttempt++;if(t.winner().equals(ME))jWin++;
            if(Rules.conditionsFor(f.trump(),t.number(),t.cards().get(0).action()).jokerCalled())jBlocked++;
          }
        }
      }
      int chip=ChipEvaluation.projection(result,f.solo(),ME).immediate();
      int fcChip=result.friend().map(s->ChipEvaluation.projection(result,f.solo(),s).immediate()).orElse(0);
      System.out.printf("R\t%s\t%s\t%d\t%s\t%s\t%d\t%d\t%d\t%b\t%b\t%d\t%d\t%s\t%d\t%d\t%b\t%b\t%d\t%d\t%d\t%d\t%d\t%d\t%b\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%s%n",
          cohort,f.tag(),seed,live?"live":"trial",arm,chip,fcChip,result.teamPoints(),result.succeeded(),result.teamPoints()<=contract.points()-10,
          deplete,call,callCard,mainAtCall,outAtCall,jokerAtCall,gunAtCall,opp,callMighty,jAttempt,jWin,jBlocked,extra,water,waterTrick,relaxedOffer,forced,dc,dn,fc,fn,hands,kitty,r.history());
    }
  }
  public static void main(String[] args){
    int n=Integer.parseInt(args[0]); boolean live=args[1].equals("live");String cohort=args[2];int offset=args.length>3?Integer.parseInt(args[3]):0;
    var arms=args.length>4?List.of(args[4].split(",")):List.of("A","B","C","D","TOPS");
    var forms=new ArrayList<>(Phase1Replay.FORMS);forms.addAll(NEW);
    for(int k=0;k<forms.size();k++){
      var f=forms.get(k);if(cohort.equals("new")?k<Phase1Replay.FORMS.size():k>=Phase1Replay.FORMS.size()||f.representative()!=cohort.equals("rep"))continue;
      var own=CardParser.parseList(f.hand());if(own.size()!=10||new HashSet<>(own).size()!=10)throw new IllegalStateException(f.toString());
      for(int i=offset;i<n+offset;i++){
        long seed=23180000L+k*10000+i;var available=new ArrayList<>(DeckFactory.create().stream().filter(c->!own.contains(c)&&!c.equals(Rules.mighty(f.trump()))).toList());
        Collections.shuffle(available,new Random(seed));var kitty=available.stream().filter(c->c instanceof StandardCard s&&s.points()==0&&s.suit()!=f.main()).limit(3).toList();
        var pool=new ArrayList<>(DeckFactory.create().stream().filter(c->!own.contains(c)&&!kitty.contains(c)).toList());Collections.shuffle(pool,new Random(seed+481));
        var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,own);for(int s=1;s<5;s++)hands.put(Phase1Replay.SEATS.get(s),List.copyOf(pool.subList((s-1)*10,s*10)));
        for(String arm:arms)replay(cohort,f,arm,live,hands,kitty,seed);
      }
    }
  }
}