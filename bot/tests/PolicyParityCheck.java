package mighty.bridge;

import java.util.*;
import java.util.stream.IntStream;
import mighty.ai.AiPolicies;
import mighty.ai.preparation.PreparationPlan;
import mighty.data.CardParser;
import mighty.game.*;
import mighty.game.action.*;
import mighty.game.bidding.*;
import mighty.game.deal.*;
import mighty.game.friend.*;
import mighty.game.observation.*;
import mighty.game.trick.*;
import mighty.model.*;

/** 동일 관측에서 실제 테탑 변환과 로컬 공통 정책의 선택을 비교하는 연결 회귀 검사입니다. */
public final class PolicyParityCheck {

  private static final AiPolicies LOCAL = AiPolicies.current();

  private static List<Card> cards(String text) {
    return CardParser.parseList(text);
  }

  private static void require(boolean value) {
    if (!value) {
      throw new AssertionError("로컬과 테탑 정책의 선택이 다릅니다.");
    }
  }

  private static Map<String, Object> request(String phase, String hand) {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("requestId", "parity");
    req.put("phase", phase);
    req.put("self", "Red");
    req.put("hand", cards(hand).stream().map(Card::toCode).toList());
    req.put("order", List.of("Red", "Blue", "White", "Green", "Yellow"));
    req.put("active", req.get("order"));
    req.put("score", 40);
    req.put("contract", Map.of("points", 20, "trump", "N"));
    return req;
  }

  private static void verifyDiscardContractContext() {
    String hand = "SA D2 D6 D9 D10 DA H3 H6 H8 HJ HK C2 C7";
    var bid = new Bid(15, Trump.DIAMOND);
    var plan =
        LOCAL
            .preparation()
            .choose(new DiscardView(new Seat(0), bid, cards(hand)), bid, List.of(bid));
    var req = request("discard", hand);
    req.put("contract", Map.of("points", 15, "trump", "D"));
    req.put("contractHistory", List.of(req.get("contract")));
    var response = BotBridge.choose(req);
    require(
        response
            .get("plannedContract")
            .equals(
                Map.of(
                    "points",
                    plan.contract().points(),
                    "trump",
                    plan.contract().trump().name().substring(0, 1))));
    require(
        new HashSet<>((List<?>) response.get("cards"))
            .equals(new HashSet<>(plan.discarded().stream().map(Card::toCode).toList())));
  }

  private static Bid readBid(Object raw) {
    var value = mighty.data.Json.object(raw);
    return new Bid(
        ((Number) value.get("points")).intValue(),
        switch (value.get("trump").toString()) {
          case "S" -> Trump.SPADE;
          case "D" -> Trump.DIAMOND;
          case "H" -> Trump.HEART;
          case "C" -> Trump.CLUB;
          case "N" -> Trump.NO_TRUMP;
          default -> throw new AssertionError("검사 입력의 공약 문양 오류");
        });
  }

  private static String wireTrump(Trump trump) {
    return trump == Trump.NO_TRUMP ? "N" : trump.name().substring(0, 1);
  }

  private static void requireContract(Bid local, Map<String, Object> reply) {
    if (!"contract".equals(reply.get("type"))
        || !Integer.valueOf(local.points()).equals(reply.get("points"))
        || !wireTrump(local.trump()).equals(reply.get("trump"))) {
      throw new AssertionError("공약 연결 불일치: 엔진=" + local + ", 연결=" + reply);
    }
  }

  private static List<?> values(Map<String, Object> req, String field) {
    return (List<?>) req.getOrDefault(field, List.of());
  }

  private static List<Card> requestCards(Map<String, Object> req, String field) {
    return cards(
        values(req, field).stream()
            .map(Object::toString)
            .collect(java.util.stream.Collectors.joining(" ")));
  }

  private static Seat requestSeat(Map<String, Object> req, String color) {
    int index = values(req, "order").indexOf(color);
    if (index < 0) throw new AssertionError("검사 입력의 자리 오류: " + color);
    return new Seat(index);
  }

  private static List<Bid> requestContracts(Map<String, Object> req) {
    var history = values(req, "contractHistory").stream().map(PolicyParityCheck::readBid).toList();
    return history.isEmpty() ? List.of(readBid(req.get("contract"))) : history;
  }

  private static List<PublicBid> requestAuction(Map<String, Object> req) {
    return values(req, "auction").stream()
        .map(mighty.data.Json::object)
        .map(
            p ->
                new PublicBid(
                    requestSeat(req, p.get("color").toString()),
                    "pass".equals(p.get("type")) ? BidPass.INSTANCE : new BidOffer(readBid(p))))
        .toList();
  }

  private static FriendView directFriendView(Map<String, Object> req) {
    return new FriendView(
        requestSeat(req, req.get("self").toString()),
        readBid(req.get("contract")),
        requestCards(req, "hand"),
        requestCards(req, "discarded"),
        requestContracts(req),
        requestAuction(req));
  }

  private static void verifyAfterParity(Map<String, Object> req) {
    var view = directFriendView(req);
    var resolution =
        LOCAL
            .preparation()
            .resolveContract(view, view.contractHistory().get(0), view.contractHistory());
    var reply = BotBridge.choose(req);
    requireContract(resolution.contract(), reply);
    var expected =
        resolution.declarations().stream()
            .map(b -> Map.of("points", b.points(), "trump", wireTrump(b.trump())))
            .toList();
    require(expected.equals(reply.get("declarations")));
  }

  private static void verifyBeforeParity(Map<String, Object> req) {
    var hand = requestCards(req, "hand");
    var current = readBid(req.get("contract"));
    var award = requestContracts(req).get(0);
    var fifteen = new Bid(15, Trump.NO_TRUMP);
    var expected =
        award.equals(fifteen) && current.equals(fifteen)
            ? LOCAL.preparation().beforeKittyContract(hand, award, current)
            : mighty.ai.preparation.PreparationPlanner.beforePublicBid(
                    mighty.ai.bidding.BiddingHand.from(hand),
                    award,
                    current,
                    requestSeat(req, req.get("self").toString()),
                    requestAuction(req))
                .orElse(current);
    requireContract(expected, BotBridge.choose(req));
  }

  private static void verifyFriendParity(Map<String, Object> req) {
    var local = LOCAL.friend().choose(directFriendView(req));
    String expected =
        local instanceof CardFriend f
            ? f.card().toCode()
            : local == SpecialFriend.NONE ? "NONE" : "FIRST";
    var reply = BotBridge.choose(req);
    if (!"friend".equals(reply.get("type")) || !expected.equals(reply.get("friend")))
      throw new AssertionError("프렌드 연결 불일치: 엔진=" + expected + ", 연결=" + reply);
  }

  private static FriendSelection readFriend(String value) {
    return switch (value) {
      case "FIRST" -> SpecialFriend.FIRST_TRICK;
      case "NONE" -> SpecialFriend.NONE;
      default -> new CardFriend(CardParser.parse(value));
    };
  }

  private static List<PublicPlay> requestPlays(Map<String, Object> req, List<?> raw) {
    var result = new ArrayList<PublicPlay>();
    for (var item : raw) {
      var p = mighty.data.Json.object(item);
      var card = CardParser.parse(p.get("card").toString());
      Action action =
          card instanceof Joker
              ? result.isEmpty()
                  ? new JokerLead(Suit.parse(p.get("jokerSuit").toString().charAt(0)))
                  : new JokerFollow()
              : new StandardPlay((StandardCard) card, Boolean.TRUE.equals(p.get("jokerCall")));
      result.add(new PublicPlay(requestSeat(req, p.get("color").toString()), action));
    }
    return List.copyOf(result);
  }

  private static void verifyPlayParity(Map<String, Object> req) {
    var seats = IntStream.range(0, values(req, "order").size()).mapToObj(Seat::new).toList();
    var active = values(req, "active").stream().map(c -> requestSeat(req, c.toString())).toList();
    var order =
        PlayOrder.from(
            new TableLayout(seats.size() == 5 ? GameMode.FIVE_PLAYER : GameMode.SIX_PLAYER, seats),
            Set.copyOf(active));
    var self = requestSeat(req, req.get("self").toString());
    var declarer = requestSeat(req, req.get("declarer").toString());
    FriendStatus status =
        req.containsKey("publicFriend")
            ? new RevealedFriend(requestSeat(req, req.get("publicFriend").toString()))
            : Boolean.TRUE.equals(req.get("friendResolved"))
                ? NoFriend.INSTANCE
                : UnrevealedFriend.INSTANCE;
    var history =
        values(req, "history").stream()
            .map(mighty.data.Json::object)
            .map(
                t ->
                    new PublicTrick(
                        new TrickNumber(((Number) t.get("number")).intValue()),
                        requestPlays(req, (List<?>) t.get("plays")),
                        requestSeat(req, t.get("winner").toString())))
            .toList();
    PrivateInfo info =
        self.equals(declarer)
            ? new DeclarerInfo(requestCards(req, "hand"), requestCards(req, "discarded"))
            : new NonDeclarerInfo(requestCards(req, "hand"));
    var view =
        ObservationFactory.create(
            self,
            info,
            readBid(req.get("contract")),
            readFriend(req.get("friend").toString()),
            new Context(
                order, declarer, status, history, requestContracts(req), requestAuction(req)),
            requestPlays(req, values(req, "trick")));
    var reply = BotBridge.choose(req);
    if (mighty.game.setting.SettingProof.canDeclare(view)) {
      require("setting".equals(reply.get("type")));
      return;
    }
    var action = LOCAL.play().choose(view);
    String suit = action instanceof JokerLead j ? String.valueOf(j.declaredSuit().code()) : null;
    boolean call = action instanceof StandardPlay p && p.call();
    if (!"play".equals(reply.get("type"))
        || !action.card().toCode().equals(reply.get("card"))
        || !Objects.equals(suit, reply.get("jokerSuit"))
        || !Boolean.valueOf(call).equals(reply.get("jokerCall")))
      throw new AssertionError("플레이 연결 불일치: 엔진=" + action + ", 연결=" + reply);
  }

  private static void verifyBiddingParity(Map<String, Object> req) {
    var format =
        "six-opening".equals(req.get("format"))
            ? DealFormat.SIX_PLAYER_OPENING
            : DealFormat.FIVE_PLAYER_OPENING;
    var active = values(req, "active").stream().map(c -> requestSeat(req, c.toString())).toList();
    var auction =
        BiddingState.start(
            new DealParticipants(format, active), requestSeat(req, req.get("opening").toString()));
    for (var bid : requestAuction(req)) auction = auction.submit(bid);
    var view =
        new BiddingView(
            requestSeat(req, req.get("self").toString()),
            requestCards(req, "hand"),
            ((Number) req.get("score")).intValue(),
            auction,
            values(req, "order").size() == 5 ? GameMode.FIVE_PLAYER : GameMode.SIX_PLAYER);
    // 최초 시간 제한 반환 대신 같은 입력의 연결을 비교하도록 공유 표본을 준비합니다.
    LOCAL.bidding().choose(view);
    var expected = LOCAL.bidding().choose(view);
    var reply = BotBridge.choose(req);
    if (expected instanceof BidOffer offer) {
      require(
          "bid".equals(reply.get("type"))
              && Integer.valueOf(offer.bid().points()).equals(reply.get("points"))
              && wireTrump(offer.bid().trump()).equals(reply.get("trump")));
    } else require((expected instanceof DealMiss ? "dealMiss" : "pass").equals(reply.get("type")));
  }

  private static void verifyMismatchDetection() {
    var fixture = new Bid(16, Trump.DIAMOND);
    requireContract(fixture, Map.of("type", "contract", "points", 16, "trump", "D"));
    boolean rejected = false;
    try {
      requireContract(fixture, Map.of("type", "contract", "points", 17, "trump", "D"));
    } catch (AssertionError expected) {
      rejected = true;
    }
    require(rejected);
  }

  public static void main(String[] args) {
    verifyMismatchDetection();
    verifyPublicChipSnapshot();
    verifyPreparedContractHandoff();
    verifyNoTrumpConnectionPlan();
    verifyDevelopmentFriendHandoff();
    verifyDiscardContractContext();
    var contested = request("before", "JK SK S5 S3 D10 HA HK HQ H2 CK");
    contested.put("contract", Map.of("points", 17, "trump", "N"));
    verifyBeforeParity(contested);
    var support = request("friend", "SA SK S5 S3 HA HK HQ H2 JK C2");
    support.put("contract", Map.of("points", 17, "trump", "N"));
    support.put("discarded", List.of("D10", "D2", "D3"));
    verifyFriendParity(support);
    support.put(
        "auction", List.of(Map.of("color", "Blue", "type", "bid", "points", 16, "trump", "C")));
    verifyFriendParity(support);
    var before = request("before", "SA SJ S8 S3 DJ D5 D4 D2 H10 C4");
    before.put("contract", Map.of("points", 15, "trump", "N"));
    verifyBeforeParity(before);
    before.put("contract", Map.of("points", 16, "trump", "N"));
    verifyBeforeParity(before);
    String hand = "SK SQ SJ S7 S6 S2 DA CA C2 JK";
    String buried = "H9 H8 H4";
    Bid contract = new Bid(20, Trump.NO_TRUMP);
    var req = request("discard", hand + " " + buried);
    Set<String> expectedDiscards =
        new HashSet<>(
            LOCAL
                .preparation()
                .choose(new DiscardView(new Seat(0), contract, cards(hand + " " + buried)))
                .discarded()
                .stream()
                .map(Card::toCode)
                .toList());
    var discardReply = BotBridge.choose(req);
    require(expectedDiscards.equals(new HashSet<>((List<?>) discardReply.get("cards"))));
    // 추천 버림이 달라져도 다음 요청에는 실제로 선택한 열 장과 공개 공약 이력을 보냅니다.
    var keptCards =
        cards(hand + " " + buried).stream()
            .filter(card -> !expectedDiscards.contains(card.toCode()))
            .toList();
    hand = keptCards.stream().map(Card::toCode).collect(java.util.stream.Collectors.joining(" "));
    buried = expectedDiscards.stream().sorted().collect(java.util.stream.Collectors.joining(" "));
    var wireHistory = new ArrayList<Object>();
    wireHistory.add(req.get("contract"));
    wireHistory.addAll((List<?>) discardReply.get("declarations"));
    req = request("after", hand);
    req.put("discarded", cards(buried).stream().map(Card::toCode).toList());
    req.put("contractHistory", wireHistory);
    req.put("contract", wireHistory.get(wireHistory.size() - 1));
    var contractReply = BotBridge.choose(req);
    wireHistory.addAll((List<?>) contractReply.get("declarations"));
    req = request("friend", hand);
    req.put("contractHistory", wireHistory);
    req.put("contract", wireHistory.get(wireHistory.size() - 1));
    req.put("discarded", cards(buried).stream().map(Card::toCode).toList());
    FriendSelection selected =
        LOCAL.friend().choose(new FriendView(new Seat(0), contract, cards(hand), cards(buried)));
    require(
        selected instanceof CardFriend cf
            && cf.card().toCode().equals(BotBridge.choose(req).get("friend")));
    List<Seat> seats = IntStream.range(0, 5).mapToObj(Seat::new).toList();
    var order = PlayOrder.from(new TableLayout(GameMode.FIVE_PLAYER, seats), new HashSet<>(seats));
    req = request("play", hand);
    req.put("discarded", cards(buried).stream().map(Card::toCode).toList());
    req.put("declarer", "Red");
    req.put("friend", "SA");
    req.put("history", List.of());
    req.put("trick", List.of());
    View view =
        ObservationFactory.create(
            new Seat(0),
            new DeclarerInfo(cards(hand), cards(buried)),
            contract,
            new CardFriend(CardParser.parse("SA")),
            new Context(order, new Seat(0), UnrevealedFriend.INSTANCE, List.of()),
            List.of());
    String localCard = LOCAL.play().choose(view).card().toCode();
    // 구체적인 초구 전략은 별도 검사에서 다루고 여기서는 두 실행 경로의 일치를 확인합니다.
    require(localCard.equals(BotBridge.choose(req).get("card")));
    String bidHand = "SA SK SJ S7 S2 DQ D10 H5 C10 C5";
    req = request("bidding", bidHand);
    req.put("self", "Blue");
    req.put("opening", "Red");
    req.put("auction", List.of(Map.of("color", "Red", "type", "bid", "points", 15, "trump", "H")));
    var bidding =
        BiddingState.start(new DealParticipants(DealFormat.FIVE_PLAYER_OPENING, seats), new Seat(0))
            .submit(new PublicBid(new Seat(0), new BidOffer(new Bid(15, Trump.HEART))));
    var bidView = new BiddingView(new Seat(1), cards(bidHand), 40, bidding);
    // 입력 변환 비교 전에 공통 표본 캐시를 준비합니다. 최초 계산의 제한시간 반환은 별도 비딩 검사 대상입니다.
    LOCAL.bidding().choose(bidView);
    var localBid = LOCAL.bidding().choose(bidView);
    var response = BotBridge.choose(req);
    // 플레이 평가의 변경이 가상 정산과 비딩에 전달될 수 있습니다. 과거의 고정 공약이 아닌 경로 일치를 검사합니다.
    if (localBid instanceof BidOffer offer) {
      require(
          response.get("type").equals("bid")
              && response.get("points").equals(offer.bid().points())
              && response
                  .get("trump")
                  .equals(
                      offer.bid().trump() == Trump.NO_TRUMP
                          ? "N"
                          : offer.bid().trump().name().substring(0, 1)));
    } else {
      require(response.get("type").equals("pass"));
    }
    // 공개 공약 변경을 보낸 경우와 누락한 경우를 구분합니다.
    req = request("play", "SK SQ HK H5 C10 C6 D2 D3 D4");
    req.put("self", "Blue");
    req.put("declarer", "Red");
    req.put("friend", "SA");
    req.put("publicFriend", "Blue");
    List<Map<String, Object>> row = new ArrayList<>();
    String[] colors = {"Red", "Blue", "White", "Green", "Yellow"};
    String[] codes = {"C2", "SA", "C3", "C4", "C5"};
    for (int index = 0; index < 5; index++) {
      row.add(Map.of("color", colors[index], "card", codes[index]));
    }
    req.put("history", List.of(Map.of("number", 1, "winner", "Blue", "plays", row)));
    req.put("trick", List.of());
    req.put(
        "contractHistory",
        List.of(Map.of("points", 20, "trump", "H"), Map.of("points", 20, "trump", "N")));
    verifyPlayParity(req);
    String prepared = "D3 D6 D7 D8 D9 DJ DQ C6 CA JK";
    req = request("after", prepared);
    req.put("contract", Map.of("points", 16, "trump", "D"));
    req.put("contractHistory", List.of(Map.of("points", 16, "trump", "D")));
    req.put("discarded", cards("H2 H4 S2").stream().map(Card::toCode).toList());
    var finalBid =
        LOCAL
            .preparation()
            .finalContract(
                new FriendView(
                    new Seat(0), new Bid(16, Trump.DIAMOND), cards(prepared), cards("H2 H4 S2")),
                new Bid(16, Trump.DIAMOND));
    var finalResponse = BotBridge.choose(req);
    requireContract(finalBid, finalResponse);
    req = request("bidding", "SA S2 D2 D3 D4 H2 H3 H4 C2 C3");
    req.put("opening", "Red");
    req.put("auction", List.of());
    verifyBiddingParity(req);
    req = request("bidding", "SA S2 D2 D3 H2 H3 C2 C3");
    req.put("opening", "Red");
    req.put("auction", List.of());
    req.put("format", "six-opening");
    req.put("order", List.of("Red", "Blue", "Purple", "White", "Green", "Yellow"));
    req.put("active", req.get("order"));
    require(!BotBridge.choose(req).get("type").equals("dealMiss"));
    req = request("bidding", "SA S2 D2 D3 D4 H2 H3 H4 C2 C3");
    req.put("opening", "Red");
    req.put("auction", List.of());
    req.put("format", "five");
    req.put("order", List.of("Red", "Blue", "Purple", "White", "Green", "Yellow"));
    req.put("active", List.of("Red", "Blue", "White", "Green", "Yellow"));
    require(!BotBridge.choose(req).get("type").equals("dealMiss"));
    // 새 운영 평가가 테탑 변환 뒤에도 같은 공약·프렌드를 선택하는지 확인합니다.
    String[] planHands = {"H2 H3 H4 H6 H7 HJ HK HA D6 SA", "SJ SQ SK SA D8 DJ DQ DK CK CA"};
    for (int index = 0; index < planHands.length; index++) {
      req = request("after", planHands[index]);
      req.put("contract", Map.of("points", 16, "trump", index == 0 ? "H" : "D"));
      req.put("contractHistory", List.of(req.get("contract")));
      req.put("discarded", cards("C2 H5 H8").stream().map(Card::toCode).toList());
      verifyAfterParity(req);
    }
    req = request("friend", planHands[1]);
    req.put("contract", Map.of("points", 17, "trump", "N"));
    req.put("discarded", cards("C2 H5 H8").stream().map(Card::toCode).toList());
    verifyFriendParity(req);
    req = request("play", "SA CA D6 D3 H5 HQ D10 DJ C2 HJ");
    req.put("self", "Blue");
    req.put("declarer", "Red");
    req.put("friend", "SA");
    req.put("history", List.of());
    req.put("trick", List.of(Map.of("color", "Red", "card", "C5")));
    // 일반 카드와 특수 카드의 실제 선택을 공통 엔진과 비교합니다.
    verifyPlayParity(req);
    req = request("play", "SQ S2 H2 H3 H4 D2 D3 D4 C2 C3");
    req.put("contract", Map.of("points", 17, "trump", "H"));
    req.put("self", "Blue");
    req.put("declarer", "Red");
    req.put("friend", "JK");
    req.put("history", List.of());
    req.put("trick", List.of(Map.of("color", "Red", "card", "SK")));
    verifyPlayParity(req);
    req = request("after", "S4 SJ SQ SK C3 C4 C8 C9 CK CA");
    req.put("contract", Map.of("points", 16, "trump", "C"));
    req.put("contractHistory", List.of(req.get("contract")));
    req.put("discarded", cards("D2 D3 D4").stream().map(Card::toCode).toList());
    verifyAfterParity(req);
    req = request("play", "HK H2 JK D2 D3 C2 C3 S2 S3 S4");
    req.put("contract", Map.of("points", 17, "trump", "N"));
    req.put("self", "Blue");
    req.put("declarer", "Red");
    req.put("friend", "JK");
    req.put("history", List.of());
    req.put("trick", List.of(Map.of("color", "Red", "card", "HA")));
    verifyPlayParity(req);
    req = request("play", "HQ H2 C2 C3 C4 S2 S3 S4 D2 D3");
    req.put("contract", Map.of("points", 16, "trump", "D"));
    req.put("self", "Blue");
    req.put("declarer", "Red");
    req.put("friend", "HA");
    req.put("history", List.of());
    req.put("trick", List.of(Map.of("color", "Red", "card", "HK")));
    verifyPlayParity(req);
    List<Map<String, Object>> supportHistory = new ArrayList<>();
    String[][] supportCards = {{"DA", "D2", "D3", "D4", "D5"}, {"H2", "SA", "H5", "H6", "HA"}};
    for (int index = 0; index < 2; index++) {
      List<Map<String, Object>> plays = new ArrayList<>();
      for (int seat = 0; seat < 5; seat++) {
        plays.add(Map.of("color", colors[seat], "card", supportCards[index][seat]));
      }
      supportHistory.add(
          Map.of("number", index + 1, "winner", index == 0 ? "Red" : "Blue", "plays", plays));
    }
    req = request("play", "D6 H10 HJ S2 S3 C2 C3 C4");
    req.put("contract", Map.of("points", 17, "trump", "N"));
    req.put("self", "Blue");
    req.put("declarer", "Red");
    req.put("friend", "SA");
    req.put("publicFriend", "Blue");
    req.put("history", supportHistory);
    req.put("trick", List.of());
    verifyPlayParity(req);
    req = request("play", "SK D3 D6 DK C6 C7 CQ CK CA JK");
    req.put("contract", Map.of("points", 15, "trump", "N"));
    req.put("declarer", "Red");
    req.put("friend", "SA");
    req.put("discarded", cards("H2 H3 H4").stream().map(Card::toCode).toList());
    req.put("history", List.of());
    req.put("trick", List.of());
    verifyPlayParity(req);
    req = request("play", "SA HA H2 D2 D3 D4 C2 C3 S2 S3");
    req.put("contract", Map.of("points", 16, "trump", "D"));
    req.put("self", "Blue");
    req.put("declarer", "Red");
    req.put("friend", "SA");
    req.put("history", List.of());
    req.put("trick", List.of(Map.of("color", "Red", "card", "H3")));
    verifyPlayParity(req);
    req = request("play", "DQ D3 D4 C2 C3 C4 S2 S3 H2 H3");
    req.put("contract", Map.of("points", 16, "trump", "H"));
    req.put("self", "White");
    req.put("declarer", "Red");
    req.put("friend", "SA");
    req.put("history", List.of());
    req.put(
        "trick",
        List.of(Map.of("color", "Red", "card", "D2"), Map.of("color", "Blue", "card", "DJ")));
    verifyPlayParity(req);
    req = request("play", "HA H3 H4 D2 D3 D4 S2 S3 C6");
    req.put("contract", Map.of("points", 16, "trump", "H"));
    req.put("self", "Green");
    req.put("declarer", "White");
    req.put("friend", "SA");
    req.put("publicFriend", "Red");
    req.put(
        "history",
        List.of(
            Map.of(
                "number",
                1,
                "winner",
                "Red",
                "plays",
                List.of(
                    Map.of("color", "White", "card", "C2"),
                    Map.of("color", "Green", "card", "C3"),
                    Map.of("color", "Yellow", "card", "C4"),
                    Map.of("color", "Red", "card", "SA"),
                    Map.of("color", "Blue", "card", "C5")))));
    req.put(
        "trick",
        List.of(
            Map.of("color", "Red", "card", "H10"),
            Map.of("color", "Blue", "card", "H2"),
            Map.of("color", "White", "card", "HK")));
    verifyPlayParity(req);
    // 기루 요청과 특수 카드 응답의 입력 변환을 비교합니다.
    req = request("play", "JK D2 D3 D4 D5 H2 H6 C6 S2");
    req.put("contract", Map.of("points", 16, "trump", "D"));
    req.put("self", "Blue");
    req.put("declarer", "Red");
    req.put("friend", "JK");
    req.put(
        "history",
        List.of(
            Map.of(
                "number",
                1,
                "winner",
                "Red",
                "plays",
                List.of(
                    Map.of("color", "Red", "card", "CA"),
                    Map.of("color", "Blue", "card", "C2"),
                    Map.of("color", "White", "card", "C3"),
                    Map.of("color", "Green", "card", "C4"),
                    Map.of("color", "Yellow", "card", "C5")))));
    req.put("trick", List.of(Map.of("color", "Red", "card", "DJ")));
    verifyPlayParity(req);
    // 공개 공약 이력을 보낸 프렌드 반환을 공통 엔진과 비교합니다.
    req = request("play", "D2 D4 D10 C2 C3 C4 H2 H3 S6");
    req.put("contract", Map.of("points", 20, "trump", "N"));
    req.put(
        "contractHistory",
        List.of(Map.of("points", 20, "trump", "D"), Map.of("points", 20, "trump", "N")));
    req.put("self", "Blue");
    req.put("declarer", "Red");
    req.put("friend", "SK");
    req.put("publicFriend", "Blue");
    req.put(
        "history",
        List.of(
            Map.of(
                "number",
                1,
                "winner",
                "Blue",
                "plays",
                List.of(
                    Map.of("color", "Red", "card", "S2"),
                    Map.of("color", "Blue", "card", "SK"),
                    Map.of("color", "White", "card", "S3"),
                    Map.of("color", "Green", "card", "S4"),
                    Map.of("color", "Yellow", "card", "S5")))));
    req.put("trick", List.of());
    verifyPlayParity(req);
    System.out.println(
        "PASS: shared bidding/discard/friend/play policies, current declarer opening, public"
            + " contract history");
  }

  private static void verifyPublicChipSnapshot() {
    var req = request("bidding", "SA SJ S8 S3 DJ D5 D4 D2 H10 C4");
    var order = List.of("Red", "Blue", "White", "Green", "Yellow");
    req.put("opening", "Red");
    req.put("balances", Map.of("Red", 40, "Blue", 2, "White", 36, "Green", 70, "Yellow", 42));
    req.put("pot", 10);
    var table = BotBridge.publicChips(req, order);
    require(table.balances().get(new Seat(1)) == 2 && table.pot() == 10);
    require("bid".equals(BotBridge.choose(req).get("type")));
    require(mighty.game.round.ChipEvaluation.current() == null);
    req.remove("pot");
    try {
      BotBridge.choose(req);
      throw new AssertionError("Missing deal-miss pot was accepted");
    } catch (IllegalArgumentException expected) {
      require(expected.getMessage().equals("Invalid public balance snapshot"));
    }
    System.out.println("Public chip snapshot: 1 passed.");
  }

  private static void verifyDevelopmentFriendHandoff() {
    var req=request("friend","D9 D5 SA HK DA D4 D7 DQ H4 D2");
    req.put("roundId","d19-stateless-friend");
    req.put("contract",Map.of("points",16,"trump","D"));
    req.put("discarded",List.of("C9","CJ","CQ"));
    req.put("auction",List.of(Map.of("color","Red","type","bid","points",16,"trump","D")));
    var pick=BotBridge.choose(req);
    require(Set.of("FIRST","JK","HA").contains(pick.get("friend")));
    req.put("phase","play");req.put("declarer","Red");
    req.put("friend",pick.get("friend"));req.put("history",List.of());req.put("trick",List.of());
    var play=BotBridge.choose(req);
    require("H4".equals(play.get("card")));
  }
  private static void verifyPreparedContractHandoff() {
    var self = new Seat(0);
    var order = List.of("Red", "Blue", "White", "Green", "Yellow");
    var hand = cards("SA S7 S8 D5 D7 DA H6 H7 H8 HJ HQ CA C4");
    var buried = cards("S7 S8 D5");
    var kept = new ArrayList<>(hand);
    kept.removeAll(buried);
    var fifteen = new Bid(15, Trump.NO_TRUMP);
    var hearts = new Bid(17, Trump.HEART);
    var spades = new Bid(20, Trump.SPADE);
    var full = new Bid(20, Trump.NO_TRUMP);
    var clubs = new Bid(16, Trump.CLUB);
    for (var sequence :
        List.of(
            List.of(fifteen, hearts),
            List.of(fifteen, spades, full),
            List.of(clubs),
            List.of(clubs, new Bid(18, Trump.DIAMOND)))) {
      var plans = new BridgePreparationPlans(LOCAL.preparation());
      var award = sequence.get(0);
      var chosen = sequence.get(sequence.size() - 1);
      var remaining = sequence.subList(1, sequence.size());
      var plan = new PreparationPlan(chosen, buried, SpecialFriend.FIRST_TRICK, "");
      var shown = List.of(award);
      var after = new FriendView(self, award, kept, buried, shown);
      plans.remember("table-1", order, new DiscardView(self, award, hand), shown, plan, remaining);
      var resumed = plans.resume("table-1", order, after).orElseThrow();
      require(resumed.contract().equals(chosen));
      require(resumed.declarations().stream().limit(remaining.size()).toList().equals(remaining));
      require(plans.resume("table-1", order, after).orElseThrow().equals(resumed));
      require(plans.resume("other-table", order, after).isEmpty());
      var seats = java.util.stream.IntStream.range(0, 5).mapToObj(Seat::new).toList();
      var balances = Map.of(self, 60, seats.get(1), 2, seats.get(2), 40,
          seats.get(3), 43, seats.get(4), 45);
      var table = new mighty.game.round.ChipEvaluation.Table(seats, balances, 10);
      try (var scope = mighty.game.round.ChipEvaluation.bind(table, self)) {
        require(plans.resume("table-1", order, after).isEmpty());
        plans.remember("table-1", order, new DiscardView(self, award, hand), shown, plan, remaining);
        require(plans.resume("table-1", order, after).orElseThrow().equals(resumed));
        var transferred = new java.util.HashMap<>(balances);
        transferred.put(seats.get(1), 40);
        transferred.put(seats.get(2), 2);
        try (var changed = mighty.game.round.ChipEvaluation.bind(
            new mighty.game.round.ChipEvaluation.Table(seats, transferred, 10), self)) {
          require(plans.resume("table-1", order, after).isEmpty());
        }
      }
      var published = new ArrayList<>(shown);
      published.addAll(resumed.declarations());
      var alreadyApplied = new FriendView(self, chosen, kept, buried, published);
      require(
          plans.resume("table-1", order, alreadyApplied).orElseThrow().declarations().isEmpty());
      if (remaining.size() > 1) {
        var halfway =
            new FriendView(self, remaining.get(0), kept, buried, List.of(award, remaining.get(0)));
        require(
            plans
                .resume("table-1", order, halfway)
                .orElseThrow()
                .declarations()
                .equals(resumed.declarations().subList(1, resumed.declarations().size())));
      }
      var otherBuried = cards("S7 S8 D7");
      var otherKept = new ArrayList<>(hand);
      otherKept.removeAll(otherBuried);
      try {
        plans.resume("table-1", order, new FriendView(self, award, otherKept, otherBuried, shown));
        throw new AssertionError("계획과 다른 버림을 허용했습니다.");
      } catch (IllegalArgumentException expected) {
        require(expected.getMessage().contains("버림"));
      }
    }
  }

  /** 같은 공개 공약에서 프렌드 지정과 초구가 공통 계획을 따르는지 확인합니다. */
  private static void verifyNoTrumpConnectionPlan() {
    String hand = "S7 SA D2 DK C3 C4 CQ CK CA JK";
    String buried = "H3 H4 HQ";
    var wireBids = List.of(Map.of("points", 20, "trump", "C"), Map.of("points", 20, "trump", "N"));
    var bids = List.of(new Bid(20, Trump.CLUB), new Bid(20, Trump.NO_TRUMP));
    var req = request("friend", hand);
    req.put("discarded", cards(buried).stream().map(Card::toCode).toList());
    req.put("contractHistory", wireBids);
    var local =
        LOCAL
            .friend()
            .choose(new FriendView(new Seat(0), bids.get(1), cards(hand), cards(buried), bids));
    verifyFriendParity(req);
    req.put("phase", "play");
    req.put("declarer", "Red");
    req.put(
        "friend",
        local instanceof CardFriend f
            ? f.card().toCode()
            : local == SpecialFriend.NONE ? "NONE" : "FIRST");
    req.put("history", List.of());
    req.put("trick", List.of());
    verifyPlayParity(req);
  }
}
