package mighty.ai.bidding;

import java.util.*;
import java.util.logging.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import mighty.game.bidding.*;
import mighty.game.Seat;
import mighty.game.deal.DeckFactory;
import mighty.game.round.*;
import mighty.model.*;

/** Independent paired E02 experiment: plans are selected before hidden holdout layouts are assigned. */
public final class E02Independent {
  static final String JOINT="mighty.experimental.jointContractPlanning";
  static final String D06=D06PolicyReplay.FLAG_D06;
  static final long SHAPES=4037423991L,HOLDOUT=82204084013L;
  static final int DRAWS=4;
  static final Seat ME=D06PolicyReplay.ME;
  static final Bid N20=new Bid(20,Trump.NO_TRUMP);
  record Arm(String name, boolean joint, boolean d06, boolean o04) {}
  static final Arm[] ARMS={
      new Arm("OFF",false,false,false),
      new Arm("ON",true,false,false),
      new Arm("D06",false,true,false),
      new Arm("JOINT_D06",true,true,false),
      new Arm("O04",false,false,true),
      new Arm("JOINT_O04",true,false,true)
  };
  static D06PolicyReplay.Input shape(int row) {
    var layout=O05Replay.independent(row,SHAPES);
    // Real revision/preparation after a legal predetermined award. This is not an autonomous auction.
    Bid award;
    List<Bid> history;
    switch((row%8+row/4)%8) {
      case 0,4 -> { award=layout.route().initial(); history=List.of(N20); }
      case 1 -> { award=layout.route().initial(); history=List.of(); }
      case 2,5 -> { award=new Bid(16+(row/8)%2,Trump.NO_TRUMP); history=List.of(); }
      case 6 -> { award=new Bid(18,layout.route().initial().trump()); history=List.of(); }
      default -> { award=new Bid(15+(row/8)%5,Trump.NO_TRUMP); history=List.of(); }
    }
    return new D06PolicyReplay.Input(layout.hands(),layout.kitty(),
        D06PolicyReplay.soloAward(award),history,layout.stratum());
  }
  static D06PolicyReplay.Input draw(D06PolicyReplay.Input shape,int row,int index) {
    var own=shape.hands().get(ME);
    var rest=new ArrayList<Card>(DeckFactory.create());
    rest.removeAll(own);rest.removeAll(shape.kitty());
    Collections.shuffle(rest,new Random(HOLDOUT+row*84537L+index*65069L));
    var hands=new LinkedHashMap<Seat,List<Card>>();
    hands.put(ME,own);
    for(int i=1;i<5;i++)hands.put(D06PolicyReplay.SEATS.get(i),List.copyOf(rest.subList((i-1)*10,i*10)));
    return new D06PolicyReplay.Input(hands,shape.kitty(),shape.auction(),shape.startingHistory(),shape.shape());
  }
  static int currentRow;
  static String currentArm="";
  static void trace() {
    var log=Logger.getLogger("mighty.ai.contract");
    log.setLevel(Level.FINE);
    log.setUseParentHandlers(false);
    var handle=new Handler() {
      @Override public void publish(LogRecord r) {
        if(r.getMessage().startsWith("E02 ")) System.out.printf("TRACE\t%d\t%s\t%s%n",currentRow,currentArm,r.getMessage());
      }
      @Override public void flush() {System.out.flush();}
      @Override public void close() {flush();}
    };
    log.addHandler(handle);
  }
  static D06PolicyReplay.Plan prepare(D06PolicyReplay.Input shape,Arm arm) {
    currentArm=arm.name();
    System.setProperty(JOINT,Boolean.toString(arm.joint()));
    // D06.prepare restores O04=false during preparation. O04 is deliberately play-only here.
    return D06PolicyReplay.prepare(shape,arm.d06(),false);
  }
  record PriorKey(int row, int draw, List<String> plan, boolean o04) {}
  static final Map<PriorKey,String[]> prior=new HashMap<>();
  static List<String> planKey(String[] fields, int offset) {
    var plan=Arrays.copyOfRange(fields,offset,offset+8);
    var buried=plan[4].split(",");
    Arrays.sort(buried);
    plan[4]=String.join(",",buried);
    return List.of(plan);
  }
  static List<String> planKey(D06PolicyReplay.Plan p) {
    return planKey(new String[]{D06PolicyReplay.bid(p.contract()),p.beforeDiscard().toString(),p.beforeFriend().toString(),
      D06PolicyReplay.tag(p.friend()),D06PolicyReplay.codes(p.buried()),D06PolicyReplay.code(p.lead()),
      D06PolicyReplay.code(p.second()),p.toss().toString()},0);
  }
  static void loadPrior(Path file) throws java.io.IOException {
    var ended=new HashSet<Integer>();
    var planById=new HashMap<String,List<String>>();
    var lines=Files.readAllLines(file,StandardCharsets.UTF_8).stream().map(l->l.split("\t")).toList();
    for(var p:lines)if(p[0].equals("END")&&p.length==4)ended.add(Integer.parseInt(p[1]));
    for(var p:lines) {
      if(p[0].equals("PLAN")&&p.length==12&&ended.contains(Integer.parseInt(p[1])))planById.put(p[1]+"/"+p[2],planKey(p,3));
      if(p[0].equals("BOARD")&&p.length==21&&ended.contains(Integer.parseInt(p[1]))) {
        var k=new PriorKey(Integer.parseInt(p[1]),Integer.parseInt(p[2]),planById.get(p[1]+"/"+p[3]),p[3].endsWith("O04"));
        prior.putIfAbsent(k,p);
      }
    }
  }
  static void probe(List<Integer> rows) {
    System.out.println("CONFIG\t"+SHAPES+"\t"+HOLDOUT+"\t"+DRAWS+"\t"+rows);
    for(int row:rows) {
      currentRow=row;
      var shape=shape(row);
      System.out.printf("START\t%d\t%s\t%s\t%s\t%s\t%s%n",row,shape.shape(),
        D06PolicyReplay.bid(D06PolicyReplay.declaredAward(shape)),shape.startingHistory(),
        D06PolicyReplay.codes(shape.hands().get(ME)),D06PolicyReplay.codes(shape.kitty()));
      var plans=new D06PolicyReplay.Plan[ARMS.length];
      int first=row%2,second=1-first;
      plans[first]=prepare(shape,ARMS[first]);
      plans[second]=prepare(shape,ARMS[second]);
      boolean changed=!plans[0].key().equals(plans[1].key());
      boolean cross=(row<8||changed)&&!Boolean.getBoolean("mighty.study.e02.noCross");
      if(cross) {
        first=2+row%2;second=5-first;
        plans[first]=prepare(shape,ARMS[first]);
        plans[second]=prepare(shape,ARMS[second]);
        plans[4]=plans[0]; plans[5]=plans[1];
      }
      for(int a=0;a<plans.length;a++)if(plans[a]!=null) {
        var p=plans[a];
        System.out.printf("PLAN\t%d\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%d%n",row,ARMS[a].name(),
          D06PolicyReplay.bid(p.contract()),p.beforeDiscard(),p.beforeFriend(),D06PolicyReplay.tag(p.friend()),D06PolicyReplay.codes(p.buried()),
          D06PolicyReplay.code(p.lead()),D06PolicyReplay.code(p.second()),p.toss(),a>=4?0:p.preparationNanos());
      }
      // Holdout opponents are IID legal given fixed own 10+kitty; no filtering using outcome.
      for(int j=0;j<DRAWS;j++) {
        var input=draw(shape,row,j);
        var cache=new HashMap<List<Object>,D06PolicyReplay.Outcome>();
        for(int a=0;a<plans.length;a++)if(plans[a]!=null) {
          var arm=ARMS[a];var plan=plans[a];
          var stored=prior.get(new PriorKey(row,j,planKey(plan),arm.o04()));
          if(stored!=null) {
            var b=stored.clone();b[3]=arm.name();b[19]="0";
            System.out.println(String.join("	",b));
            System.out.printf("REUSED	%d	%d	%s	%s%n",row,j,arm.name(),stored[3]);
            continue;
          }
          var key=List.of(plan.key(),arm.o04());
          var o=cache.get(key);boolean reused=o!=null;
          if(o==null) {System.setProperty(JOINT,"false");o=D06PolicyReplay.play(input,plan,arm.o04(),false);cache.put(key,o);}
          System.out.printf("BOARD\t%d\t%d\t%s\t%d\t%d\t%d\t%b\t%d\t%d\t%b\t%d\t%d\t%s\t%b\t%d\t%d\t%d\t%d\t%d\t%d%n",
            row,j,arm.name(),o.points(),o.immediate(),o.nominal(),o.made(),o.friend(),o.callAt(),o.calledWin(),
            o.firstFriendWin(),o.extraWins(),o.returnSuit(),o.directRecovery(),o.mightyAt(),o.jokerAt(),
            o.mainOwnWins(),o.sideLoss(),reused?0:o.playNanos(),o.played());
        }
      }
      System.out.printf("END\t%d\t%b\t%b%n",row,changed,cross);
      System.out.flush();
    }
  }
  public static void main(String[] args) throws java.io.IOException {
    trace();
    if(args[0].equals("validate")) {
      loadPrior(Path.of(args[1]));
      probe(Arrays.stream(args[2].split(",")).map(Integer::valueOf).toList());
    } else {
      var offset=Integer.parseInt(args[0]);var n=Integer.parseInt(args[1]);
      probe(java.util.stream.IntStream.range(offset,offset+n).boxed().toList());
    }
  }
}
