package mighty.ai.play;

import java.util.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.DeckFactory;
import mighty.game.friend.*;
import mighty.game.round.*;
import mighty.game.trick.PublicPlay;
import mighty.data.CardParser;
import mighty.model.*;

/** Matched late-play study. Script only a legal common prefix, never hidden information in policy. */
public class D18RPrefixReplay {
  static final Seat SELF = new Seat(0);
  static final List<Seat> SEATS = List.of(SELF,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  static final PlayOrder ORDER = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final ChipEvaluation.Table TABLE = new ChipEvaluation.Table(SEATS,Map.of(SELF,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  static final RulePlayPolicy POLICY = new RulePlayPolicy();
  static final String FLAG=EarlyLossTiming.EXTENDED_OPTION;
  static RoundState start(Bid contract, Map<Seat,List<Card>> hands, List<Card> kitty, FriendSelection friend) {
    var r=RoundState.start(ORDER,new BiddingResult(SELF,contract),hands,kitty,
        List.of(new PublicBid(SELF,new BidOffer(contract))));
    r.takeKitty(SELF); r.discard(SELF,kitty); r.chooseFriend(SELF,friend); return r;
  }
  static Action choose(RoundState r, boolean enabled, boolean live) {
    System.setProperty(FLAG,Boolean.toString(enabled && r.currentView().self().equals(SELF)));
    return live ? POLICY.choose(r.currentView()) : POLICY.chooseForContractTrial(r.currentView());
  }
  static void play(RoundState r, Action a) { r.play(new PublicPlay(r.currentView().self(),a)); }
  static Action named(RoundState r,String code) {
    var c=CardParser.parse(code);
    return new PlayFacts(r.currentView()).legalActions().stream().filter(a->a.card().equals(c))
        .filter(a->!(a instanceof StandardPlay p)||!p.call())
        .findFirst().orElseThrow();
  }
  static void finish(RoundState r, boolean flag, boolean live) {
    int n=0; while(r.phase()==GamePhase.PLAY) {play(r,choose(r,flag,live)); if(++n>50)throw new IllegalStateException();}
  }
  static int chips(RoundState r) {return ChipEvaluation.projection(r.result().orElseThrow(),false,SELF).immediate();}
  public static void main(String[] args) {
    int n=Integer.parseInt(args[0]); boolean live=args.length>1&&args[1].equals("live");
    for (int type=0;type<2;type++) {
      boolean nt=type%2==1; boolean scripted=type<2;
      var contract=new Bid(nt?16:15,nt?Trump.NO_TRUMP:Trump.CLUB);
      var own=CardParser.parseList(nt?"SA JK HA HK HQ CA CK CQ CJ D2":"SA JK HA CA CK CQ CJ C10 C9 D2");
      var kitty=CardParser.parseList(nt?"C3 D3 D4":"S3 D3 D4");
      var friend=new CardFriend(CardParser.parse(args.length>2?args[2]:"DA"));
      var pool=DeckFactory.create().stream().filter(c->!own.contains(c)&&!kitty.contains(c)).toList();
      var prefix=nt?List.of("HA","HK","HQ","CA"):List.of("HA","SA","JK","CA");
      int completed=0, changed=0, skipped=0, winsA=0,winsB=0; long sumA=0,sumB=0, nanosA=0,nanosB=0; int calls=0;
      for(int i=0;i<n;i++) {
        if(Thread.currentThread().isInterrupted())return;
        long seed=231950000L+type*100000+i;
        var deck=new ArrayList<>(pool);Collections.shuffle(deck,new Random(seed));
        var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(SELF,own);
        for(int s=1;s<5;s++) hands.put(SEATS.get(s),List.copyOf(deck.subList((s-1)*10,s*10)));
        try(var l=ChipEvaluation.bind(TABLE,SELF);var d=ChipEvaluation.withDraw(hands,kitty)) {
          var a=start(contract,hands,kitty,friend);var b=start(contract,hands,kitty,friend);
          if(scripted) {
            boolean ok=true;
            for(String code:prefix) {
              if(a.phase()!=GamePhase.PLAY || !a.currentView().self().equals(SELF) || !a.currentView().trick().isEmpty()) {ok=false;break;}
              Action opening;
              if(code.equals("JK")) opening=new JokerLead(Suit.CLUB); else opening=named(a,code);
              play(a,opening);play(b,opening);
              while(a.phase()==GamePhase.PLAY&&!a.currentView().trick().isEmpty()) {var act=choose(a,false,live);play(a,act);play(b,act);}
            }
            if(!ok||a.phase()!=GamePhase.PLAY||!a.currentView().self().equals(SELF)){skipped++;continue;}
          }
          if(a.phase()!=GamePhase.PLAY) {skipped++;continue;}
          boolean diff=false;
          while(a.phase()==GamePhase.PLAY) {
            long started=System.nanoTime(); var off=choose(a,false,live); nanosA+=System.nanoTime()-started; started=System.nanoTime(); var on=choose(b,true,live); nanosB+=System.nanoTime()-started;calls++;
            if(!off.equals(on)) {
              diff=true; changed++;
              System.out.printf("DIFF\t%d\t%d\t%s\t%s\t%s\t%s\t%s%n",type,seed,a.currentView().hand(),off,on,hands,a.history());
              play(a,off);play(b,on);break;
            }
            play(a,off);play(b,on);
          }
          if(diff){finish(a,false,live);finish(b,true,live);}
          var ra=a.result().orElseThrow();var rb=b.result().orElseThrow();
          completed++;sumA+=chips(a);sumB+=chips(b);winsA+=ra.succeeded()?1:0;winsB+=rb.succeeded()?1:0;
          System.out.printf("RESULT\t%d\t%d\t%b\t%d\t%d\t%d\t%d\t%b\t%b%n",type,seed,diff,chips(a),chips(b),ra.teamPoints(),rb.teamPoints(),ra.succeeded(),rb.succeeded());
          if(diff)System.out.println("FULL\t"+type+"\t"+seed+"\t"+hands+"\t"+kitty+"\t"+a.history()+"\t"+b.history());
        } catch(RuntimeException e){System.out.printf("ERROR\t%d\t%d\t%s%n",type,seed,e);throw e;}
      }
      System.out.printf("SUMMARY\t%d\tcompleted=%d\tchanged=%d\tskipped=%d\tchips=%d/%d\twins=%d/%d\tmeanUs=%d/%d%n",type,completed,changed,skipped,sumA,sumB,winsA,winsB,nanosA/Math.max(1,calls)/1000,nanosB/Math.max(1,calls)/1000);
    }
  }
}
