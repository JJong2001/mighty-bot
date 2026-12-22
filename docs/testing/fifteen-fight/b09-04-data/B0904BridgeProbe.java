package mighty.bridge;
import java.util.*;
public class B0904BridgeProbe {
 static final List<String> COLORS=List.of("Red","Blue","White","Green","Yellow");
 static Map<String,Object> request(String phase,List<String> hand,String round) {
  var m=new LinkedHashMap<String,Object>();m.put("requestId",UUID.randomUUID().toString());m.put("roundId",round);m.put("phase",phase);m.put("self","Red");m.put("hand",hand);m.put("order",COLORS);m.put("active",COLORS);m.put("score",40);m.put("balances",Map.of("Red",40,"Blue",40,"White",40,"Green",40,"Yellow",40));m.put("pot",0);return m;
 }
 public static void main(String[] args){
  var hand=List.of("DA","DK","DQ","DJ","D10","D8","D4","JK","C3","C5","S2","H3","H4");var award=Map.of("points",15,"trump","D");
  var auction=new ArrayList<Map<String,Object>>();auction.add(Map.of("color","Red","type","bid","points",15,"trump","D"));for(String c:COLORS.subList(1,5))auction.add(Map.of("color",c,"type","pass"));
  for(int i=0;i<3;i++){
   var rid="b0904-"+UUID.randomUUID();var q=request("discard",hand,rid);q.put("contract",award);q.put("contractHistory",List.of(award));q.put("auction",auction);
   long t=System.nanoTime();var d=BotBridge.choose(q);System.out.println("DISCARD "+(System.nanoTime()-t)/1000000+" "+d);
   var finalContract=(Map<?,?>)d.get("plannedContract");
   if(!"N".equals(finalContract.get("trump")))continue;
   var mud=(List<?>)d.get("cards");var kept=hand.stream().filter(c->!mud.contains(c)).toList();var history=new ArrayList<Object>();history.add(award);history.addAll((List<?>)d.get("declarations"));
   q=request("friend",kept,rid);q.put("contract",finalContract);q.put("contractHistory",history);q.put("auction",auction);q.put("discarded",mud);
   var f=BotBridge.choose(q);System.out.println("FRIEND "+f);
   q.put("requestId",UUID.randomUUID().toString());q.put("phase","play");q.put("declarer","Red");q.put("friend",f.get("friend"));q.put("history",List.of());q.put("trick",List.of());var p=BotBridge.choose(q);System.out.println("PLAY "+p);
   if("SA".equals(f.get("friend"))&&!String.valueOf(p.get("card")).startsWith("D")&&Integer.valueOf(17).equals(finalContract.get("points"))){System.out.println("VERIFIED");return;}
  }
  throw new IllegalStateException("No verified 17NT side invitation within three normal attempts");
 }
}
