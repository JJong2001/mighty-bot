# F08 — unsafe side-point donation to unresolved declarer trump

User report: declarer led H9 as trump, H10 through HA had not appeared, and
the immediately following void friend discarded a point from another suit.
The user explicitly clarified this is ordinary trump operation, not D18.
Exact original hand and history are unavailable. The replay is synthesized
from the confirmed public conditions, not claimed to be the original game.

## Cause and repair

In three legal reconstructed deals the ordinary friend policy initially chose
a low discard, but `CardResources.preserveDiscardControls` selected an honor
to preserve later control. `PointExposurePlan.allows` guarded against some Joker
threats but not a still-live higher ordinary trump. Earlier
`FriendRiskSupport.onLowTrumpProbe` is a different rule (requires spent Mighty
and Joker, and ordinary trump cards in the friend's legal options).

When the declarer leads ordinary trump and still wins provisionally, a void
friend's losing off-suit point discard is rejected if a later opposition seat
can legally hold a higher ordinary trump and a legal off-suit nonpoint discard
exists. Strength and possible holders come only from the normal observation.
Choose the least costly water among legal candidates. The shared final
safeguard prevents later post-processing from reintroducing a donation in the
normal, contract-trial and D18 nested trial entry points. No experimental
option is required for this basic error repair. No new rule compelling a
special card to win the trick. No forced restriction if every legal card
is a point, all higher trumps are exhausted or cannot be behind, or the
friend already has a meaningful ordinary trump response. The rule does not
change the separate D18 opening candidate.

## Verification

256 legal constructed 16H deals, fixed CA/CJ friend first trick and H9 second
lead, independently shuffled residual cards; each friend has no ordinary
trump and at least one nonpoint discard. Neither policy is given actual hidden
cards. This is a conditional play sample, not a natural auction or estimate
of overall strength. Only one implementation difference; each replay uses
both policies for subsequent actions (same original deal).

- Original first response: 3/256 point donations, 3/3 confirmed by normal
  policy as well as lightweight. Revised: 0/256.
- 30800078 D10 -> C8, team points 12 -> 13, friend chips -4 -> -3.
- 30800144 C10 -> D5, team points 7 -> 7, friend chips -9 -> -9.
- 30800209 C10 -> D4, team points 13 -> 12, friend chips -3 -> -4:
  preserving the point did not guarantee that it was later recovered.
- Aggregate friend actual chips -974 -> -972; wins 36/256 both. Other later
  affected hands 30800073 and 30800176 improved one chip apiece.
  Mean response time (sequential JVM, not benchmark) 880 -> 874 microseconds.
- Regression tests cover legal replay of the first case, normal/quick/nested
  actions, secured high trump still receiving points, no safe nonpoint
  alternative and identical public observation with swapped hidden trumps.
- Existing F01, D16, D18, uncertain support, ordinary point feeding, and
  low-trump tests included. No full regression or bidding change.

Raw data: `f08-data/before.tsv.gz`, `f08-data/after.tsv.gz`.
Compile `F08PointReplay.java` against each source jar then run
`mighty.ai.play.F08PointReplay 256 finish`.

## Windows package verification

Built source a65924171abb650f156d69aaed532c745b0e5566. Selected 25/25 tests and both bridge checks passed. Actual packaged executable booted at default 18743; F08 returned C8 instead of D10, D18 returned D2, B09-02 DK, F01 H2/JK, F02 SA, and B08-R2 16NT. All adopted strategy defaults remained unchanged. ZIP SHA256 9136577be15de26fb57323b4bbf90829c5367b06a90216fc6841118287d86802, 16,292,553 bytes. Previous bae0e38 executable preserved. No push/full suite.