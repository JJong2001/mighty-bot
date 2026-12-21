package mighty.ai.play.declarer;

import java.util.Optional;
import mighty.ai.play.PlayDecision;
import mighty.game.action.JokerLead;
import mighty.game.action.StandardPlay;
import mighty.game.friend.CardFriend;
import mighty.game.friend.RevealedFriend;
import mighty.game.rule.Rules;
import mighty.model.Joker;
import mighty.model.Rank;
import mighty.model.StandardCard;
import mighty.model.Trump;

final class NamedAcePromotionLead {
  private NamedAcePromotionLead() {}

  private record Entry(StandardCard ace, RevealedFriend friend) {}

  // Once the first two tricks are played, the blueprint is no longer present
  // in DeclarerInfo. Only continue a line that the public cards actually confirm.
  private static Optional<Entry> confirmedEntry(DeclarerPosition p) {
    var v = p.view();
    if (!Boolean.getBoolean("mighty.experimental.noTrumpNamedAcePromotion")
        || v.contract().trump() != Trump.NO_TRUMP
        || v.contract().points() < 16 || v.contract().points() >= 20
        || !(v.friendSelection() instanceof CardFriend cf)
        || !(cf.card() instanceof StandardCard ace) || ace.rank() != Rank.ACE
        || !(v.context().friendStatus() instanceof RevealedFriend revealed)) return Optional.empty();
    var history = v.context().history();
    if (history.size() < 2) return Optional.empty();
    var first = history.get(0);
    var second = history.get(1);
    if (!first.leader().equals(v.self()) || !first.winner().equals(v.self())
        || !(first.cards().get(0).action() instanceof StandardPlay cash)
        || cash.card().rank() != Rank.ACE || cash.card().suit() == ace.suit()
        || cash.card().equals(Rules.mighty(Trump.NO_TRUMP))
        || !second.leader().equals(v.self()) || !second.winner().equals(revealed.seat())
        || !(second.cards().get(0).action() instanceof StandardPlay call)
        || call.card().suit() != ace.suit() || call.card().points() != 0 || call.call()
        || second.cards().stream().noneMatch(c -> c.seat().equals(revealed.seat())
            && c.action().card().equals(ace))) return Optional.empty();
    return Optional.of(new Entry(ace, revealed));
  }

  static Optional<PlayDecision> recover(DeclarerPosition p) {
    var v = p.view();
    var entry = confirmedEntry(p);
    if (entry.isEmpty() || v.trick().isEmpty()) return Optional.empty();
    var main = entry.orElseThrow().ace().suit();
    var king = new StandardCard(main, Rank.KING);
    var lead = v.trick().get(0);
    if (!lead.seat().equals(entry.orElseThrow().friend().seat())
        || !(lead.action() instanceof StandardPlay ret)
        || ret.card().suit() != main || ret.card().rank() == Rank.KING
        || !v.hand().contains(Joker.INSTANCE) || p.inSuit(main).size() < 3
        || (!p.facts().cards().outsideCards(main).contains(king)
            && v.trick().stream().noneMatch(play -> play.action().card().equals(king)))) return Optional.empty();
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    return p.legal().stream().filter(a -> a.card().equals(mighty) && p.facts().winningActions().contains(a))
        .findFirst().map(a -> new PlayDecision(a, "Recover the confirmed named-ace promotion with Mighty.", true));
  }

  static Optional<PlayDecision> choose(DeclarerPosition p) {
    var v = p.view();
    var entry = confirmedEntry(p);
    if (entry.isEmpty() || !v.trick().isEmpty()) return Optional.empty();
    var main = entry.orElseThrow().ace().suit();
    var history = v.context().history();
    var last = history.get(history.size() - 1);
    var mighty = Rules.mighty(Trump.NO_TRUMP);
    if (!last.winner().equals(v.self()) || !last.leader().equals(entry.orElseThrow().friend().seat())
        || !(last.cards().get(0).action() instanceof StandardPlay ret) || ret.card().suit() != main
        || last.cards().stream().noneMatch(c -> c.seat().equals(v.self())
            && c.action().card().equals(mighty))) return Optional.empty();
    var king = new StandardCard(main, Rank.KING);
    var queen = new StandardCard(main, Rank.QUEEN);
    var locations = p.facts().locations();
    var kings = locations.possibleHolders(king);
    if (!v.hand().contains(queen) || p.inSuit(main).size() < 2 || kings.isEmpty()
        || !locations.possibleHolders(Rules.gun(Trump.NO_TRUMP)).isEmpty()
        || p.facts().cards().outsideCards(main).stream().filter(c -> !c.equals(king))
            .anyMatch(c -> locations.possibleHolders(c).stream().anyMatch(kings::contains))) {
      return Optional.empty();
    }
    var joker = new JokerLead(main);
    return p.legal().contains(joker) ? Optional.of(new PlayDecision(joker,
        "Use Joker to remove the remaining named-ace promotion blocker.", true)) : Optional.empty();
  }
}
