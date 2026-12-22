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
import mighty.game.trick.PublicPlay;
import mighty.model.*;

/** Fixed contract / kitty, matched full legal replay, no actual private opponent hand passed to policy. */
public class Phase1Replay {
  static final Seat ME=new Seat(0);
  static final List<Seat> SEATS=List.of(ME,new Seat(1),new Seat(2),new Seat(3),new Seat(4));
  static final PlayOrder ORDER=PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER,SEATS),Set.copyOf(SEATS));
  static final ChipEvaluation.Table TABLE=new ChipEvaluation.Table(SEATS,Map.of(ME,40,SEATS.get(1),40,SEATS.get(2),40,SEATS.get(3),40,SEATS.get(4),40),0);
  static final String[] FLAGS={"mighty.experimental.declarerEarlyLossTimingExtended","mighty.experimental.noTrumpMainFirstMightyCall","mighty.experimental.mightyFriendLateWinnerManagement"};
  record Form(String tag,String hand,Suit main,Trump trump,int points,boolean solo,boolean representative){}
  static final List<Form> FORMS=List.of(
    new Form("D18-exact","SA D2 HA CA CK CQ CJ C10 C9 JK",Suit.CLUB,Trump.NO_TRUMP,16,true,true),
    new Form("A","DA DK DQ D9 D7 D5 D2 C5 C3 JK",Suit.DIAMOND,Trump.NO_TRUMP,17,false,true),
    new Form("B","DA DK DQ DJ D10 D8 D4 C5 C3 JK",Suit.DIAMOND,Trump.NO_TRUMP,17,false,true),
    new Form("C","DA DK DQ D8 D6 D4 D3 C10 C9 JK",Suit.DIAMOND,Trump.NO_TRUMP,17,false,true),
    new Form("D","DA DK DQ D9 D7 D5 D2 CK C3 JK",Suit.DIAMOND,Trump.NO_TRUMP,17,false,true),
    new Form("E1","SA H2 DA CA CK CQ CJ C8 C7 JK",Suit.CLUB,Trump.NO_TRUMP,16,true,false),
    new Form("E2","SA C4 HA DA DK DQ DJ D10 D6 JK",Suit.DIAMOND,Trump.NO_TRUMP,17,true,false),
    new Form("E3","SA D3 HA CA CK CQ CJ C8 C7 JK",Suit.CLUB,Trump.CLUB,15,true,false),
    new Form("E4","HA HK HQ H9 H7 H4 H3 D10 D5 JK",Suit.HEART,Trump.NO_TRUMP,17,false,false),
    new Form("E5","CA CK CQ CJ C8 C6 C4 HK H3 JK",Suit.CLUB,Trump.NO_TRUMP,17,false,false),
    new Form("E6","DA DK DJ D10 D9 D7 D2 H9 H6 JK",Suit.DIAMOND,Trump.NO_TRUMP,17,false,false),
    new Form("E7","HA HQ HJ H10 H9 H8 H7 D9 D8 JK",Suit.HEART,Trump.NO_TRUMP,17,false,false),
    new Form("E8","DA DK DQ DJ D10 D9 D8 C5 C4 JK",Suit.DIAMOND,Trump.NO_TRUMP,18,false,false));
  record Arm(String tag,int mask,int force){}
  static final List<Arm> AUTO=List.of(new Arm("base",0,0),new Arm("d18r",1,0),new Arm("d20",2,0),new Arm("f11",4,0),new Arm("d20f11",6,0),new Arm("all",7,0));
  static List<Arm> arms(Form f){var a=new ArrayList<>(AUTO); if(f.representative){
    if(f.solo)a.add(new Arm("forcedEarlyLoss",0,1));
    else {a.add(new Arm("forcedSide",0,1));a.add(new Arm("forcedMid",0,2));a.add(new Arm("forcedMain",0,3));}}
    return a;}
  static void flags(int mask){for(int i=0;i<FLAGS.length;i++) System.setProperty(FLAGS[i],Boolean.toString((mask&(1<<i))!=0));}
  static String cards(List<Card> cards){return String.join(" ",cards.stream().map(Card::toCode).toList());}
  static Action force(View v,Form f,int route,int mains,boolean called){
    if(route==0||called||v.role()!=Role.DECLARER||!v.trick().isEmpty())return null;
    var facts=new PlayFacts(v);var legal=facts.legalActions();
    var sides=legal.stream().filter(a->a instanceof StandardPlay s&&!s.call()&&s.card().suit()!=f.main&&!s.card().equals(Rules.mighty(f.trump))).filter(a->!f.solo||a.card().points()==0)
      .sorted(Comparator.<Action>comparingInt(a->a.card().points()).reversed().thenComparingInt(a->((StandardCard)a.card()).rank().value())).toList();
    var main=legal.stream().filter(a->a instanceof StandardPlay s&&!s.call()&&s.card().suit()==f.main).sorted(Comparator.comparingInt(a->-((StandardCard)a.card()).rank().value())).toList();
    if(f.solo) return v.context().history().isEmpty()&&!sides.isEmpty()?sides.get(0):null;
    if(route==1||route==2&&mains>=2||main.isEmpty()||v.hand().size()<=2) return sides.isEmpty()?null:sides.get(0);
    if(!main.isEmpty()){
      var top=(StandardCard)main.get(0).card();
      boolean blocked=facts.cards().outsideCards(f.main).stream().anyMatch(c->!c.equals(Rules.mighty(f.trump))&&c.rank().value()>top.rank().value());
      if(blocked){var joker=legal.stream().filter(a->a instanceof JokerLead j&&j.declaredSuit()==f.main).findFirst();if(joker.isPresent())return joker.get();}
      return main.get(0);
    }return null;
  }
  static void replay(Form f, int i, Arm arm, boolean live, Map<Seat,List<Card>> hands,List<Card> kitty,long seed){
    flags(arm.mask);
    var friend=f.solo?SpecialFriend.NONE:new CardFriend(Rules.mighty(f.trump));
    var contract=new Bid(f.points,f.trump);var award=!f.solo&&f.trump==Trump.NO_TRUMP&&f.points==17?new Bid(15,Trump.DIAMOND):contract;
    try(var l=ChipEvaluation.bind(TABLE,ME);var d=ChipEvaluation.withDraw(hands,kitty)){
      var auction=new ArrayList<PublicBid>();auction.add(new PublicBid(ME,new BidOffer(award)));for(int s=1;s<5;s++)auction.add(new PublicBid(SEATS.get(s),BidPass.INSTANCE));
      var r=RoundState.start(ORDER,new BiddingResult(ME,award),hands,kitty,auction);
      r.takeKitty(ME);if(!award.equals(contract))r.reviseContract(ME,contract);r.discard(ME,kitty);r.chooseFriend(ME,friend);
      var policy=new RulePlayPolicy();int mains=0,forced=0,dcalls=0,fcalls=0;boolean called=false;long dn=0,fn=0;String opening="", call="-";
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView(); var start=System.nanoTime();var a=force(v,f,arm.force,mains,called);
        if(a==null)a=live?policy.choose(v):policy.chooseForContractTrial(v);else forced++;
        long ns=System.nanoTime()-start;
        if(v.role()==Role.DECLARER){dcalls++;dn+=ns;}else if(v.role()==Role.FRIEND){fcalls++;fn+=ns;}
        if(v.role()==Role.DECLARER&&v.trick().isEmpty()){
          if(v.context().history().isEmpty())opening=a.card().toCode();
          if(a instanceof StandardPlay s&&s.card().suit()==f.main||a instanceof JokerLead j&&j.declaredSuit()==f.main)mains++;
          else if(!f.solo&&!called&&a instanceof StandardPlay s&&!s.card().equals(Rules.mighty(f.trump))){called=true;call=(v.context().history().size()+1)+":"+a.card().toCode();}
          if(f.solo&&arm.force==1)called=true;
        }
        r.play(new PublicPlay(v.self(),a));
      }
      var result=r.result().orElseThrow();int chips=ChipEvaluation.projection(result,f.solo,ME).immediate();
      int friendChips=result.friend().map(s->ChipEvaluation.projection(result,f.solo,s).immediate()).orElse(0);
      System.out.printf("R\t%s\t%d\t%s\t%s\t%d\t%d\t%d\t%b\t%b\t%s\t%s\t%d\t%d\t%d\t%d\t%d\t%s\t%s\t%s%n",
          f.tag,seed,live?"live":"trial",arm.tag,chips,friendChips,result.teamPoints(),result.succeeded(),result.teamPoints()<=contract.points()-10,opening,call,forced,dcalls,dn,fcalls,fn,hands,kitty,r.history());
    }
  }
  public static void main(String[] args){
    int n=Integer.parseInt(args[0]); boolean live=args[1].equals("live");String cohort=args[2];int offset=args.length>3?Integer.parseInt(args[3]):0;
    for(int k=0;k<FORMS.size();k++){var f=FORMS.get(k);if(f.representative!=cohort.equals("rep"))continue;
       var own=CardParser.parseList(f.hand);if(own.size()!=10||new HashSet<>(own).size()!=10)throw new IllegalStateException(f.toString());
       for(int i=offset;i<n+offset;i++){long seed=23180000L+k*10000+i;
         var available=new ArrayList<>(DeckFactory.create().stream().filter(c->!own.contains(c)&&!c.equals(Rules.mighty(f.trump))).toList());
         Collections.shuffle(available,new Random(seed));
         List<Card> kitty=available.stream().filter(c->c instanceof StandardCard s&&s.points()==0&&s.suit()!=f.main).limit(3).toList();
         var pool=new ArrayList<>(DeckFactory.create().stream().filter(c->!own.contains(c)&&!kitty.contains(c)).toList());Collections.shuffle(pool,new Random(seed+481));
         var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,own);for(int s=1;s<5;s++)hands.put(SEATS.get(s),List.copyOf(pool.subList((s-1)*10,s*10)));
         for(Arm arm:arms(f)) { if(args.length>4 && (f.solo || !Arrays.asList(args[4].split(",")).contains(arm.tag))) continue; replay(f,i,arm,live,hands,kitty,seed); }
       }
    }
  }
}