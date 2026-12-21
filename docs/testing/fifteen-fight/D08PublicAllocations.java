package mighty.ai.bidding;
import java.util.*;
import mighty.ai.play.*;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.observation.View;
import mighty.game.round.*;
import mighty.game.trick.*;
import mighty.model.*;
import mighty.data.CardParser;
public final class D08PublicAllocations extends D05 {
  static final RulePlayPolicy P=new RulePlayPolicy();
  record Deal(Map<Seat,List<Card>> hands,List<Card> kitty,List<Card> mud,Card friend) {}
  record Frame(Seat seat,Action action) {}
  static RoundState start(Deal d) {
    var a=auction();var r=RoundState.start(ORDER,(BiddingResult)a.result().orElseThrow(),d.hands,d.kitty,a.history());
    r.takeKitty(ME);r.discard(ME,d.mud);r.chooseFriend(ME,new CardFriend(d.friend));return r;
  }
  static RoundState replay(Deal d,List<Frame> prefix) {
    var r=start(d);
    for(var p:prefix) {
      if(!r.currentView().self().equals(p.seat))throw new IllegalStateException("prefix actor");
      r.play(new PublicPlay(p.seat,p.action));
    }
    return r;
  }
  static String arm(Deal d,List<Frame> prefix,Action a,Seat actor) {
    try(var table=ChipEvaluation.bind(LEDGER,ME);var draw=ChipEvaluation.withDraw(d.hands,d.kitty)){
      var r=replay(d,prefix);r.play(new PublicPlay(actor,a));
      while(r.phase()==GamePhase.PLAY) {
        var v=r.currentView();r.play(new PublicPlay(v.self(),P.choose(v)));
      }
      var end=r.result().orElseThrow();var pay=ChipEvaluation.projection(end,false,actor);
      return end.teamPoints()+"\t"+end.succeeded()+"\t"+pay.immediate()+"\t"+pay.nominal();
    }
  }
  static void perm(List<Card> x,int i,List<List<Card>> all){
    if(i==x.size()){all.add(List.copyOf(x));return;}
    for(int j=i;j<x.size();j++){Collections.swap(x,i,j);perm(x,i+1,all);Collections.swap(x,i,j);}
  }
  static int analyze(int seed, Deal old,List<Frame> prefix,View v,Action other) {
    Seat actor=v.self();var seats=SEATS.stream().filter(s->!s.equals(actor)).toList();
    var known=new HashMap<Seat,Card>();
    for(var seat:seats){
      var list=new ArrayList<>(old.hands.get(seat));if(seat.equals(ME)){list.addAll(old.kitty);list.removeAll(old.mud);}
      prefix.stream().filter(p->p.seat.equals(seat)).forEach(p->list.remove(p.action.card()));
      if(list.size()!=1)throw new IllegalStateException("not last seat");
      known.put(seat,list.get(0));
    }
    var perms=new ArrayList<List<Card>>();
    perm(new ArrayList<>(seats.stream().map(known::get).toList()),0,perms);
    var worlds=new ArrayList<Deal>();
    for(var cards:perms){
      var map=new LinkedHashMap<>(old.hands);boolean ok=true;
      for(int i=0;i<seats.size();i++){
        var seat=seats.get(i);var h=new ArrayList<>(map.get(seat));
        // Freeze publicly unknown kitty as well as burial in this narrow proof.
        if(!h.remove(known.get(seat))){ok=false;break;}h.add(cards.get(i));map.put(seat,List.copyOf(h));
      }
      if(!ok)continue;
      var d=new Deal(map,old.kitty,old.mud,old.friend);
      try {var w=replay(d,prefix).currentView();
        if(!w.self().equals(actor)||!w.hand().equals(v.hand())||!w.trick().equals(v.trick())
           ||!w.context().history().equals(v.context().history())||!w.context().friendStatus().equals(v.context().friendStatus()))
          continue;
        worlds.add(d);
      } catch(IllegalArgumentException|IllegalStateException illegal) { /* incompatible with public follow-suit */ }
    }
    if(worlds.size()<4)return 0;
    System.out.println("FRAME\t"+seed+"\t"+actor+"\t"+v.contract()+"\t"+v.hand()+"\t"+v.context().friendStatus()+"\t"+P.choose(v)+"\t"+other+"\t"+prefix+"\t"+old);
    System.out.println("row\tarm\tdecl_points\tdecl_made\tdefender_chips\tnominal\thands");
    for(int i=0;i<worlds.size();i++){
      var d=worlds.get(i);
      System.out.println(i+"\tMighty\t"+arm(d,prefix,p("SA"),actor)+"\t"+d.hands);
      System.out.println(i+"\tordinary\t"+arm(d,prefix,other,actor)+"\t"+d.hands);
    }
    return worlds.size();
  }
  public static void main(String[] args){
    for(int seed=0;seed<1000;seed++){
      var deck=new ArrayList<>(DeckFactory.create());var rng=new Random(71636008L+seed);Collections.shuffle(deck,rng);
      var map=new LinkedHashMap<Seat,List<Card>>();for(int i=0;i<5;i++)map.put(SEATS.get(i),List.copyOf(deck.subList(i*10,10*i+10)));
      var target=map.entrySet().stream().filter(e->e.getValue().contains(card("SA"))).map(Map.Entry::getKey).findFirst().orElse(null);
      if(target==null||target.equals(ME))continue;
      var reserve=map.get(target).stream().filter(c->c instanceof StandardCard && c.points()>0&&!c.equals(card("SA"))).findFirst().orElse(null);
      if(reserve==null)continue;
      var friend=map.entrySet().stream().filter(e->!e.getKey().equals(ME)&&!e.getKey().equals(target))
        .flatMap(e->e.getValue().stream()).filter(c->c instanceof StandardCard).findFirst().orElseThrow();
      var kitty=List.copyOf(deck.subList(50,53));
      var mud=map.get(ME).stream().filter(c->c instanceof StandardCard).limit(3).toList();
      var d=new Deal(map,kitty,mud,friend);var r=start(d);var prefix=new ArrayList<Frame>();
      while(r.phase()==GamePhase.PLAY){
        var v=r.currentView();var f=new PlayFacts(v);var choices=f.legalActions();
        if(v.self().equals(target)&&v.trickNumber().value()==9&&v.trick().size()==4&&v.hand().contains(card("SA"))
            &&!f.allyWinning()&&f.trickPoints()>0&&v.context().friendStatus() instanceof RevealedFriend){
          var other=choices.stream().filter(a->!a.card().equals(card("SA"))&&a.card() instanceof StandardCard).findFirst().orElse(null);
          if(other!=null&&analyze(seed,d,prefix,v,other)>0)return;
        }
        var candidates=choices.stream().filter(x->!v.self().equals(target)||!x.card().equals(card("SA"))&&!x.card().equals(reserve)).toList();
        if(candidates.isEmpty())candidates=choices;
        var selected=candidates.get(rng.nextInt(candidates.size()));
        prefix.add(new Frame(v.self(),selected));r.play(new PublicPlay(v.self(),selected));
      }
    }
  }
}
