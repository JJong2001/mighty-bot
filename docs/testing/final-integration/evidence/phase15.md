# 15단계 · 반복 통합 검사 표본 실행

저장소 루트에서 현재 단계에 맞는 패치 하나만 적용한다. Dot b83bb79 원본에는 full15.patch를, 14단계가 적용된 작업본에는 step15.patch를 쓴다. 두 경로의 결과 트리는 b7252abfba011b9db41ca51c328b5bdb5e199b27로 일치했다.

    git apply --check <선택한 패치 경로>
    git apply <선택한 패치 경로>
    cd engine
    .\gradlew.bat :testPreflight :verifyTestSplit
    .\gradlew.bat :testIntegrationSample --rerun

표본은 시드 0부터 시작한다. UI 세션과 저널 기록 2판, 기루 네 문양 및 노기루 각각 오마·육마 1판씩, 입찰부터 정산까지 다음 선을 연결한 2판이다. 딜미스는 연속 정산 2판에 포함하지 않는다. 각 경로의 원래 테스트가 쓰는 검증 코드를 공유한다. 별도 sample 디렉터리에서 컴파일하므로 전체 검사에 표본이 추가되지 않는다.

일상 수정에는 변경한 전략 단위 검사와 표본을 함께 실행한다. 표본 통과는 전체 통과를 보장하지 않는다. 병합 전에는 기존 :testFull --continue 로 전체 검사를 실행한다. 전체의 20·100·40판과 기존 실패 판정은 그대로다. 실행 분류 및 과거 실패 목록은 README14.md와 14단계 CSV를 참조한다. 과거 자료는 이번 전체 재측정 결과가 아니다.
