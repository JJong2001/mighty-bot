package mighty.ai.preparation;

import java.util.*;
import mighty.game.bidding.Bid;
import mighty.game.deal.DeckFactory;
import mighty.model.*;

public final class D17CandidateCheck {
  static Card card(String code) {
    return DeckFactory.create().stream().filter(c -> c.toCode().equals(code)).findFirst().orElseThrow();
  }
  static DiscardLine line(String ranks) {
    var h=Arrays.stream(ranks.split(" ")).map(D17CandidateCheck::card).toList();
    return DiscardLine.analyze(Suit.CLUB,Trump.NO_TRUMP,h,List.of());
  }
  public static void main(String[] args) {
    if(LongMainFullReturn.mainQualifies(line("CQ CJ C10 C9 C8"))
        || LongMainFullReturn.mainQualifies(line("CJ C10 C9 C8 C7 C6"))
        || !LongMainFullReturn.mainQualifies(line("CQ CJ C10 C9 C8 C4"))
        || !LongMainFullReturn.mainQualifies(line("CQ C10 C9 C8 C6 C5 C4"))
        || !LongMainFullReturn.mainQualifies(line("CA CJ C8 C7 C6 C5 C3")))
      throw new AssertionError("D17 boundaries");
    var deck=new ArrayList<>(DeckFactory.create());Collections.shuffle(deck,new Random(2076122314L));
    var v=D17ExactReplay.start(deck).discardView(D17ExactReplay.ME);
    var explorer=new DiscardPlanExplorer(); var nt=D17ExactReplay.BASE;
    var found=(java.util.function.Predicate<DiscardPlanExplorer.Candidate>)
        c->c.plan().reason().equals(LongMainFullReturn.REASON);
    System.setProperty(LongMainFullReturn.OPTION,"false");
    if(explorer.explore(v,nt).stream().anyMatch(found)) throw new AssertionError("D17 OFF override");
    System.setProperty(LongMainFullReturn.OPTION,"true");
    if(explorer.explore(v,nt).stream().noneMatch(found)) throw new AssertionError("D17 missing");
    if(explorer.sampled(v,nt).reason().equals(LongMainFullReturn.REASON))
      throw new AssertionError("D17 used as unconfirmed fallback");
    System.out.println("OK D17 boundaries, explicit OFF override and ON generation and sampled fallback");
  }
}
