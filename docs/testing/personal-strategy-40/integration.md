# Integration into personal/strategy

The accompanying README, verdict CSV and logs are the original handoff,
not a fresh result on this branch. The engine patch was cleanly applied
on top of fb04074 (after the test trim and the two rebid fixes).

The patch's non-first 16NT shortcut overlaps the independently verified
spread-NT rebid. The integrated engine retains the new shortcut for
other eligible shapes, but the spread-NT route still uses the paired
settlement comparison. The rebid test checks that paired deals are in
fact evaluated. The standing-17+ anchored comparison is unchanged.

The initial overlay verification ran 39 targeted tests: 38 passed and
case 32 still returned no friend instead of the older named-friend
assertion. The user accepts no friend as a strategically possible route;
this import does not force either strategy or edit that assertion.
The archive's cases 10 and 34 are not rerun or resolved by this import.
No full suite, launcher replacement or remote push was performed.
After reconciling the overlapping shortcut, all 19 targeted auction and risk tests passed.
