package mighty.ai.bidding;

import java.util.*;
import java.util.logging.*;
import java.nio.file.Path;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.model.*;

/** Same binaries, preparation reuse off/on; paired live holdout with no opposing cards in the planner. */
public final class E03Independent {
  static final String DISABLE="mighty.verification.disablePreparationReuse";
  static final String ORIGINAL="mighty.verification.originalPreparationBank";
  static final String DEDUP="mighty.verification.disablePreparationDedup";
  static final long FRESH=170592071949L, FRESH_DRAW=942390639103L;
  static final int FIXED=32;
  static final String[] ARM={"E02_OFF","E02_ORIGINAL","E03_REUSE","E03_DEDUP"};
  static final Seat ME=E02Independent.ME;
  static int row;
  static String arm;
  static void trace() {
    var l=Logger.getLogger("mighty.ai.contract");
    l.setLevel(Level.FINE);l.setUseParentHandlers(false);
    l.addHandler(new Handler(){
      @Override public void publish(LogRecord r) {
        if(r.getMessage().startsWith("E02 ")||r.getMessage().startsWith("E03 "))
          System.out.printf("TRACE\t%d\t%s\t%s%n",row,arm,r.getMessage());
      }
      @Override public void flush() {System.out.flush();}
      @Override public void close(){flush();}
    });
  }
  static D06PolicyReplay.Input shape(int n) {
    if(n<FIXED)return E02Independent.shape(n);
    var layout=O05Replay.independent(n,FRESH);
    Bid award;
    List<Bid> history;
    switch((n%8+n/4)%8) {
      case 0,4->{award=layout.route().initial();history=List.of(E02Independent.N20);}
      case 1->{award=layout.route().initial();history=List.of();}
      case 2,5->{award=new Bid(16+(n/8)%2,Trump.NO_TRUMP);history=List.of();}
      case 6->{award=new Bid(18,layout.route().initial().trump());history=List.of();}
      default->{award=new Bid(15+(n/8)%5,Trump.NO_TRUMP);history=List.of();}
    }
    return new D06PolicyReplay.Input(layout.hands(),layout.kitty(),
        D06PolicyReplay.soloAward(award),history,layout.stratum());
  }
  static D06PolicyReplay.Input draw(D06PolicyReplay.Input shape,int n,int k) {
    if(n<FIXED)return E02Independent.draw(shape,n,k);
    var own=shape.hands().get(ME);
    var rest=new ArrayList<Card>(DeckFactory.create());rest.removeAll(own);rest.removeAll(shape.kitty());
    Collections.shuffle(rest,new Random(FRESH_DRAW+n*84537L+k*65069L));
    var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,own);
    for(int i=1;i<5;i++)hands.put(D06PolicyReplay.SEATS.get(i),List.copyOf(rest.subList((i-1)*10,i*10)));
    return new D06PolicyReplay.Input(hands,shape.kitty(),shape.auction(),shape.startingHistory(),shape.shape());
  }
  static void configure(int flag, boolean planning) {
    System.setProperty(DISABLE,Boolean.toString(flag<=1));
    System.setProperty(ORIGINAL,Boolean.toString(flag==1));
    System.setProperty(DEDUP,Boolean.toString(flag!=3));
    System.setProperty(E02Independent.JOINT,Boolean.toString(planning&&flag>0));
  }
  static D06PolicyReplay.Plan prep(D06PolicyReplay.Input i,int a) {
    arm=ARM[a];configure(a,true);
    return D06PolicyReplay.prepare(i,false,false);
  }
  static void printPlan(int n,int a,D06PolicyReplay.Plan p) {
    System.out.printf("PLAN\t%d\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%d%n",n,ARM[a],
      D06PolicyReplay.bid(p.contract()),p.beforeDiscard(),p.beforeFriend(),D06PolicyReplay.tag(p.friend()),
      D06PolicyReplay.codes(p.buried()),D06PolicyReplay.code(p.lead()),D06PolicyReplay.code(p.second()),
      p.toss(),p.preparationNanos());
  }
  record Cases(int n,D06PolicyReplay.Input i,D06PolicyReplay.Plan[] plans) {}
  static void run(int start,int total,boolean replay) {
    System.out.printf("CONFIG\t%d\t%d\t%d\t%d\t%b%n",FRESH,FRESH_DRAW,start,total,replay);
    var batch=new ArrayList<Cases>();
    // Prime both arms with the same unmeasured input, alternating order.
    for(int j=0;j<2;j++){
      int n=60+j;row=n;
      var i=shape(n);
      for(int step=0;step<ARM.length;step++)prep(i,(step+j)%ARM.length);
      System.out.printf("WARMED\t%d%n",n);
    }
    for(int n=start;n<start+total;n++) {
      row=n;
      var i=shape(n);
      System.out.printf("START\t%d\t%s\t%s\t%s\t%s\t%s%n",n,i.shape(),
          D06PolicyReplay.bid(D06PolicyReplay.declaredAward(i)),i.startingHistory(),
          D06PolicyReplay.codes(i.hands().get(ME)),D06PolicyReplay.codes(i.kitty()));
      var p=new D06PolicyReplay.Plan[ARM.length];
      for(int step=0;step<ARM.length;step++){
        int a=(step+n)%ARM.length;
        p[a]=prep(i,a);
      }
      for(int a=0;a<ARM.length;a++)printPlan(n,a,p[a]);
      boolean changed=!E02Independent.planKey(p[1]).equals(E02Independent.planKey(p[3]));
      batch.add(new Cases(n,i,p));
      System.out.printf("PREP_END\t%d\t%b%n",n,changed);
      System.out.flush();
    }
    for(var c:batch) {
      int n=c.n();
      var plans=c.plans();
      var changed=!E02Independent.planKey(plans[1]).equals(E02Independent.planKey(plans[3]));
      if(replay)for(int j=0;j<E02Independent.DRAWS;j++) {
        var i=draw(c.i(),n,j);
        var memo=new HashMap<List<String>,D06PolicyReplay.Outcome>();
        for(int a=0;a<ARM.length;a++){
          var plan=plans[a];
          var key=E02Independent.planKey(plan);
          var p=n<FIXED?E02Independent.prior.get(new E02Independent.PriorKey(n,j,key,false)):null;
          if(p!=null){
            p=p.clone();var old=p[3];p[3]=ARM[a];p[19]="0";
            System.out.println(String.join("\t",p));
            System.out.printf("REUSED\t%d\t%d\t%s\t%s%n",n,j,ARM[a],old);
            continue;
          }
          var o=memo.get(key); boolean reuse=o!=null;
          if(o==null){configure(a,false);o=D06PolicyReplay.play(i,plan,false,false);memo.put(key,o);}
          System.out.printf("BOARD\t%d\t%d\t%s\t%d\t%d\t%d\t%b\t%d\t%d\t%b\t%d\t%d\t%s\t%b\t%d\t%d\t%d\t%d\t%d\t%d%n",
              n,j,ARM[a],o.points(),o.immediate(),o.nominal(),o.made(),o.friend(),o.callAt(),o.calledWin(),
              o.firstFriendWin(),o.extraWins(),o.returnSuit(),o.directRecovery(),o.mightyAt(),o.jokerAt(),o.mainOwnWins(),
              o.sideLoss(),reuse?0:o.playNanos(),o.played());
        }
      }
      System.out.printf("END\t%d\t%b%n",n,changed);
      System.out.flush();
    }
  }
  public static void main(String[] args) throws java.io.IOException {
    trace();
    if(args.length>=4&&!args[3].equals("-"))E02Independent.loadPrior(Path.of(args[3]));
    run(Integer.parseInt(args[0]),Integer.parseInt(args[1]),Boolean.parseBoolean(args[2]));
  }
}
