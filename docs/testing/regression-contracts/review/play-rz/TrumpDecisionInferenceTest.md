# mighty.ai.play.TrumpDecisionInferenceTest

| 메서드와 순번 | 판정 | 개별 근거 |
|---|---|---|
| deepTrumpGuardCanDeclineOverruff() | 유지 | 엿삽 야당 K234로 주공 J간을 넘겨도 즉시 실패시킬 수 없어 다리2를 털고 깊은 기루를 지킨다. |
| takesDeepGuardWhenCaptureDefeatsContractNow() | 유지 | 곱삽이면 앞선 삽A·마이티 득점에 삽J·K 두 점이 더해져 실패 확정이라 K로 덮는다. |
| shallowGuardStillCapturesInsteadOfBlindlyWaiting() | 유지 | 엿삽이라도 K2뿐이면 장기 방어가 약해 J간을 K로 즉시 잡는다. |
| lowerFollowCanLeaveAWinForDefenderBehind() | 유지 | 트8 뒤 두 번째 자리에서 뒤 야당의 9 가능성을 살려 6으로 따르고 A를 남긴다. |
| takesAceWhenNoDefenderRemainsBehind() | 유지 | 막자리 앞 전원이 외부를 버려 대신 잡을 사람이 없으므로 트A를 낸다. |
| takesAceWhenDefendersBehindAreTrumpVoid() | 유지 | 뒤 세 자리가 트Q에 모두 불응한 이력이 있어 이른 자리라도 A로 잡는다. |
| takesAceWhenCurrentPointsAreDecisive() | 유지 | 풀트 솔에 다리T·끌Q가 실려 트A로 즉시 실패시킬 기회를 잡는다. |
| friendDoesNotTradeTwoAlliedTrumpsForOnePossibleDefender() | 유지 | 프렌드 트29에 외부 셋 중 야당 한 장을 빼려고 여당 기루 둘을 소비하지 않는다. |
| friendMayReturnWinningTrumpForAUsefulDraw() | 유지 | 트2K로 바꾸면 K로 이기며 기루를 뽑을 수 있어 반환한다. |
| friendAlreadyStopsWhenOnlyTwoExternalTrumpsRemain() | 유지 | 직전 트Q까지 빠져 외부 둘이면 트29를 내서 아군 자원을 소모하지 않는다. |
| feedsSideGuardWhenDeclarerHasNoSideCardsLeft() | 유지 | 주공 외부가 0장으로 좁혀진 경우 다리A를 잡은 야당에 보존 가치 없는 K를 싣는다. |
| mayKeepSideGuardWhenDeclarerCanStillHoldThatSuit() | 유지 | 주공에게 외부가 남을 수 있으면 다리K 보호를 위해 2로 따른다. |
| jokerBeforeOrdinaryTopIsEvidenceNotAHolderExclusion() | 유지 | 마이티 소진 후 주공이 조커로 트J를 넘긴 이력은 A의 상대 가능성만 낮춘다. 뒤 야당 우세면 다리T 지원이 가능하다. |
| ordinaryTopCannotBeatJokerOnTheSameTrick() | 유지 | 트컴 조커가 이미 승리 중이면 평범한 트A로 뒤집을 수 없어 후속 승구로 세지 않는다. |
| noJokerBypassDoesNotInventOrdinaryTopEvidence() | 수정 | 초구 조커 소진 후 K 후출은 A 우회의 근거가 아니다. 낮은 선출의 약한 추론만 남기고 계수 0.25 고정을 제거했다. |
| exactTrumpRangeIsDifferentFromAPossibleLastSide() | 유지 | 트A에 1번이 불응할 때와 트2로 따를 때 주공의 외부 상한이 0과 양수로 갈리는지 확인한다. |
| declarerUsesSameExchangeAssessmentWithOwnPrivateCounting() | 유지 | 주공은 자기 버림까지 알 수 있다. 트29로 여당 기루를 낭비한다는 판단과 실제 외부 선출을 함께 확인한다. |
| possibleAlliedFollowDoesNotBecomeCertainOwnership() | 유지 | 트8 선출자에게 9가 있을 수도 있으므로 뒤 야당 보유로 확정하지 않는다. |
| ownPointCanBeDecisiveEvenBeforeAnyPointsAreOnTable() | 유지 | 풀트 솔에서는 빈 구라도 내 트A의 1점만으로 실패시켜 선을 위임하지 않는다. |
| liveMightyPreventsOrdinaryTopBypassEvidence() | 유지 | 초구를 삽K로 바꿔 마이티가 살아 있으면 조커 사용만으로 주공이 트A를 우회했다고 판단하지 않는다. |
| changingOnlyHiddenHandsCannotChangeTrumpInferenceOrPolicy() | 유지 | 주공 패와 버림을 고정하고 상대 배분만 두 번 바꿔 추론 범위·기루 교환 판단·선택이 모두 같은지 본다. |
