package mighty.bridge;
import java.util.*;
public class F09BridgeProbe {
 static final List<String> C=List.of("Red","Blue","White","Green","Yellow");
 static Map<String,Object> card(String seat,String value){return Map.of("color",seat,"card",value);}
 static Map<String,Object> trick(int n,String winner,String suit,String... values){var p=new ArrayList<Map<String,Object>>();for(int i=0;i<5;i++)p.add(card(C.get(i),values[i]));return Map.of("number",n,"winner",winner,"plays",p);}
 static Map<String,Object> req(String opener,boolean hasD,boolean historyOnly){
  var q=new LinkedHashMap<String,Object>();q.put("requestId",UUID.randomUUID().toString());q.put("phase","play");q.put("self","Blue");q.put("order",C);q.put("active",C);q.put("score",40);
  var h=opener.equals("H")?List.of("HK","H9","D10","D9","S2","S3","C8","C9"):List.of("HK","H9","D10","D9","S2","S3","H8","H7");
  if(!hasD){h=h.stream().map(c->c.equals("D10")?"S4":c.equals("D9")?"S5":c).toList();}
  q.put("hand",h);q.put("declarer","Red");q.put("contract",Map.of("points",18,"trump","N"));
  q.put("contractHistory",historyOnly?List.of(Map.of("points",16,"trump","H"),Map.of("points",18,"trump","N")):List.of(Map.of("points",18,"trump","N")));
  q.put("auction",List.of(Map.of("color","Red","type","bid","points",16,"trump","H")));
  q.put("friend","JK");q.put("publicFriend","Blue");
  q.put("history",List.of(trick(1,"Red",opener,opener+"A",opener+"3",opener+"4",opener+"5",opener+"6"),trick(2,"Blue","D","D2","JK","D4","D5","D6")));q.put("trick",List.of());return q;
 }
 public static void main(String[] args){for(var h:List.of("H","C"))for(boolean hasD:List.of(true,false))for(boolean hist:List.of(true,false)){var q=req(h,hasD,hist);System.out.println(h+" return="+hasD+" history="+hist+" -> "+BotBridge.choose(q));}}
}
