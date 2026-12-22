# 개인판 4차 통합 및 Windows x64 검증

엔진 소스 c4846bff21c5713ca0ee30f48d159647d68600d9, 기준 2e8e40e. 개인판 복제 저장소에서 phase36을 personal/strategy로 fast-forward했다. 원본 저장소와 원격에는 반영하지 않았다. 이 기록 커밋은 빌드 이후의 연구 자료만 추가한다.

## 설정

- 새 기본 ON은 sideAceReturnRecovery, jokerCoveredSingleton, lowSideReturn, shedOnLowReturn이다.
- 기존 B08-R2, D15-R, D08-R2, D16, D17, D18, D18-R, D19, D20-R, F01, F02, F11은 유지했다. 기존 D20은 OFF다.
- S06-R, D04-R2, 일반 returnedSuitRecovery 및 준비 비교 보조 옵션은 기본 OFF다. 입찰 제한은 변경하지 않았다.
- health4.json은 ZIP을 별도 폴더에 푼 뒤 실제 MightyBot.exe를 임시 루프백 포트로 실행해서 읽은 응답이다. 실행 중인 공개판이나 기존 개인판을 종료하지 않았다. 4개 옵션에 별도 JVM 인자를 주지 않았다. 엔진 버전 1.0.4, 자동 업데이트 비활성, 패키지 해시 대조와 압축 해제 후 모든 파일의 내용 비교를 통과했다.
- 브리지 SHA256 c24738ce23bff3e6d44917afa5ac257d3deaf1d09e197792b7acd2c21c074471
- MightyBot-Personal-c4846bf-Windows-x64.zip SHA256 320AB59A0FC1BFBDACD4F0C29D8BC4828879A865DCB95BA2668472A481E55F08

## 좌석 통합 재생

실제 패키지에 들어간 bot-bridge.jar를 사용했다. S06Replay와 PersonalIntegration을 같은 클래스 경로에 컴파일하여 mighty.ai.preparation.PersonalIntegration을 별도 JVM에서 실행한다. 외부 차례마다 네 옵션을 기존 설정, 주공만 새 설정, 전원 새 설정으로 전환했다. 내부 가상 플레이는 판단 주체의 설정을 따른다. 각 좌석은 자기 패와 공개 정보로 행동한다.

3.6차의 새 32손패 × 2배분을 재사용했다. 공약, 버림, 프렌드 및 최초 두 선출은 고정이다. 세 환경의 전체 기보는 seat.csv에 기록했다. 기존 평균 +19.00칩과 성공 43/64, 주공만 및 전원 평균 각각 +21.125칩과 성공 46/64다. 주공만과 전원 기보는 64/64 동일하다. 기존과 전원 결과가 이전 자료 128건과 모두 같았다. 프렌드 효과를 일반화할 수 없다. 같은 손패를 다시 재생한 결과이므로 독립 표본 수에 더하지 않는다.

기존 선별 46건 및 브리지 두 검사에 이어 패키지 테스트를 수행했다. 자율 입찰 전체 대국, 전체 회귀, 실제 테이블 연결은 이번 범위에 포함하지 않았다.
