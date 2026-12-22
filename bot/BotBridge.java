package mighty.bridge;

import java.util.*;
import mighty.ai.AiPolicies;
import mighty.ai.bidding.RuleBiddingPolicy;
import mighty.ai.play.RulePlayPolicy;
import mighty.ai.preparation.*;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.round.ChipEvaluation;
import mighty.game.trick.*;
import mighty.game.rule.Rules;
import mighty.model.*;

/** 로컬 테탑의 자기 관측을 현재 엔진 정책에 연결한다. 전체 패나 전체 진행 객체는 받지 않는다. */
public final class BotBridge {

  private static final Set<String> FIELDS =
      Set.of(
          "requestId",
          "phase",
          "self",
          "hand",
          "score",
          "balances",
          "order",
          "active",
          "auction",
          "opening",
          "format",
          "contract",
          "declarer",
          "friend",
          "publicFriend",
          "friendResolved",
          "history",
          "trick",
          "discarded",
          "excluded",
          "pot",
          "contractHistory",
          "roundId");
  private static final AiPolicies POLICIES = AiPolicies.current();
  private static final RuleBiddingPolicy BID = POLICIES.bidding();
  private static final RulePlayPolicy PLAY = POLICIES.play();
  private static final RuleFriendPolicy FRIEND = POLICIES.friend();
  private static final BridgePreparationPlans PREPARATIONS =
      new BridgePreparationPlans(POLICIES.preparation());

  private static Map<String, Object> obj(Object x) {
    return mighty.data.Json.object(x);
  }

  private static List<?> list(Object x) {
    if (x instanceof List<?> v) {
      return v;
    }
    return List.of();
  }

  private static List<String> strings(Object x) {
    return list(x).stream().map(Object::toString).toList();
  }

  private static String str(Map<String, Object> m, String k) {
    return Objects.toString(m.get(k), "");
  }

  private static int num(Map<String, Object> m, String k) {
    return mighty.data.Json.integer(m, k, 0);
  }

  private static List<Card> cards(Object x) {
    return CardParser.parseList(String.join(" ", strings(x)));
  }

  private static Trump trump(String s) {
    return switch (s) {
      case "S" -> Trump.SPADE;
      case "D" -> Trump.DIAMOND;
      case "H" -> Trump.HEART;
      case "C" -> Trump.CLUB;
      case "N" -> Trump.NO_TRUMP;
      default -> throw new IllegalArgumentException("Unknown trump");
    };
  }

  private static String trump(Trump t) {
    return switch (t) {
      case SPADE -> "S";
      case DIAMOND -> "D";
      case HEART -> "H";
      case CLUB -> "C";
      case NO_TRUMP -> "N";
    };
  }

  private static Bid contract(Object x) {
    var m = obj(x);
    return new Bid(num(m, "points"), trump(str(m, "trump")));
  }

  private static Seat seat(String c, List<String> order) {
    int i = order.indexOf(c);
    if (i < 0) {
      throw new IllegalArgumentException("Unknown seat");
    }
    return new Seat(i);
  }

  private static FriendSelection selection(String s) {
    return switch (s) {
      case "FIRST" -> SpecialFriend.FIRST_TRICK;
      case "NONE" -> SpecialFriend.NONE;
      default -> new CardFriend(CardParser.parse(s));
    };
  }

  private static Action action(Map<String, Object> p, boolean opening) {
    Card card = CardParser.parse(str(p, "card"));
    if (card instanceof Joker) {
      return opening ? new JokerLead(Suit.parse(str(p, "jokerSuit").charAt(0))) : new JokerFollow();
    }
    return new StandardPlay((StandardCard) card, Boolean.TRUE.equals(p.get("jokerCall")));
  }

  private static List<PublicPlay> plays(Object x, List<String> order) {
    List<PublicPlay> out = new ArrayList<>();
    for (Object raw : list(x)) {
      var p = obj(raw);
      out.add(new PublicPlay(seat(str(p, "color"), order), action(p, out.isEmpty())));
    }
    return List.copyOf(out);
  }

  /** 실제로 공개된 낙찰 공약과 주공의 변경만 전달합니다. 숨은 주력은 만들지 않습니다. */
  private static List<Bid> contractHistory(Map<String, Object> req) {
    List<Bid> bids = list(req.get("contractHistory")).stream().map(BotBridge::contract).toList();
    return bids.isEmpty() ? List.of(contract(req.get("contract"))) : bids;
  }

  private static List<PublicBid> auction(Map<String, Object> req, List<String> order) {
    return list(req.get("auction")).stream()
        .map(BotBridge::obj)
        .map(
            entry -> {
              BiddingAction action =
                  "pass".equals(str(entry, "type"))
                      ? BidPass.INSTANCE
                      : new BidOffer(contract(entry));
              return new PublicBid(seat(str(entry, "color"), order), action);
            })
        .toList();
  }

  public static Map<String, Object> choose(Map<String, Object> req) {
    return choose(req, null);
  }

  static Map<String, Object> choose(Map<String, Object> req, Long biddingDeadline) {
    for (String field : req.keySet()) {
      if (!FIELDS.contains(field)) {
        throw new IllegalArgumentException("Unexpected input field: " + field);
      }
    }
    var order = strings(req.get("order"));
    if (order.size() < 5 || order.size() > 6 || new HashSet<>(order).size() != order.size()) {
      throw new IllegalArgumentException("Invalid table order");
    }
    String actor = str(req, "self");
    Seat self = seat(actor, order);
    List<Card> hand = cards(req.get("hand"));
    if (hand.size() > 13) {
      throw new IllegalArgumentException("Too many cards");
    }
    String phase = str(req, "phase");
    var chips = publicChips(req, order);
    try (var scoring = chips == null
        ? ChipEvaluation.bind((ChipEvaluation.Frame) null)
        : ChipEvaluation.bind(chips, self)) {
      return choose(req, order, self, hand, phase, biddingDeadline);
    }
  }

  static ChipEvaluation.Table publicChips(Map<String, Object> req, List<String> order) {
    if (!req.containsKey("balances")) return null;
    var raw = obj(req.get("balances"));
    if (!raw.keySet().equals(Set.copyOf(order)) || !req.containsKey("pot")) {
      throw new IllegalArgumentException("Invalid public balance snapshot");
    }
    var balances = new LinkedHashMap<Seat, Integer>();
    for (String color : order) {
      balances.put(seat(color, order), publicChipCount(raw, color));
    }
    if (balances.get(seat(str(req, "self"), order)) != publicChipCount(req, "score")) {
      throw new IllegalArgumentException("Invalid acting seat score or pot");
    }
    var active = strings(req.get("active"));
    var activeSet = Set.copyOf(active);
    if (activeSet.size() != active.size() || !order.containsAll(activeSet)
        || !activeSet.contains(str(req, "self"))) {
      throw new IllegalArgumentException("Invalid active balances");
    }
    return new ChipEvaluation.Table(
        order.stream().filter(activeSet::contains).map(color -> seat(color, order)).toList(),
        balances, publicChipCount(req, "pot"));
  }

  private static int publicChipCount(Map<String, Object> values, String key) {
    if (!(values.get(key) instanceof Number number) || number.intValue() < 0
        || number.doubleValue() != number.intValue()) {
      throw new IllegalArgumentException("Invalid public chip count: " + key);
    }
    return number.intValue();
  }

  private static Map<String, Object> choose(
      Map<String, Object> req, List<String> order, Seat self, List<Card> hand, String phase, Long biddingDeadline) {
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("requestId", str(req, "requestId"));
    switch (phase) {
      case "bidding" -> {
        var active = strings(req.get("active"));
        var participants = active.stream().map(c -> seat(c, order)).toList();
        DealFormat format =
            "six-opening".equals(str(req, "format"))
                ? DealFormat.SIX_PLAYER_OPENING
                : DealFormat.FIVE_PLAYER_OPENING;
        BiddingState b =
            BiddingState.start(
                new DealParticipants(format, participants), seat(str(req, "opening"), order));
        for (var entry : auction(req, order)) {
          b = b.submit(entry);
        }
        out.put(
            "bidCeilings",
            new mighty.ai.bidding.BiddingHandEvaluator()
                .assess(mighty.ai.bidding.BiddingHand.from(hand)).stream()
                    .filter(mighty.ai.bidding.BidAssessment::canCompete)
                    .map(a -> Map.of("trump", trump(a.trump()), "points", a.ceilingPoints()))
                    .toList());
        var view = new BiddingView(
            self,
            hand,
            num(req, "score"),
            b,
            order.size() == 6 ? GameMode.SIX_PLAYER : GameMode.FIVE_PLAYER);
        BiddingAction a =
            biddingDeadline == null ? BID.choose(view) : BID.chooseUntil(view, biddingDeadline);
        if (a instanceof BidOffer offer) {
          out.put("type", "bid");
          out.put("points", offer.bid().points());
          out.put("trump", trump(offer.bid().trump()));
        } else {
          out.put("type", a instanceof DealMiss ? "dealMiss" : "pass");
        }
      }
      case "before" -> {
        if (hand.size() != 10 || new HashSet<>(hand).size() != 10) {
          throw new IllegalArgumentException("Expected 10 distinct cards before taking the kitty");
        }
        Bid current = contract(req.get("contract"));
        List<Bid> declarations = contractHistory(req);
        Bid award = declarations.get(0);
        Bid fifteenNoTrump = new Bid(15, Trump.NO_TRUMP);
        Bid selected =
            award.equals(fifteenNoTrump) && current.equals(fifteenNoTrump)
                ? POLICIES.preparation().beforeKittyContract(hand, award, current)
                : PreparationPlanner.beforePublicBid(
                        mighty.ai.bidding.BiddingHand.from(hand),
                        award,
                        current,
                        self,
                        auction(req, order))
                    .orElse(current);
        out.put("type", "contract");
        out.put("points", selected.points());
        out.put("trump", trump(selected.trump()));
      }
      case "discard" -> {
        List<Bid> declarations = contractHistory(req);
        out.put("type", "discard");
        var view = new DiscardView(self, contract(req.get("contract")), hand, auction(req, order),
            order.size() == 6 ? GameMode.SIX_PLAYER : GameMode.FIVE_PLAYER);
        var plan = POLICIES.preparation().choose(view, declarations.get(0), declarations);
        var beforeDiscard =
            PreparationDeclarations.discardDeclarations(view, declarations.get(0), declarations, plan);
        PREPARATIONS.remember(str(req, "roundId"), order, view, declarations, plan, beforeDiscard);
        out.put("cards", plan.discarded().stream().map(Card::toCode).toList());
        out.put(
            "declarations",
            beforeDiscard.stream()
                .map(b -> Map.of("points", b.points(), "trump", trump(b.trump())))
                .toList());
        out.put(
            "plannedContract",
            Map.of("points", plan.contract().points(), "trump", trump(plan.contract().trump())));
      }
      case "after" -> {
        Bid current = contract(req.get("contract"));
        List<Bid> declarations = contractHistory(req);
        var view = new FriendView(
            self, current, hand, cards(req.get("discarded")), declarations, auction(req, order));
        var resolution =
            PREPARATIONS.resume(str(req, "roundId"), order, view).orElseGet(
                () -> POLICIES.preparation().resolveContract(view, declarations.get(0), declarations));
        Bid selected = resolution.contract();
        out.put(
            "declarations",
            resolution.declarations().stream()
                .map(b -> Map.of("points", b.points(), "trump", trump(b.trump())))
                .toList());
        out.put("type", "contract");
        out.put("points", selected.points());
        out.put("trump", trump(selected.trump()));
      }
      case "friend" -> {
        var view = new FriendView(
            self, contract(req.get("contract")), hand, cards(req.get("discarded")),
            contractHistory(req), auction(req, order));
        var pending = PREPARATIONS.resume(str(req, "roundId"), order, view);
        if (pending.isPresent() && !pending.get().declarations().isEmpty()) {
          throw new IllegalArgumentException("프렌드를 정하기 전에 준비 계획의 공약을 적용해야 합니다.");
        }
        FriendSelection f = PREPARATIONS.promotionPlan(str(req, "roundId"), order, view)
            .or(() -> POLICIES.preparation().finalDevelopmentFriend(view).map(plan -> {
              var seen=new ArrayList<>(view.hand());seen.addAll(view.discardedCards());
              PREPARATIONS.remember(str(req,"roundId"),order,
                  new DiscardView(self,view.contract(),seen,view.auction()),view.contractHistory(),plan,List.of());
              return plan;
            }))
            .map(PreparationPlan::friend)
            .orElseGet(() -> FRIEND.choose(view));
        out.put("type", "friend");
        out.put(
            "friend",
            f instanceof CardFriend cf
                ? cf.card().toCode()
                : f == SpecialFriend.NONE ? "NONE" : "FIRST");
      }
      case "play" -> {
        var active = strings(req.get("active"));
        var table =
            new TableLayout(
                order.size() == 6 ? GameMode.SIX_PLAYER : GameMode.FIVE_PLAYER,
                order.stream().map(c -> seat(c, order)).toList());
        PlayOrder po =
            PlayOrder.from(table, new HashSet<>(active.stream().map(c -> seat(c, order)).toList()));
        List<PublicTrick> history = new ArrayList<>();
        for (Object raw : list(req.get("history"))) {
          var p = obj(raw);
          history.add(
              new PublicTrick(
                  new TrickNumber(num(p, "number")),
                  plays(p.get("plays"), order),
                  seat(str(p, "winner"), order)));
        }
        FriendStatus status =
            !str(req, "publicFriend").isBlank()
                ? new RevealedFriend(seat(str(req, "publicFriend"), order))
                : Boolean.TRUE.equals(req.get("friendResolved"))
                    ? NoFriend.INSTANCE
                    : UnrevealedFriend.INSTANCE;
        Seat declarer = seat(str(req, "declarer"), order);
        var bid = contract(req.get("contract"));
        var selectedFriend = selection(str(req, "friend"));
        var declarations = contractHistory(req);
        var publicBids = auction(req, order);
        var trick = plays(req.get("trick"), order);
        var buried = cards(req.get("discarded"));
        Optional<PreparationPlan> openingPlan = Optional.empty();
        boolean possibleLateToss = bid.trump() == Trump.NO_TRUMP
            && selectedFriend instanceof CardFriend card && card.card() instanceof StandardCard ace
            && ace.rank() == Rank.ACE && !ace.equals(Rules.mighty(Trump.NO_TRUMP));
        if (self.equals(declarer) && trick.isEmpty() && (history.size() <= 1 || possibleLateToss)) {
          var openingHand = new ArrayList<>(hand);
          history.stream().flatMap(t -> t.cards().stream()).filter(p -> p.seat().equals(self))
              .forEach(p -> openingHand.add(p.action().card()));
          if (openingHand.size() == 10) {
            openingPlan = PREPARATIONS.promotionPlan(str(req, "roundId"), order,
                new FriendView(self, bid, openingHand, buried, declarations, publicBids))
                .filter(plan -> plan.friend().equals(selectedFriend));
          }
        }
        var earlyPlan = history.size() <= 1 ? openingPlan : Optional.<PreparationPlan>empty();
        Optional<mighty.model.StandardCard> cachedLead = earlyPlan.flatMap(PreparationPlan::openingLead);
        if (self.equals(declarer) && history.isEmpty() && cachedLead.isEmpty()
            && mighty.ai.preparation.NoTrumpJokerOpening.requiresWinner(bid, selectedFriend)) {
          // Stateless friend requests have no pending discard plan. Match the
          // independent first winner returned by finalNoTrumpFriend.
          cachedLead = mighty.ai.preparation.NoTrumpJokerOpening.winner(hand, buried);
        }
        PrivateInfo info =
            self.equals(declarer)
                ? new DeclarerInfo(hand, buried, cachedLead,
                    earlyPlan.flatMap(PreparationPlan::secondLead),
                    openingPlan.flatMap(PreparationPlan::lateTossMain))
                : new NonDeclarerInfo(hand);
        if (!self.equals(declarer) && !list(req.get("discarded")).isEmpty()) {
          throw new IllegalArgumentException("Discarded cards are private to declarer");
        }
        View view =
            ObservationFactory.create(
                self,
                info,
                bid,
                selectedFriend,
                new Context(po, declarer, status, history, declarations, publicBids),
                trick);
        if (mighty.game.setting.SettingProof.canDeclare(view)) {
          out.put("type", "setting");
          break;
        }
        var decision = PLAY.recommend(view);
        Action a = decision.action();
        out.put("reason", decision.reason());
        out.put("type", "play");
        out.put("card", a.card().toCode());
        if (a instanceof JokerLead jl) {
          out.put("jokerSuit", String.valueOf(jl.declaredSuit().code()));
        }
        out.put("jokerCall", a instanceof StandardPlay sp && sp.call());
      }
      case "kill" -> {
        Set<Card> excluded = new HashSet<>(hand);
        excluded.addAll(cards(req.get("excluded")));
        Card chosen =
            DeckFactory.create().stream()
                .filter(c -> !excluded.contains(c))
                .findFirst()
                .orElseThrow();
        out.put("type", "kill");
        out.put("card", chosen.toCode());
      }
      case "bonus" -> {
        out.put("type", "bonus");
        out.put("amount", num(req, "pot") - mighty.game.round.RoundSettlement.friendPotShare(num(req, "pot")));
      }
      default -> throw new IllegalArgumentException("Unsupported phase");
    }
    return out;
  }

  public static void main(String[] args) throws Exception {
    BridgeHttpServer.start(args.length == 0 ? 18743 : Integer.parseInt(args[0]));
  }
}
