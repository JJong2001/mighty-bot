package mighty.ai.bidding;

import java.util.*;
import java.util.logging.*;
import java.nio.file.Path;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.model.*;

/** E04 flag ablations through live preparation, with matched settlement replay after timing. */
public final class E04Independent {
  static final String BURIAL="mighty.experimental.preserveOperationalBurials";
  static final String DEADLINE="mighty.experimental.sharedPreparationDeadline";
  static final String CACHE="mighty.experimental.cacheCompletedRiskProofs";
  static boolean cacheOnly;
  static final long FRESH=4507217291379L, FRESH_DRAW=1432030971793L;
  static final int FIXED=40;
  static String[] ARM={"SHIPPED","E03","BURIAL","DEADLINE","E04"};
  static final Seat ME=E02Independent.ME;
  static int row;
  static String arm;
  static void trace() {
    var l=Logger.getLogger("mighty.ai.contract");
    l.setLevel(Level.FINE);l.setUseParentHandlers(false);
    l.addHandler(new Handler(){
      @Override public void publish(LogRecord r) {
        if(r.getMessage().startsWith("E02 ")||r.getMessage().startsWith("E03 ")||r.getMessage().startsWith("E04 "))
          System.out.printf("TRACE\t%d\t%s\t%s%n",row,arm,r.getMessage());
      }
      @Override public void flush() {System.out.flush();}
      @Override public void close(){flush();}
    });
  }
  static D06PolicyReplay.Input shape(int n) {
    if(n<FIXED)return E03Independent.shape(n);
    var layout=O05Replay.independent(n*7+1,FRESH);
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
    if(n<FIXED)return E03Independent.draw(shape,n,k);
    var own=shape.hands().get(ME);
    var rest=new ArrayList<Card>(DeckFactory.create());rest.removeAll(own);rest.removeAll(shape.kitty());
    Collections.shuffle(rest,new Random(FRESH_DRAW+n*84537L+k*65069L));
    var hands=new LinkedHashMap<Seat,List<Card>>();hands.put(ME,own);
    for(int i=1;i<5;i++)hands.put(D06PolicyReplay.SEATS.get(i),List.copyOf(rest.subList((i-1)*10,i*10)));
    return new D06PolicyReplay.Input(hands,shape.kitty(),shape.auction(),shape.startingHistory(),shape.shape());
  }
  static void configure(int flag, boolean planning) {
    System.setProperty(E03Independent.DISABLE,"false");
    System.setProperty(E03Independent.ORIGINAL,"false");
    System.setProperty(E03Independent.DEDUP,"false");
    System.setProperty(E02Independent.JOINT,Boolean.toString(planning&&(cacheOnly||flag>0)));
    System.setProperty(CACHE,Boolean.toString(planning&&((cacheOnly&&flag==1)||(!cacheOnly&&flag==4))));
    System.setProperty(BURIAL,Boolean.toString(planning&&!cacheOnly&&(flag==2||flag==4)));
    System.setProperty(DEADLINE,Boolean.toString(planning&&!cacheOnly&&(flag==3||flag==4)));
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
    // Prime each arm with the same unmeasured inputs, alternating order.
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
      boolean changed=!E02Independent.planKey(p[cacheOnly?0:1]).equals(E02Independent.planKey(p[ARM.length-1]));
      batch.add(new Cases(n,i,p));
      System.out.printf("PREP_END\t%d\t%b%n",n,changed);
      System.out.flush();
    }
    for(var c:batch) {
      int n=c.n();
      var plans=c.plans();
      var changed=!E02Independent.planKey(plans[cacheOnly?0:1]).equals(E02Independent.planKey(plans[ARM.length-1]));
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
  static void loadArchive(Path file) throws java.io.IOException {
    var lines=java.nio.file.Files.readAllLines(file,java.nio.charset.StandardCharsets.UTF_8);
    String config="CONFIG\t"+E03Independent.FRESH+"\t"+E03Independent.FRESH_DRAW+"\t0\t40\ttrue";
    if(lines.isEmpty()||!lines.get(0).replace("\uFEFF","").equals(config))
      throw new IllegalArgumentException("Expected the completed E03Independent 0..39 paired replay");
    var ended=new HashSet<Integer>();
    var plans=new HashMap<String,List<String>>();
    for(var l:lines) {
      var p=l.split("\t");
      if(p[0].equals("END")&&p.length==3)ended.add(Integer.parseInt(p[1]));
    }
    if(ended.size()!=FIXED)throw new IllegalArgumentException("Incomplete archive: "+ended.size());
    for(var l:lines) {
      var p=l.split("\t");
      if(p[0].equals("PLAN")&&p.length==12)plans.put(p[1]+"/"+p[2],E02Independent.planKey(p,3));
      if(p[0].equals("BOARD")&&p.length==21) {
        int n=Integer.parseInt(p[1]);
        var plan=Objects.requireNonNull(plans.get(p[1]+"/"+p[3]));
        E02Independent.prior.putIfAbsent(new E02Independent.PriorKey(n,Integer.parseInt(p[2]),plan,false),p);
      }
    }
  }
  public static void main(String[] args) throws java.io.IOException {
    trace();
    cacheOnly=args.length>=5&&args[4].equals("cache");
    if(cacheOnly)ARM=new String[]{"E03","RISK_CACHE"};
    if(args.length>=4&&!args[3].equals("-"))loadArchive(Path.of(args[3]));
    run(Integer.parseInt(args[0]),Integer.parseInt(args[1]),Boolean.parseBoolean(args[2]));
  }
}
