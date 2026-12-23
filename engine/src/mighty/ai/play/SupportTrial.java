package mighty.ai.play;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import mighty.game.Role;
import mighty.game.TrickNumber;
import mighty.game.action.Action;
import mighty.game.action.StandardPlay;
import mighty.game.friend.UnrevealedFriend;
import mighty.game.observation.View;
import mighty.game.rule.Rules;
import mighty.game.trick.PublicPlay;
import mighty.model.Joker;
import mighty.model.StandardCard;

/** 공동판 실전 검수용. 호출자가 지정한 항목만 적용한다. */
public enum SupportTrial {
  C14, C16, C17, C19, C20, C21, C30;

  static PlayDecision refine(Set<SupportTrial> enabled, View v, PlayFacts f,
                             List<Action> legal, PlayDecision base) {
    if (enabled.isEmpty()) return base;
    if (enabled.contains(C30) && v.trickNumber().value() == 9 && f.remainingSeats().isEmpty()) {
      return TurnTrace.changed(v, "C30", base,
          new TrickContinuation(v, f).compareAllFinishes(base, f.legalActions()));
    }
    if (legal.size() < 2) return base;
    if (enabled.size() == 1 && enabled.contains(C30)) return base;
    if (v.role() == Role.DECLARER || legal.size() < 2
        || v.context().friendStatus() instanceof UnrevealedFriend) return base;
    var trump = v.contract().trump();
    var mighty = Rules.mighty(trump);
    var plain = PlaySupport.ordinary(legal, v).stream()
        .map(StandardPlay.class::cast).filter(a -> !a.call()).toList();
    var chosen = base.action();
    if (v.trick().isEmpty()) {
      if (enabled.contains(C14) && v.role() == Role.FRIEND && !v.trickNumber().isLast()
          && chosen instanceof StandardPlay back && plain.contains(back)
          && !f.isMasterLead(back) && !f.cards().isVoid(v.context().declarer(), back.card().suit())
          && f.declarerSuits().assess(back.card().suit()).operating()) {
        for (var a : plain) {
          if (a.card().suit() != back.card().suit() && !trump.matches(a.card().suit())
              && a.card().points() > 0 && f.isMasterLead(a))
            return C14.change(v, base, a, "반환패를 남기고 독립 확정 승구부터 회수");
        }
      }
      return base;
    }
    if (f.conditions().jokerCalled()) return base;
    if (enabled.contains(C16) && v.role() == Role.OPPOSITION && v.trickNumber().value() == 9
        && v.hand().size() == 2 && plain.size() == 1 && plain.get(0).card().points() > 0) {
      var point = plain.get(0);
      var joker = legal.stream().filter(a -> a.card() instanceof Joker).findFirst();
      if (joker.isPresent()) {
        var last = Rules.conditionsFor(trump, new TrickNumber(10), point);
        boolean master = f.cards().outsideCards().stream().noneMatch(c ->
            Rules.strength(c, last) > Rules.strength(point.card(), last));
        if (master && f.winningActions().contains(joker.get())
            && f.isSecured(new PublicPlay(v.self(), joker.get())))
          return C16.change(v, base, joker.get(), "조커로 선을 잡아 마지막 확정 승구 회수");
        if (f.isAllyTrickSecured() && !f.winningActions().contains(point)
            && !f.isSuitTop(point.card()) && !trump.matches(point.card().suit()))
          return C16.change(v, base, point, "야당 확정 승구에 점수 지원");
      }
    }
    if (v.role() != Role.OPPOSITION) return base;
    var spare = plain.stream().filter(a -> !f.winningActions().contains(a))
        .filter(a -> !trump.matches(a.card().suit()) && !f.isSuitTop(a.card()))
        .filter(a -> !guard(v, f, a.card()))
        .min(Comparator.comparingInt(a -> a.card().rank().value()));
    if (spare.isEmpty()) return base;
    var low = spare.get();
    if (enabled.contains(C21) && v.trickNumber().value() < 9 && f.isAllyTrickSecured()
        && (chosen.card().equals(mighty) || chosen.card() instanceof Joker))
      return C21.change(v, base, low, "아군 확정 승구에 특수카드 보존");
    if (!(chosen instanceof StandardPlay play) || !plain.contains(play)
        || f.winningActions().contains(play) || f.allyWinning()
        || play.card().suit() == f.conditions().leadSuit() || trump.matches(play.card().suit())
        || low.card().points() > 0) return base;
    if (enabled.contains(C17) && f.isSuitTop(play.card()))
      return C17.change(v, base, low, "불확실한 승격보다 현재 문양 탑 보존");
    if (enabled.contains(C19) && guard(v, f, play.card()))
      return C19.change(v, base, low, "주공 반복 선 문양의 수비 길이 유지");
    if (enabled.contains(C20) && play.card().points() > 0)
      return C20.change(v, base, low, "상대 승구에 무점수 물패 우선");
    return base;
  }

  private static boolean guard(View v, PlayFacts f, StandardCard card) {
    var suit = card.suit();
    var evidence = f.declarerSuits().assess(suit);
    return evidence.sideCandidate() && evidence.ordinaryLeads() >= 2
        && f.cards().outsideCards(suit).stream().anyMatch(c ->
            c.rank().value() < card.rank().value()
                && f.locations().possibleHolders(c).contains(v.context().declarer()));
  }

  private PlayDecision change(View v, PlayDecision base, Action action, String reason) {
    if (base.action().equals(action)) return base;
    return TurnTrace.changed(v, name(), base, new PlayDecision(action, name() + " " + reason));
  }
}
