# F02 diagnostic: first-trick winner before a no-trump Joker partnership

F02 accepts a legal first lead backed by only the declarer's retained hand and known discard. A still-external Mighty can beat any ordinary NT lead; a first-trick Joker is inactive. When all higher cards in the led suit are held or buried and Mighty is controlled, the opening is a winner without anyone's help. The rule therefore preserves good ordinary top -> Joker call routes, but excludes the older deliberately vulnerable Mighty-draw Joker routes by default. Original Mighty-draw assertions are still tested with F02 explicitly disabled. This is a personal strategy boundary, not a change to legal card rules.

The former 98170005 plan was admitted by the no-trump candidate explorer (non-top Joker-friend preparation), was used by the existing settlement comparison, and was carried into first lead. The ON candidate ranking sees FIRST_TRICK and other legal support routes instead. A Joker friend that passes the new test still has to compete against these options. The eventual winner need not score better on every particular allocation.

## Exact 98170005

Same 16NT forced auction as the archived independent experiment. Before draw C8 C4 S4 H4 D4 HJ H10 C2 SA H3; kitty D6 D9 S10; 40 chips each and no pot. In the following full-trick archive, seats precede the cards; the last arrow denotes the trick winner. Live preparation is used in all runs; play uses either the contract-trial path or the live path.

~~~~
F02 seed=98170005 live=false enabled=false bids=[Bid[points=16, trump=NO_TRUMP]] kitty=[D6, D9, S10] buried=[C2, C4, S10] friend=CardFriend[card=JK] points=6 actual=-60
1 0:H3 1:HQ 2:H6 3:D3 4:H5 -> 1
2 1:H2 2:JK 3:D5 4:H7 0:H10 -> 2
3 2:HK 3:D7 4:D8 0:SA 1:H8 -> 0
4 0:S4 1:S7 2:D2 3:SJ 4:S5 -> 3
5 3:C10 4:C5 0:C8 1:C9 2:CQ -> 2
6 2:C3 3:C7 4:C6 0:D4 1:D10 -> 3
7 3:DA 4:SQ 0:D6 1:HA 2:DJ -> 3
8 3:CA 4:S6 0:D9 1:H9 2:CJ -> 3
9 3:CK 4:S8 0:H4 1:S2 2:DQ -> 3
10 3:S3 4:SK 0:HJ 1:S9 2:DK -> 4
~~~~

~~~~
F02 seed=98170005 live=false enabled=true bids=[Bid[points=16, trump=NO_TRUMP]] kitty=[D6, D9, S10] buried=[H10, S10, HJ] friend=FIRST_TRICK points=8 actual=-32
1 0:C2 1:C9 2:CQ 3:CA 4:C5 -> 3
2 3:DA 4:D8 0:D4 1:D10 2:JK -> 2
3 2:DK 3:D3 4:S5 0:SA 1:S2 -> 0
4 0:S4 1:S7 2:D2 3:S3 4:S6 -> 1
5 1:HQ 2:HK 3:D5 4:H5 0:H3 -> 2
6 2:DQ 3:D7 4:C6 0:D6 1:HA -> 2
7 2:DJ 3:C7 4:H7 0:D9 1:S9 -> 2
8 2:C3 3:CK 4:S8 0:C4 1:H2 -> 3
9 3:C10 4:SQ 0:C8 1:H8 2:CJ -> 2
10 2:H6 3:SJ 4:SK 0:H4 1:H9 -> 1
~~~~

~~~~
F02 seed=98170005 live=true enabled=false bids=[Bid[points=16, trump=NO_TRUMP]] kitty=[D6, D9, S10] buried=[C2, C4, S10] friend=CardFriend[card=JK] points=9 actual=-28
1 0:H3 1:HQ 2:H6 3:D3 4:H5 -> 1
2 1:H2 2:JK 3:D5 4:H7 0:H10 -> 2
3 2:HK 3:D7 4:D8 0:SA 1:H8 -> 0
4 0:S4 1:S7 2:D2 3:SJ 4:S5 -> 3
5 3:CK 4:C5 0:C8 1:C9 2:C3 -> 3
6 3:DA 4:SQ 0:D4 1:D10 2:DJ -> 3
7 3:C10 4:C6 0:D6 1:S2 2:CQ -> 2
8 2:DK 3:S3 4:S6 0:D9 1:S9 -> 2
9 2:DQ 3:C7 4:S8 0:HJ 1:H9 -> 2
10 2:CJ 3:CA 4:SK 0:H4 1:HA -> 3
~~~~

~~~~
F02 seed=98170005 live=true enabled=true bids=[Bid[points=16, trump=NO_TRUMP]] kitty=[D6, D9, S10] buried=[H10, S10, HJ] friend=FIRST_TRICK points=8 actual=-32
1 0:C2 1:C9 2:CQ 3:CA 4:C5 -> 3
2 3:DA 4:D8 0:D4 1:D10 2:JK -> 2
3 2:DK 3:D3 4:S5 0:SA 1:S2 -> 0
4 0:S4 1:S7 2:D2 3:S3 4:S6 -> 1
5 1:HQ 2:HK 3:D5 4:H5 0:H3 -> 2
6 2:DJ 3:D7 4:C6 0:D6 1:HA -> 2
7 2:DQ 3:C7 4:H7 0:D9 1:S9 -> 2
8 2:C3 3:CK 4:S8 0:C4 1:H2 -> 3
9 3:C10 4:SQ 0:C8 1:H8 2:CJ -> 2
10 2:H6 3:SJ 4:SK 0:H4 1:H9 -> 1
~~~~

## Fresh paired diagnostic

Fresh forced 16NT nominal awards: 12 hand/draw pairs from independent seeds, selected prospectively for known Mighty and outside Joker after the draw. Live preparation can switch to a suited contract. Using contract-trial play, 6 pairs changed their resulting observations, from -48 to 30 total immediate chips. This is a deliberately selected stress group, not a population win-rate estimate. Retained Joker routes with normal winning openers remained available; suited JK is out of scope. A changed case can lose chips (for example 116170047, -20 to -24).

Fields: seed, seen cards, OFF friend/first lead/chips, ON friend/first lead/chips/final bid, changed replay.

~~~~
FRESH	116170005	[HK, HQ, S4, H2, H8, D2, S10, CA, D9, DA, SA, C4, S8]	CardFriend[card=JK]	CA	-8	CardFriend[card=JK]	CA	-8	Bid[points=16, trump=NO_TRUMP]	false
FRESH	116170022	[C4, D2, H4, H9, D6, H6, SA, H10, S9, H5, D9, CJ, D5]	CardFriend[card=JK]	S9	16	CardFriend[card=JK]	S9	16	Bid[points=17, trump=HEART]	false
FRESH	116170032	[SK, C2, D3, H2, DK, D5, HK, H5, S5, S9, SA, SJ, S4]	CardFriend[card=JK]	D3	-60	CardFriend[card=DA]	H5	-2	Bid[points=18, trump=SPADE]	true
FRESH	116170047	[C3, D9, DQ, C2, SA, HJ, S8, SQ, D8, S7, H3, H4, D3]	CardFriend[card=JK]	D3	-20	FIRST_TRICK	C2	-24	Bid[points=16, trump=NO_TRUMP]	true
FRESH	116170052	[S6, SA, CQ, DK, C3, S9, C2, D10, CK, CJ, HA, HQ, D4]	FIRST_TRICK	D4	-6	CardFriend[card=JK]	D4	18	Bid[points=17, trump=CLUB]	true
FRESH	116170053	[C8, C2, D8, C9, DA, S3, S6, DQ, C3, H5, SA, C6, H7]	CardFriend[card=JK]	SA	-14	CardFriend[card=JK]	SA	-14	Bid[points=18, trump=CLUB]	false
FRESH	116170056	[SA, SK, H4, H5, SQ, H7, DJ, S4, S5, HK, S10, HJ, DK]	CardFriend[card=JK]	SK	-12	CardFriend[card=JK]	SK	-16	Bid[points=17, trump=NO_TRUMP]	true
FRESH	116170058	[S4, C6, S9, C3, D4, S2, DK, SA, DJ, CA, HQ, DQ, C9]	CardFriend[card=JK]	DK	-16	CardFriend[card=JK]	DK	-16	Bid[points=18, trump=CLUB]	false
FRESH	116170061	[D2, S2, SK, SA, D7, D8, CA, CK, C5, SQ, H5, C6, CQ]	CardFriend[card=JK]	S2	44	CardFriend[card=JK]	SK	40	Bid[points=16, trump=NO_TRUMP]	true
FRESH	116170071	[HQ, D10, SJ, S10, DJ, SA, D6, D8, C8, D4, S5, S6, D5]	CardFriend[card=JK]	S5	20	CardFriend[card=JK]	S5	20	Bid[points=17, trump=DIAMOND]	false
FRESH	116170073	[HK, S4, H5, H3, S6, DJ, SA, C8, D6, SQ, DQ, D5, S5]	CardFriend[card=JK]	S4	-32	FIRST_TRICK	H3	-24	Bid[points=16, trump=NO_TRUMP]	true
FRESH	116170077	[D4, D6, CK, C5, DJ, S6, C2, C6, DA, D7, C8, C7, SA]	CardFriend[card=JK]	DA	40	CardFriend[card=JK]	DA	40	Bid[points=16, trump=NO_TRUMP]	false
~~~~
