# F09 — a direct low Joker call after a public master
User report: 16 hearts to 18NT, Joker friend, HA opening wins then D2 Joker capture, friend returns hearts rather than diamonds. Exact full hands not recorded. Synthetic public legal frame reproduced HK in both explicit prior-contract and prior-auction paths.

Root: FriendLeadStrategy calls NoTrumpReturn.afterJokerConversionCall. Its prior denomination default was overridden only after two consecutive visible masters or the Mighty-suit exception. NoTrumpExtraSupport.returnSuits and jokerReturn duplicated that interpretation; the generic FriendSupportIntent.sideRequest already read D but the earlier conversion branch won.

Fix: common jokerConversionTarget interprets a low direct call following at least one consecutive publicly established master of the old denomination as current return request, without claiming the old suit is exhausted. Untouched old denomination remains a hypothesis, and the general two-cash inference is unchanged for other strategies. The direct target is preserved across independent friend cashes until returned. Legal/usable ordinary return required; absence falls through existing fallback. Full-NT explicit signals remain separate.

Actual bridge before HK -> after D10 for HA -> D2, both contract-history and auction-only paths. CA -> D2 with untouched H stays HK; no diamond falls back to HK. 51/51 targeted tests and bridge policyParity/decisionStatusCheck passed. No new flag, no fixed rank/hand production exception, no full regression or push.
