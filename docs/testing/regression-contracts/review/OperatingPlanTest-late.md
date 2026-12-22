# mighty.ai.play.OperatingPlanTest

| 메서드 | 판정 | 근거 |
|---|---|---|
| forcedSpecialFollowPreservesMighty() | 수정 | 아군 간에 물패로 따를 수 있는 앞 사례와 달리 다리 추종에서 마이티와 조커만 합법인지 먼저 확인한다. 이때 조커를 써서 마이티를 남긴다. |
| permitsProvenLateDeclarerStrip() | 수정 | 7구 후 외부 기루가 정확히 삽2인지 확인한다. 야당에게는 묻혔을 가능성도 있어 주공 보유 확정이라는 표현을 제거했다. 주공에게 있다면 삽A로 제거해 끌A를 보호한다. |
| doesNotInferFriendFromProvenLateStrip() | 유지 | 조커로 선을 잡아 삽A로 주공 삽2까지 제거했다. 이미 기루가 전부 빠진 상황을 초반의 프렌드 반환과 구분한다. |
| doesNotTreatAceWithWaterAsConnectedRun() | 유지 | 53장 재생에서 끌K 소진 후에도 Q가 남아있다. 끌A2만으로 연속 승리를 가정해 마지막 기루를 쓰지 않는다. |
| protectsFriendKingBelowOwnTrumpAce() | 수정 | 엿삽 주공이 기루 두 장뿐인 조건을 여섯 장으로 보강하고 야당이 모두 추종하게 했다. 프렌드로 추정하는 자리의 K 위에 있는 A와 마이티를 직접 쥐어 2로 따라도 된다. |
| declarerJokerDoesNotStripOnlyFriend() | 유지 | 주공은 묻기를 알고 야당 전원이 무기루라 삽3이 프렌드에게 있다. 9구 조커로 그 기루를 빼면 10구 끌2 보호가 어렵다. |
| friendJokerDoesNotStripOnlyDeclarer() | 수정 | 반대 시점에선 삽3이 주공에게 있거나 묻혀 있다. 프렌드에게 묻기를 넣지 않고 삽컴을 피하는지 확인한다. |
| declarerFollowDoesNotKeepJokerForTenth() | 유지 | 9구 막자리 트에 삽Q로 간할 수 있지만 조커는 마지막 구 효력이 없다. 조커로 먹고 삽Q를 남기는 수가 두 승구를 확보한다. |
