# D17 — long-major 20NT alternative (experimental, default OFF)

Property: `mighty.experimental.noTrumpLongMainFullReturn`. D17 adds a full-contract preparation candidate, not an auction threshold change or a mandatory opening. D14 sender and receiver remain separately controlled.

The current eligibility slice requires both controls kept (Mighty and Joker), at least six ordinary main cards topped by Q or higher, at most two outside cards above the main top, and an ordinary continuity opportunity near the top. A separate suit must have a legal low entrance to a missing named Ace, with no unresolved side outside that suit. First round is a real play, not a credited friend trick. The Ace holder's main return and sweep are not assumed: the existing public-return screen and paired live full-NT confirmation price the full line. Existing ordinary, suit and no-friend plans remain in the comparison. If the full candidate is not confirmed, structural fallback cannot select D17.

Q-top five and J-top six do not trigger this full-contract experiment; that is not a prohibition on other 20NT routes. This slice does not implement every possible return entry (e.g. unnamed or void side entries), and its quick try/actual policy alignment is within existing preparation evaluation only. No opponent's actual hand is read by the selector.

## Exact diagnostic replay

Both seed hands generate a named Heart Ace plan with a low Heart opening, public 20C then 20NT, and exact friend retention. Forced-plan results are **not** autonomous policy results.

- 2076122314 (Q-top seven): 16NT first-trick friend -28, 17NT first-trick friend -32, ordinary 20NT first-trick friend -120, and D17 +80. D17 buries D6/H10/H4 and leads H5. The friend does not return clubs immediately on this exact layout, yet the selected full plan eventually makes all 20.
- 2076122494 (A-top seven): 16NT +40, ordinary 17NT displayed comparison +44, ordinary 18C +24, both ordinary 20NT and D17 +80. Autonomously selected 17NT no-friend is +160 and superior here; D17 buries H5/HQ/S5 and leads H6.
- Neither seed selected D17 autonomously in the live preparation runs. The ordinary 16NT/17NT outcome on the first seed varied by repetition near the existing wall-clock limit; a demonstrated forced improvement does not justify default ON.
- The direct 17-suit change after 16NT/kitty is not legal; 18C is the suit comparison where available. Other initially awarded contracts are not inferred from this post-kitty comparison.

Validation: D17CandidateCheck checks Q5/J6 negative controls, Q6/Q7/A7 positive structural controls, default OFF, and that sampled fallback does not treat D17 as already proven. D17BridgeOrderCheck retains exact friend, lead, and contract history 16NT → 20C → 20NT under all four D14 sender/receiver switch combinations on the tested bridge fixture. That bridge fixture is primary-only: no claim about actual receipt of a second requested suit. For behavior/path replay, see D17ExactReplay and d17-exact.tsv.

All three are standalone Java harnesses: compile engine sources with the existing Lombok dependency; compile D17CandidateCheck and D17ExactReplay against those classes; compile D17BridgeOrderCheck with bot/BridgePreparationPlans.java; run their fully qualified class names. No full regression, default changes, push, or launcher change.
