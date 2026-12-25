package mighty.ai.preparation;

import java.nio.file.*;
import java.util.*;
import mighty.data.CardParser;
import mighty.game.Seat;
import mighty.game.bidding.Bid;
import mighty.game.observation.DiscardView;
import mighty.model.*;

public class DiscardShortlistAudit {
  public static void main(String[] args) throws Exception {
    for (var row : Files.readAllLines(Path.of("test/fixtures/discard-refactor-baseline.txt"))) {
      var parts = row.split("[|]");
      if (!parts[3].equals("8")) continue;
      var bid = new Bid(Integer.parseInt(parts[1]), Trump.valueOf(parts[0]));
      var view = new DiscardView(new Seat(0),bid,CardParser.parseList(parts[2]));
      var policy = new RuleDiscardPolicy();
      var choices = policy.ranked(view,8);
      var digest = java.security.MessageDigest.getInstance("SHA-256");
      var bytes = choices.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
      System.out.print(bid.points() + "-" + parts[0] + "," +
          HexFormat.of().formatHex(digest.digest(bytes)).equals(parts[4]));
      for (var set : choices) System.out.print("," +
          String.join("-",set.stream().map(Card::toCode).sorted().toList()));
      System.out.println();
    }
  }
}
