# mighty.game.rule.LegalActionsTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| firstTrickCannotLeadTrumpWhenOtherSuitExists() | 유지 | 초구 트2와 끌A 중 기루 선출 제한으로 끌A만 합법이다. |
| firstTrickCanLeadTrumpWhenHandContainsOnlyTrumpAndJoker() | 유지 | 트23과 조커만 있으면 기루 두 수와 문양 지정 네 수를 중복 없이 열어야 한다. |
| gunLeadAllowsChoosingWhetherToCall() | 유지 | 2구 끌3은 총을 쏠지 선택하므로 선언 유무를 모두 남긴다. |
| followsLedSuitWithMightyAndJokerExceptions() | 유지 | 트9에 트2가 있으면 다리 간은 불법이나 마쪼는 예외다. |
| allowsOtherSuitsWhenLedSuitIsAbsent() | 유지 | 트가 없으면 다리 간·끌 버림·조커 모두 합법이다. |
| callRestrictsJokerHolderToJokerOrMighty() | 유지 | 끌3 콜에 조커 보유자는 끌2를 못 내지만 마이티로 막을 수 있다. |
| callDoesNotRestrictPlayerWithoutJoker() | 유지 | 조커가 없으면 같은 콜에도 끌2 추종과 마이티 선택이 유지된다. |
