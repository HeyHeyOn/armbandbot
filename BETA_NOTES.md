# 1.10.5 정식 릴리즈

1) 익명 미니갤 검사 개선
- 익명 미니갤에서 게시글과 댓글 검사가 중단되던 오류 수정
- 익명 작성자를 유동으로 잘못 판단하던 문제 개선

2) 검사 안정성 개선
- 일부 댓글의 오류로 다른 글과 댓글까지 검사가 중단되던 문제 개선
- 여러 봇을 함께 실행할 때 검사 안정성 개선

[정식 APK](https://drive.google.com/file/d/17ijKG8qHv17QKBArRZEn0MErwjG82mCj/view?usp=drivesdk) · [매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE)
- [완장봇 갤러리 패치 공지 361번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=361)

---

# 1.10.5-beta1 로컬 베타

1) 익명 미니갤 검사 개선
- 익명 미니갤에서 게시글과 댓글을 검사하지 못하던 오류 수정
- 익명 작성자를 유동으로 잘못 판단하지 않도록 개선

2) 검사 안정성 개선
- 일부 댓글의 오류로 다른 내용까지 검사가 중단되던 문제 개선
- 여러 봇을 함께 실행할 때 검사 안정성 개선

[로컬 베타 APK](releases/완장봇_v1.10.5-beta1.apk) · [검증 기록](releases/완장봇_v1.10.5-beta1_검증.json)

---

# 1.10.4 정식 릴리즈

1) 게시글 및 댓글 검사 개선
- 긴 닉네임이 줄여 표시될 때 작성자 정보 불일치로 검사가 보류되던 오류 수정
- 삭제된 댓글이 있는 게시글에서 검사가 중단되던 오류 수정

2) 접근 제한 대응 개선
- 접근 제한이 반복될 때 대기 시간과 검사 속도를 자동으로 조절하도록 개선
- 검사 재개 시 이미 처리한 게시글의 중복 검사 감소

3) 스냅샷 개선
- 내용이 바뀌지 않은 스냅샷의 중복 저장 방지

[정식 APK](https://drive.google.com/file/d/1s1NNHMGZgriSXyMlmh1r7bLRfdTap7rZ/view?usp=drivesdk) · [매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE)
- [완장봇 갤러리 패치 공지 360번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=360)

---

# 1.10.3 정식 릴리즈

* DB 기록 개선
- 일부 디시콘 댓글이 포함된 차단 상세 기록 및 보류 기록을 열 때 앱이 종료되던 오류 수정
- 동일한 디시콘이 중복 표시되던 오류 수정

[정식 APK](https://drive.google.com/file/d/1mqLYrD4BWfNjR6zYLxZwAwETi4P0oI-1/view?usp=drivesdk) · [매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU/edit) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE/edit)
- [완장봇 갤러리 패치 공지 358번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=358)

---

# 1.10.2 정식 릴리즈

* 작동 오류 개선
- 게시글 및 댓글 검사 중 발생하던 오류 개선
- 접근 제한 시 대기 상태 및 재시도 시간 표시

* 필터 개선
- 보류된 게시글의 댓글 검사가 누락되던 오류 수정

* 스냅샷 개선
- 원본 HTML의 화면 표시 개선
- 본문과 댓글의 디시콘·글자콘·보이스 등 미디어 표시 개선
- AI 검토 대상 게시글의 스냅샷이 누락되던 오류 수정
- 여러 건을 동시에 보류할 때 스냅샷이 덮어써지던 오류 수정

[정식 APK](https://drive.google.com/file/d/1rkmeaTRdjTwFtnTSvUXtqaO1uPPL4IJI/view?usp=drivesdk) · [매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU/edit) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE/edit)
- [완장봇 갤러리 패치 공지 357번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=357)

---

# 1.10.1 정식 릴리즈

* 갱신 차단 기능 추가
- 봇 상세 → 자동화 → 관리 자동화 → 갱신 차단
- 직접 입력 및 원격 목록 지원

* AI 필터 개선
- Jev 판정 결과 재사용으로 중복 검사 감소

* 댓글 검사 개선
- 여러 페이지로 나뉜 댓글도 마지막 페이지까지 검사하도록 개선

[정식 APK](https://drive.google.com/file/d/1IVtFsfYKi-j6vpogTAzYxEL2zJHzfE-I/view?usp=drivesdk) · [매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE)
- [완장봇 갤러리 패치 공지 354번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=354)

---

# 1.10.1-beta2

* 갱신 차단
- 자동화에서 갤러리 한 곳을 선택하고 식별코드 목록으로 신규 차단과 만료 전 갱신을 설정할 수 있습니다.
- 직접 입력한 목록과 Google Sheets, GitHub, Apps Script의 원격 목록을 함께 사용할 수 있습니다.
- 차단 기간과 사유, 갱신 시점, 확인 간격을 설정하고 처리 기록과 보류 목록을 확인할 수 있습니다.
- 화이트리스트를 우선 적용하고, 해제 이력이나 처리 결과가 불분명한 계정은 재개 승인 전까지 보류합니다.

# 1.10.1-beta1

* Jev 판정 재사용
- 글과 댓글별로 기존 판정을 저장하고, 앱을 다시 실행해도 바뀐 항목만 새로 검사합니다.
- 보류·차단 확률 기준은 저장된 판정에 다시 적용합니다.

* 댓글 검사
- 댓글이 여러 페이지인 글은 마지막 페이지까지 확인합니다.
- 스냅샷과 디시콘 추출에도 댓글 전체 페이지를 반영합니다.

# 1.10.0 정식 릴리즈

* AI 필터와 Jev
- OpenRouter의 Jev를 추가했습니다. 위반 확률에 따라 보류와 자동 조치 기준을 따로 정할 수 있습니다.
- 설정을 ‘연결·기준’, ‘검사·한도’, ‘처리 방식’으로 나누고 빠진 설정과 실제 처리 방식을 표시합니다.
- 위반 기준 예시를 추가하고, 예문과 글자 수를 무료로 미리 본 뒤 AI 판정을 시험할 수 있게 했습니다.

* AI 검사 범위와 사용량
- 글과 댓글을 따로 선택하거나 유동 작성자만 검사할 수 있습니다.
- 봇별로 하루 호출 한도를 설정하고 오늘과 이번 달의 사용량을 확인할 수 있습니다.
- 같은 내용의 판정을 재사용하고 묶음 검사와 오류 후 재시도를 개선했습니다.

[정식 APK](https://drive.google.com/file/d/188Q04LVpuyDzSeMSQUh0knGx9IzzdrgV/view?usp=drivesdk) · [매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE)
- [완장봇 갤러리 패치 공지 353번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=353)

---

# 1.10.0-beta9 베타

* AI 필터
- 오류나 하루 호출 한도 도달 후 첫 검사가 정상 완료되면 활동 로그에 ‘AI 검사 재개’를 한 번 표시합니다.
- 다른 AI 제공자를 선택하면 적용하지 않은 Jev 확률 기준을 나가기 확인창과 저장 대상에서 제외합니다. 화면을 나가기 전에 Jev를 다시 선택하면 편집 중이던 값이 보입니다.
- 이전 버전의 차단 기간 안내에 실제 메뉴 이름인 ‘차단 기본 설정’을 표시합니다.
- AI 개별 차단 기간을 지정하지 않았을 때 ‘-1시간’이 표시되거나 잘못된 기간이 전달될 수 있는 문제를 수정했습니다. 기간을 선택할 때까지 봇의 기본 기간을 따릅니다.

---

# 1.10.0-beta8 베타

* AI 필터
- AI 제공자 이름을 설정 화면과 판정 결과, 안내 문구에서 Jev로 통일했습니다.

---

# 1.10.0-beta7 베타

* AI 필터
- Jev 자동 조치를 켤 때 저장된 위반 확률과 실제 처리 내용을 확인하도록 했습니다. 예전 차단 기간은 그대로 보존하고 다시 선택할 수 있도록 안내합니다.
- 하루 호출 무제한을 끄면 이전 입력값이나 500회를 제안합니다. 설정 화면에서 나갈 때 수정이 필요한 항목을 표시하고 저장 가능한 값만 적용할 수 있습니다.
- 필터가 켜져 있어도 필수 설정이 빠지면 경고를 표시합니다. 같은 오류가 반복될 때 활동 로그가 쌓이지 않도록 개선했습니다.
- 설정 화면의 용어를 통일하고 Jev 추천 표시는 제공자 목록에만 표시합니다.

---

# 1.10.0-beta6 베타

* AI 필터
- AI 차단 기간을 다른 필터와 같은 목록으로 통일하고, Jev 자동 조치를 처리 방식 탭으로 옮겼습니다.
- 필수 설정이 빠지면 목록과 켜기 화면에서 필요한 항목을 안내합니다. 활동 로그에서도 설정 누락과 인증 오류를 구분합니다.
- 확률 기준과 호출 한도, 묶음 검사에 적용·되돌리기를 추가하고 저장하지 않은 값이 있으면 나가기 전에 확인합니다.
- 제공자 선택과 API 키 발급 안내, 판정 테스트가 비활성화된 이유를 더 쉽게 확인할 수 있습니다.
- 하루 호출 무제한 스위치를 추가하고 작은 화면과 어두운 테마에서 사용량과 버튼이 잘 보이도록 개선했습니다.

---

# 1.10.0-beta5 베타

* AI 필터
- 설정을 연결·기준, 검사·한도, 처리 방식으로 나누고 첫 화면에 필요한 입력 항목과 위반 시 처리 방식을 표시합니다.
- OpenAI 호환 모델의 필수 API 주소 입력란을 항상 표시하고, AI 필터 스위치 상태가 봇 상세 화면에도 바로 반영되도록 수정했습니다.
- 묶음 검사 수치와 응답 제한 시간을 입력 도중 바꾸지 않도록 수정했습니다. 입력값을 확인한 뒤 한 번에 적용하거나 되돌릴 수 있습니다.
- 무료 미리보기와 AI 전송을 구분하고 시스템 프롬프트 복원 전에 확인합니다.

---

# 1.10.0-beta4 베타

* AI 필터
- 위반 기준 예시 4종을 추가했습니다. 예시를 수정한 뒤 기존 기준에 덧붙일 수 있습니다.
- 판정 테스트에서 전송할 예문의 글자 수와 요청 본문을 무료로 미리 볼 수 있습니다.
- 일반 AI 모델에도 제목·본문·댓글의 글자 수를 항목별로 전달합니다. Jev에서 댓글만 테스트하면 빈 글은 판정하지 않습니다.
- Jev가 여러 요청으로 나눠 검사하다 중단되면 응답이 완전한 부분을 보관해 남은 항목만 재시도합니다.

---

# 1.10.0-beta3 베타

* AI 필터
- 봇마다 글과 댓글, 글만, 댓글만 중에서 검사 대상을 고를 수 있습니다. 유동 작성자만 검사하는 옵션도 추가했습니다.
- 동일한 글과 댓글의 판정을 최대 5분간 개별 재사용합니다. Jev에서 댓글 하나만 추가되면 새 댓글만 판정합니다.
- 오늘과 이번 달의 호출 수, 재사용 건수, 토큰 수 및 OpenRouter가 제공한 비용을 확인할 수 있습니다.
- 하루 호출 한도를 직접 정할 수 있습니다. 기본값 0은 무제한이며 테스트, 분할 요청, 재시도도 각각 한 번씩 셉니다.

---

# 1.10.0-beta2 베타

* AI 필터
- AI 제공자에 Jev 1.16(OpenRouter)을 추가했습니다. 게시글과 댓글의 위반 확률을 각각 판정합니다.
- 보류·차단 기준을 봇마다 설정할 수 있습니다. Jev 자동 조치가 꺼져 있으면 차단 기준을 넘어도 보류합니다.
- 연결 테스트와 예문 판정 테스트를 추가했습니다. 테스트 결과는 실제 게시물에 적용되지 않습니다.
- Jev 위반 기준과 확률 설정은 봇 설정 파일로 옮길 수 있습니다. API 키와 자동 조치 스위치는 내보내지 않습니다.

---

# 1.10.0-beta1 베타

* AI 필터
- 새 글이 더 올라오지 않아도 첫 글의 최대 대기 시간이 지나면 AI 검사를 시작합니다. 탐색을 마칠 때도 남은 글을 검사합니다.
- AI가 응답하는 동안에도 일반 탐색을 계속합니다. 묶음에 포함된 다른 글과 댓글의 판정도 다음 탐색을 기다리지 않고 처리합니다.
- 글과 댓글을 조치하기 전에 원문과 작성자, 차단 예외를 다시 확인합니다. AI가 검토를 요청한 댓글도 보류 목록에 기록합니다.
- 응답이 누락된 묶음은 검사 완료로 기록하지 않고 다시 시도합니다.

---

# 1.9.1 정식 릴리즈

* 예약 끌올
- 말머리 목록을 읽지 못해도 관리 화면에서 끌올할 수 있는 글은 예약대로 처리합니다.
- 한 예약의 설정이나 게시글 확인에 문제가 생겨도 같은 시간대의 다른 예약을 계속 처리합니다.
- 활동 로그에 갤러리와 글 번호를 표시하고 요청 전 오류, 서버 거절, 서버 승인 후 목록 확인 실패를 구분합니다.

[정식 APK](https://drive.google.com/file/d/1E2if_2FzG9Chm_ikRCKP9G44p2QW5V5p/view?usp=drivesdk) · [매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU/edit)
- [완장봇 갤러리 패치 공지 350번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=350)

---

# 1.9.1-beta1 베타

* 예약 끌올
- 말머리 목록을 읽지 못해도 관리 화면에서 끌올할 수 있는 글은 예약대로 처리합니다.
- 한 예약의 설정이나 게시글 확인에 문제가 생겨도 같은 시간대의 다른 예약을 계속 처리합니다.
- 활동 로그에 갤러리와 글 번호를 표시하고 요청 전 오류, 서버 거절, 서버 승인 후 목록 확인 실패를 구분합니다.

[베타 APK](https://drive.google.com/file/d/1HRdNAYiSO-ELInpjwA50amiHvjvCu-Fo/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1CuMEdqFFJNY3R5QTNhFpOmJghAuDKVdV/view?usp=drivesdk)

---

# 1.9.0 정식 릴리즈

- 대량 DB 기록의 목록 조회와 글 번호 검색 속도를 개선했습니다.
- 클라우드 지원 목록 7개에서 로컬·원격 항목을 함께 검색하고 로컬 결과의 해당 줄로 이동할 수 있습니다.
- 활성 작성자 화이트리스트가 차단 목록과 충돌하거나 AI 댓글 판정이 대기 중일 때도 해당 글·댓글을 보호합니다.
- [정식 APK](https://drive.google.com/file/d/1MxrxPa1-VUxzUCDoECVLr7119VUSQWYd/view) · [공식 매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE)
- 배포·검증 기록은 `releases/완장봇_v1.9.0_검증.json`에 있습니다.
- [완장봇 갤러리 패치 공지 345번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=345)

---

# 1.9.0-beta1

- DB 기록 목록과 글 번호 검색에서 불필요한 행 조회와 스냅샷 읽기를 줄였습니다.
- 클라우드 연결을 지원하는 7개 목록 편집기에 검색을 추가했습니다. 로컬 결과를 누르면 해당 줄을 수정할 수 있고, 원격 검색 결과에는 출처가 표시됩니다.
- 작성자의 ID/IP 또는 닉네임이 허용·차단 목록에 동시에 일치할 때 글과 댓글을 보호하도록 수정했습니다.
- [베타 APK](releases/완장봇_v1.9.0-beta1.apk) · [사용 안내](releases/완장봇_v1.9.0-beta1_사용안내.txt)

---

# 1.8.2 정식 릴리즈

- 일시적인 목록 응답 오류를 권한 없음으로 판단해 봇이 멈추던 문제를 수정했습니다.
- 통피 제한에 7일을 추가하고, 제한 시간 설정이 백업에 포함되도록 수정했습니다.
- 처리 방식만 바꿨을 때 이미 검사한 글을 다시 검사하지 않도록 조정했습니다.
- DB 검색 범위는 진입할 때 전체로 시작하고, 기록 필터에서 전체 선택·해제를 지원합니다.
- 조치 알림에 상세 사유를 표시하고 해당 DB 기록 탭으로 연결합니다.
- [정식 APK](https://drive.google.com/file/d/1tXF4uhK_3BbyB8ssKGwkkHZnS8BohN1e/view) · [공식 매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE)
- [갤러리 패치 공지](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=333) 게시·공개 확인 완료.
- 배포·검증 기록: `releases/완장봇_v1.8.2_검증.json`.

---

# 1.8.2-beta1 — 권한 확인·관리 설정·기록 사용성 개선

- 일시적인 빈 화면이나 점검 응답을 권한 없음으로 오인해 봇이 멈추던 경로를 수정했습니다. 확인 실패 시 재시도 간격을 늘리고, 권한 거절은 일반 목록에서 다시 확인합니다.
- 갤러리 설정 자동 갱신의 전체 통신사 IP·특정 통신사 IP 대역 제한에 7일을 추가하고 관리 화면의 시간 선택지와 맞췄습니다.
- 통피 제한 시간 설정이 설정 파일 내보내기·가져오기에 포함되도록 수정했습니다.
- 삭제·차단·보류 처리 방식만 바꿀 때 검사한 글을 다시 검사하지 않도록 조정했습니다.
- DB 검색 범위는 진입할 때 전체로 시작하고, 기록 필터에서 전체 선택·해제를 지원합니다.
- 조치 알림에 글·작성자·상세 사유를 표시하고, 알림을 누르면 해당 DB 기록 탭으로 이동합니다.
- [베타 APK](https://drive.google.com/file/d/12wT1B2npWtj8wbt-aQ-VQah74xGz_6vO/view) · [사용 안내](https://drive.google.com/file/d/1kLZwsSpmMhAb9sPp8Mayfyf7LqM119Gq/view)
- 사용 안내: `releases/완장봇_v1.8.2-beta1_사용안내.txt`. 상세 검증: `releases/완장봇_v1.8.2-beta1_검증.json`.

---

# 1.8.1 정식 릴리즈

- 도배로 감지한 글 중 첫 글만 처리되고 나머지 글이 남을 수 있던 문제를 수정했습니다.
- 같은 페이지에서 감지된 남은 글을 이어서 처리하도록 개선했습니다.
- [정식 APK](https://drive.google.com/file/d/1J7WrAa9HpH_KkeunXmijKQir5V_zYjzJ/view) · [공식 매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE)
- [갤러리 패치 공지](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=324) 게시·공개 확인 완료.
- 배포·검증 기록: `releases/완장봇_v1.8.1_검증.json`.

---

# 1.8.1-beta1 — 도배 감지 후 남은 글 처리 수정

- 도배로 감지한 글 중 첫 글만 처리되고 나머지 글이 남을 수 있던 문제를 수정했습니다.
- 같은 페이지에서 감지된 남은 글을 이어서 처리하도록 개선했습니다.
- [베타 APK](https://drive.google.com/file/d/1EYbQQuu0d8_IrK9Jw_6qZN5x3S9r9ACM/view) · [사용 안내](https://drive.google.com/file/d/1DjDKpHEBaGLox7GVw0EZIGkYoezNz_Ub/view)
- 배포·검증 기록: `releases/완장봇_v1.8.1-beta1_검증.json`.

---

# 1.8.0 정식 릴리즈

- 제목과 본문을 매번 바꾸는 도배도 같은 표시 IP·깡계 계정의 작성 빈도로 감지하는 ‘연속 작성 감지’를 추가했습니다. 기존 유사 내용 반복 감지와 독립적으로 켜고 처리 방식을 정합니다.
- 기본 꺼짐·보류이며 유동 60초·10개, 깡계 60초·5개입니다. 시간10~3,600초·개수2~100개를 직접 입력할 수 있고, 삭제를 선택하면 조건을 채운 첫 글부터 함께 처리합니다.
- [정식 APK](https://drive.google.com/file/d/1mjuC1Mh96uatGo2mJn-YFHKr5Hv1aWiE/view) · [공식 매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE)
- code197/source f356df6. JVM Debug/Release 각816개, Android7/15 각50개 및 정확한 서명 APK 업데이트·양 테마·설정/DB/스냅샷 보존 검증 통과. 기존 서명·DEX·Drive 재다운로드 SHA·공식 Docs/PDF 검수 완료. 1.7.1은 구버전 보관.
- 베타에서 실험실 마이너갤 Test10의 소유 글로 내용이 다른 글 집계, 보류, 보호·예외 제외, 최초 글 포함 실제 삭제와 정상 글 보존을 확인했습니다. 모든 시험 글을 정리했으며 정식 승격 때 실서버 조치를 반복하지 않았습니다.
- 표시 IP 공유, 탐색 범위·검사 주기 제약이 있습니다. 실제 깡계 차단·물리 기기·장시간 운영 및 기존 실제 개념글 해제 성공은 미검증입니다. 상세: `releases/완장봇_v1.8.0_검증.json`.

- [갤러리 공지322번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=322) 게시 완료(2026-10-25). 익명 일반 작성 후 해당 글만 패치로 변경했고 비로그인 본문 일치·기존 패치28개 보존·322번만 추가를 확인했습니다.

---

# 1.8.0-beta1 — 연속 작성 도배 감지

- 제목과 본문을 바꾸는 도배를 같은 표시 IP·깡계 계정의 작성 빈도로 감지합니다. 기존 유사 내용 반복 감지와 독립적으로 켜고 처리 방식을 정할 수 있습니다.
- 기본 꺼짐·보류. 유동 60초·10개, 깡계 60초·5개이며 시간10~3,600초·개수2~100개를 직접 설정합니다. 보호 작성자·예외 글은 집계에서 제외하고 첫 글부터 처리합니다.
- [베타 APK](https://drive.google.com/file/d/1b7HZL2UUNs0nPJ-QWO3dlU8lRSe0OUwP/view) · [사용 안내](https://drive.google.com/file/d/1Nky-rPxKiGll4kteQR5ck4OH5ODdw1P4/view)
- code196/source dbe3e32. JVM Debug/Release 각816개, Android7/15 각50개 및 정확한 서명 APK 업데이트·보존 각36항목 통과. 양 테마·기존 서명·DEX·Drive 재다운로드 SHA 검증 완료.
- 실험실 마이너갤 Test10 소유 글3개를 2분 이상 간격으로 게시했습니다. 같은 소스의 Debug BotService로 1시간/2개·내용 감지OFF에서 화이트리스트·예외 제외·보류·최초 글 포함 실제 삭제와 정상 대조 글 보존을 확인하고 모두 정리했습니다.
- 표시 IP 공유, 탐색 범위·검사 주기 제약이 있습니다. 실제 깡계 차단·물리 기기·장시간 운영은 미검증이며 기존 실제 개념글 해제 성공 미검증도 유지합니다. 상세: `releases/완장봇_v1.8.0-beta1_검증.json`.

---

# 1.7.1 정식 릴리즈

- 정식 소스·태그 `v1.7.1`: `102e624b60fb4dcaa46e5505d5f02b4ac913aa7c`. 배포·공식 문서·Git 정식 승격 완료.
- 도배 방지는 제목 또는 본문 중 한쪽의 반복으로 감지하며, 최소 글자 수를 직접 설정할 수 있습니다. 기본 8자, 0은 길이 제한 없음입니다.
- 봇별 ‘탐색 속도 및 범위’에 모든 게시물을 매 사이클마다 검사하는 옵션을 추가했습니다. 기본은 꺼짐이며 현재 탐색 범위에 적용합니다.
- 추천수 조작 방지를 추가했습니다. 기본 꺼짐·3분 동안 10개 증가이며 시간·증가량을 정할 수 있습니다. 일반 검사와 별도로 관측하고 기준을 넘긴 개념글의 해제를 시도합니다.
- **실제 개념글 해제 성공은 실서버 미검증입니다.** 마이너 갤러리 실제 추천·관측·중지는 베타4에서 확인했고, 해제 요청·결과 확인 경로는 대체 응답으로 검증했습니다.
- [정식 APK](https://drive.google.com/file/d/1CGV-7LXujYeZ_xoWB0c3jQFM5VCuV2an/view) · [공식 매뉴얼·패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE)
- versionCode195. JVM Debug/Release 각798개, Android7·15 계측 각48개, lint 오류0, 기존 서명·DEX 검사 통과. 정확한 APK로 이전 정식/API24·beta4/API35 덮어 설치와 양 테마·설정·DB·스냅샷 보존을 확인했습니다.
- Drive 정식 파일 재다운로드 SHA256 일치, 1.7.0은 구버전 보관. 공식 Docs 서식·사진·PDF 검수 완료. 상세 결과: `releases/완장봇_v1.7.1_검증.json`.
- [갤러리 공지319번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=319) 게시 완료(2026-10-24). 익명 일반 작성 후 해당 글만 패치로 변경했으며, 비로그인 본문 일치·기존 패치27개 보존·319번만 추가를 확인했습니다.

---

# 1.7.1-beta4 — 마이너 갤러리 개념글 관리 인식 수정

- 추천수 조작 방지에서 마이너 갤러리의 개념글 관리 버튼을 인식하지 못하던 오류를 수정했습니다. 기존 미니 갤러리 인식과 보호 조건은 유지합니다.
- 기존 베타1~3의 도배 감지 개선·매 사이클 전체 검사·추천수 독립 관측 기능을 포함합니다.
- [APK](https://drive.google.com/file/d/1MoCb0IVFDkbgaElW9zXid8YIaEs_Z4y9/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1Xi7PZEUHQ6Jf-um7bfb1DfMoYO6rwsp1/view?usp=drivesdk) · 상세 검증: `releases/완장봇_v1.7.1-beta4_검증.json`
- JVM Debug/Release각798개, Android7·15 계측각48개, 정확한 서명 APK 업데이트·양 테마·설정/DB/스냅샷 보존을 검증했습니다.
- 실험실 마이너 갤러리의 소유 시험 글에 직접 추천1회(0→1)를 누르고, 배포 APK의 독립 관측·중지 및 일반 글 보존을 확인했습니다. 시험 글과 임시 자료는 정리했습니다.
- **실제 개념글 해제 성공은 미검증입니다.** 디시가 추천 기준10개에 미달한 시험 글의 등록을 거절했습니다. 해제 경로는 대체 응답으로 회귀 검증했으며, 사용자가 이 한계를 명시한 베타4 배포를 승인했습니다.
- 정식판은1.7.0이며 정식 승격·공지는 진행하지 않습니다.

---

# 1.7.1-beta3 — 추천수 조작 방지

- 봇 상세 → 자동화에서 추천수 조작 방지를 켤 수 있습니다. 기본은 OFF, 기준은3분 동안10개 증가이며 시간·증가량을 직접 바꿀 수 있습니다.
- 일반 검사와 독립적으로 추천 수를 관측하고, 실제 관측 간격 안에서 기준을 넘긴 개념글을 해제합니다. 4분 동안 증가한 값을3분으로 환산하지 않습니다.
- 기존 보호 설정·운영 시간·봇 중지와 연동하며 같은 글의 해제 중복을 방지합니다. 이전 베타의 도배 감지 개선과 매 사이클 전체 검사도 포함합니다.
- [APK](https://drive.google.com/file/d/1Jl6yCZmYJnBcYGs5_ao24OfMVkliNU0w/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1YAooDrwdTjP8vmiUUiS-QcqjSUwQjsll/view?usp=drivesdk) · 상세 검증: `releases/완장봇_v1.7.1-beta3_검증.json`
- Android7·15 계측 각48개와 정확한 서명 APK 업데이트·양 테마·데이터 보존을 검증했습니다. 소유 Test60 글315에서 실제 서비스의 독립 관측·중지와 일반 글 미처리를 확인했습니다. 서버의 추천 기준 미달로 실제 개념글 해제는 미검증이며, 감지·해제 전송 및 결과 확인 경로는 합성 표본·대체 응답으로 검증했습니다. 시험 글은 정리했습니다.
- 정식판은1.7.0입니다. 이번은 베타 배포이며 정식 승격·공지 없음.

---

## 1.7.1-beta2

- 봇별 `설정 → 탐색 속도 및 범위`에 ‘모든 게시물을 매 사이클마다 검사’를 추가했습니다. 기본값은 꺼짐입니다.
- 켜면 현재 탐색 범위의 글과 댓글을 제목·댓글 수·기존 검사 여부에 관계없이 매번 다시 검사합니다. 금지어 추가 후에도 같은 글을 다시 확인하며, 설정은 다음 사이클부터 적용됩니다.
- 탐색 범위·요청 간격·보호 설정은 유지하고, 기존 펌 게시물 재검사 옵션과 독립적으로 저장합니다. 설정 내보내기·가져오기·봇 복사에서도 유지됩니다.
- 검사량이 늘어 한 사이클이 길어질 수 있습니다. 정식판은1.7.0이며 이번 변경은 베타입니다.

- versionCode192. Debug·Release JVM 각766개, lint 오류0, Android7·15 계측 각42개(실패·건너뜀0), 정확한 서명 APK 업데이트·보존 각22항목 통과. 양 테마에서 새 옵션과 기존 펌 옵션 표시·저장을 확인했습니다.
- [베타 APK 다운로드](https://drive.google.com/file/d/1mGfDpN2p2M_q40rvdrp7kdikCZ5V_mHB/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1pdsOcTuWtUzg6MSBdDD5ZUgM30xHf8aD/view?usp=drivesdk). 개발 Drive 재다운로드 SHA256 일치. 상세 결과: `releases/완장봇_v1.7.1-beta2_검증.json`.
- 이번 검증은 오프라인 판정·에뮬레이터 UI/업데이트이며 추가 실서버 게시·삭제·차단은 하지 않았습니다. 정식 승격·공식 문서 갱신·공지 요청 없음.

## 1.7.1-beta1

- 도배 방지에 ‘최소 글자 수’ 직접 입력을 추가했습니다. 기본 8자이며 0으로 저장하면 길이 제한 없이 검사합니다. 제목과 본문에 각각 적용하고 백업·가져오기·봇 복사에서도 유지합니다.
- 제목 또는 본문 중 어느 한쪽이 반복 기준에 도달하면 감지합니다. 빈 본문끼리의 오탐을 막고, 본문이 이미지뿐이어도 반복 제목을 검사합니다. 최초 글 포함 처리와 기존 보호 설정을 유지합니다.
- 20자 미만 완전 일치 전용과 긴 본문 때문에 글 전체를 제외하던 제한을 제거했습니다. 유사도 설정은 짧은 글에도 적용합니다.
- versionCode191. Debug·Release JVM 각760개, lint 오류0, Android7·15 계측 각38개(실패·건너뜀0), 기존 서명·DEX 검사 통과. 정확한 서명 APK로 양 API에서1.7.0 업데이트·설정·DB·스냅샷 보존·양 테마 새 입력창을 확인했습니다.
- [베타 APK 다운로드](https://drive.google.com/file/d/15_aTjNDbUy670RZWBzOquX2qs6P3VF2H/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1lGCgcDVEC7mn8ALAz911yHpvC-0ANUPz/view?usp=drivesdk). 개발 Drive 재다운로드 SHA256 일치. 상세 결과: `releases/완장봇_v1.7.1-beta1_검증.json`.
- 정식판은1.7.0 유지. 정식 승격·공식 문서 갱신·공지와 이번 베타의 추가 실서버 게시/삭제/차단은 수행하지 않았습니다.

## 1.7.0 정식 릴리즈

- 정식 소스·태그 `v1.7.0`: `60a5275f8fb826a85529959fec9cc51d5330d091`. 배포와 공지 전체 완료.

- 같은 작성자 정보의 반복 내용을 감지하며 첫 글까지 함께 처리합니다. 확인 시간·반복 횟수·유사도는 조절할 수 있고 기본값은 10분·4개·85%입니다.
- 도배 방지 화면을 현재 동작 요약·감지 기준·검사 대상·개별 차단 설정으로 정리했습니다. 삭제·차단·보류 중에서 고르고, 기존 베타 보류 설정과 백업·복원 시 기본 처리 설정 상속을 유지합니다.
- versionCode190. Debug·Release JVM 각747개, lint 오류0, DEX·기존 서명 유지 검증 통과. Android7/15 계측 각35개 통과(실패·건너뜀0). 정확한 서명 APK로 이전 정식/API24 및 beta2/API35 업데이트, 설정·DB 행·스냅샷 보존과 밝은/어두운 UI·재시작 확인.
- [정식 APK](https://drive.google.com/file/d/1MIxnOLZfT8sf3ts8G1Rdf-qBz0smIfjk/view?usp=drivesdk) · 공식 매뉴얼·패치노트·처음 사용 가이드 갱신 완료. 이전1.6.2는 구버전 보관. [갤러리 공지307번](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=307) 익명 등록·해당 글만 일반→패치 변경·로그아웃 공개 검증 완료. 기존 패치26개 보존.
- 상세 검증·범위: `releases/완장봇_v1.7.0_검증.json`. beta1의 실제 삭제 시험을 이어받았으며 이번 정식 APK의 추가 실서버 차단/삭제 시험은 하지 않았습니다.

## 1.7.0-beta2

- 도배 방지 설정 화면을 개편했습니다. 숫자는 −/+ 버튼으로 바꾸면 바로 저장되고(‘기준 저장’ 버튼 제거), 화면 위에 현재 설정이 어떻게 작동하는지 한 문장으로 보여 줍니다. 감지 기준·검사 대상·개별 차단 설정으로 나누고, 대상을 모두 끄면 경고를 표시합니다.
- 처리 방식을 다른 필터와 같은 ‘개별 차단 설정’ 블록(삭제·차단·보류, 차단 기간·글 함께 삭제·차단 사유)으로 통일했습니다. 처음 값은 기존과 같은 ‘삭제’이며, beta1의 ‘삭제 없이 감지 기록만’ 사용자는 ‘보류’로 이어집니다. 반복 글 판정 방식은 그대로입니다.
- versionCode189. Debug·Release JVM 각744개, lint 오류0, DEX 통과, Android 15·7 계측 91·89개 실패0(실서버 opt-in 건너뜀 각6개). 서명 APK로 1.6.2→beta2(API35)·beta1→beta2(API24) 업데이트, 봇 보존·양 테마 도배 방지 화면 확인.
- 실서버 글 삭제·차단은 이번에 다시 시험하지 않았습니다. 상세 결과: `releases/완장봇_v1.7.0-beta2_검증.json`.
- [베타 APK 다운로드](https://drive.google.com/file/d/1A4jlKEaoW0Z9_zTK5plE-D48N39g45WD/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1g5nSD5Ow1SADxuuk8eRHP7TnG7diGqc0/view?usp=drivesdk). 개발 Drive 재다운로드본 SHA256 일치.

## 1.7.0-beta1

- 도배 방지를 같은 작성자 정보의 반복 글만 선별하는 방식으로 개선했습니다. 제목·본문·작성 시각이 기준에 맞으면 최초 글도 함께 삭제합니다.
- 기본 기준은 10분 안에 4개 이상·유사도 85%이며, 시간(1~60분)·횟수(2~20개)·유사도(85~100%)를 직접 바꿀 수 있습니다. ‘삭제 없이 감지 기록만’도 지원합니다.
- 화이트리스트·글번호 예외 보호, 봇·갤러리별 집계, 오래된 기록 만료·중지/재시작 초기화, 설정 변경 재검사와 내보내기/가져오기를 보완했습니다.
- versionCode188. Debug·Release JVM 각734개, lint 오류0, Android7·15 계측 각20개와 서명 APK 업데이트 검사 각24개 통과. 양 테마·설정·DB·스냅샷 보존을 확인했습니다.
- 완장봇 미니갤 테스트 탭에 소유 글3개를 4분30초·7분26초 간격으로 게시해 보호·감지 기록·최초 글 포함 삭제·정상 글 보존을 검증하고 모두 정리했습니다. 실서버 시험은 같은 소스의 Debug BotService로60분/2개/100% 기준에서 수행했습니다. 물리 기기·장시간 상시 운영은 미검증입니다.
- [베타 APK 다운로드](https://drive.google.com/file/d/19ZIWiHe8ak7cvBgbYmu2r5B5Lk48z6fx/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1Z-x2Qi4__iexuBRVyHDfTb5WKWky18jg/view?usp=drivesdk). 개발 Drive 재다운로드본 SHA256 일치. 상세 결과와 중간 실패·재검증 기록은 `releases/완장봇_v1.7.0-beta1_검증.json`을 참고하세요.

## 1.6.2 정식 배포 완료

- ID/IP 목록·필터 사용 여부·화이트리스트·처리 방식 변경 후 현재 탐색 범위의 기존 글과 댓글을 다시 검사하도록 수정했습니다. 설정이 그대로인 주기의 반복 상세 조회는 방지합니다.
- versionCode 187 / versionName 1.6.2. 검증된 beta1의 전체 이력을 보존하고 기능 코드 변경 없이 승격했습니다.
- Debug·Release JVM 각 705개, lint 오류 0, Android 7·15 계측 각 17개, 서명 APK 업데이트 각 22개 통과. 1.6.1→정식(API24)과 beta1→정식(API35)의 설정·DB 행·스냅샷 및 밝은·어두운 화면을 확인했습니다.
- 같은 베타 소스의 Debug BotService로 완장봇 미니갤 테스트 탭에서 화이트리스트 보호, 보류 후 삭제 전환, 대상 댓글만 삭제·정상 댓글 보존을 검증했습니다. 소유 시험 자료는 모두 정리했습니다. 실제 이용 제한(차단), 물리 기기, 장시간 상시 운영은 검증하지 않았습니다.
- [정식 APK 다운로드](https://drive.google.com/file/d/19NFkjqC2RWkFs3OSfvzvZ_RanzzTx7-0/view?usp=drivesdk) · [매뉴얼/패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU/edit) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE/edit). 문서 내용·서식·사진 보존과 PDF를 확인했고, 이전 1.6.1은 구버전으로 보관했습니다.
- APK SHA256: `0385f14e67f473c1171f1f18b03d223224d37d1173f4ff08a69a358c4985443b` (정식 Drive 재다운로드본 일치). 상세 결과: `releases/완장봇_v1.6.2_검증.json`.

- [완장봇 갤러리 공지](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=302): 익명 작성 후 해당 글만 일반→패치 분류로 변경했습니다. 로그아웃 상태에서 제목·본문·작성자와 공개 상태를 확인했고, 기존 패치25개를 보존하고302번만 추가됐습니다.

## 1.6.2-beta1

- ID/IP 목록·필터 사용 여부를 바꾼 뒤 기존 글과 댓글을 다시 검사하지 않던 문제를 수정했습니다. 화이트리스트나 처리 방식 변경도 현재 탐색 범위에 반영됩니다.
- 완장봇 미니갤 테스트 탭에서 실제 서비스로 보호·보류·대상 댓글 삭제·정상 댓글 보존을 확인했습니다. 시험 자료는 정리했습니다.
- Debug·Release JVM 각 705개, Android 7·15 계측 각 17개와 서명 APK 업데이트 각 22개 검사 통과. 상세 범위는 검증 JSON을 참고하세요.
- [APK 다운로드](https://drive.google.com/file/d/1ULoJPPO2v4KqKwpYVl_O7J8uWtfw-HKg/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1rZow10qlZ7J8LYukJKYCjHGnLQtNEosw/view?usp=drivesdk)

## 1.6.1 정식 배포 완료

- 봇을 끈 직후 같은 봇이나 다른 봇을 켰을 때 실행되지 않던 문제를 수정했습니다. 실행 스위치·실행 중인 봇 수와 목록 재정렬 후 상태 표시도 보완했습니다.
- versionCode 185 / versionName 1.6.1. beta1 전체 이력을 이어받아 승격했습니다.
- Debug·Release JVM 각 699개, 양쪽 lint 오류 0, DEX·서명 검사 통과. Android 7(API24)·15(API35) 격리 에뮬레이터에서 각 16개 계측 검사와 재시작 24사례(중지→시작 간격 20조합 포함)가 통과했습니다.
- 서명된 정식 APK로 1.6.0→1.6.1(API24), 1.6.1-beta1→1.6.1(API35) 업데이트 및 각 18개 검사 통과. 라이트·다크 화면, 실행 수 2→1→0, 설정·DB 행·스냅샷 보존을 확인했습니다.
- APK SHA-256: `2379a720321da4c5ee99cab910051fd290201cbc18f7220c1abbbb284003738e` (정식 Drive 재다운로드본 일치). 1.6.0은 구버전 폴더에 보관했습니다.
- [정식 APK 다운로드](https://drive.google.com/file/d/1MvowyPIuRrDLlx2t96jO1gOE0qhFvGzD/view?usp=drivesdk) · [매뉴얼/패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU/edit) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE/edit). 문서 기준 버전과 새 패치노트를 갱신하고 기존 내용·사진·스타일 보존 및 PDF를 확인했습니다.
- 검증 원장: `releases/완장봇_v1.6.1_검증.json`. 정식 검증 중 발견한 검사 타이밍 문제 2건은 테스트 보완 후 양 API 전체 재검증을 통과했습니다. 실서버 조치·로그인 계정 장시간 운영·물리 기기 검증은 하지 않았습니다.

- [완장봇 갤러리 패치노트](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=298): 비로그인 작성 후 해당 글만 일반→패치 분류로 변경했습니다. 로그아웃 상태에서 제목·본문·익명 작성자와 공개 상태를 확인했으며, 기존 패치 24개를 보존하고 새 글 1개만 추가됐습니다.

## 1.6.1-beta1

- 봇을 끈 직후 같은 봇이나 다른 봇을 켰을 때 실행되지 않던 문제를 수정했습니다.
- 목록·상세 화면의 실행 스위치와 실행 중인 봇 수가 변경된 상태를 반영하고, 목록 순서를 바꿔도 봇별 실행 상태를 유지합니다.
- [APK 다운로드](https://drive.google.com/file/d/1wBNiNUAFDmmaKVO77U6m5YCbSzBuMqH4/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1v5b5GugcuqWZ4loMGg4DSr-35nlliJWI/view?usp=drivesdk)

## 1.6.0 정식 배포 완료

- 1.5.3 이후 정식판 변경: 봇 화면 하단 탭(홈·필터·자동화·로그·설정)과 홈 요약, 예약 끌올·자동 탭 분류, 목록별 원격 목록 연결, 금지어·유동 필터 켜기/끄기, 전체 디자인·다크 모드 정리.
- versionCode 183 / versionName 1.6.0. 정식 APK: `releases/완장봇_v1.6.0.apk`. master의 1.5.3 배포 기록을 병합한 `release/1.6.0`에서 승격했습니다.
- Debug·Release JVM 테스트 각 699개(clean 빌드), 양쪽 lint 오류 0, DEX 검사 통과. 정식 APK로 1.5.3→1.6.0(API 24·35)·beta3→1.6.0(API 35) 덮어 설치, 봇 유지·크래시 없음 확인.
- APK SHA-256: `65582967c63919a038c3fa58318294db79ddca70b6421e0850195b7a2c84ef8d` (Drive 정식 폴더 재다운로드본 일치). 1.5.3 APK는 `구버전` 폴더로 옮겼습니다.
- [정식 APK 다운로드](https://drive.google.com/file/d/1xU0t_13B1gCtMF3Wm3NEYntE5RJ9eVAr/view?usp=drivesdk) · [매뉴얼/패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU/edit) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE/edit). 두 문서의 위치 안내·새 기능 절·패치노트를 갱신하고 스크린샷을 1.6.0 화면으로 교체했습니다.
- 검증 기록: `releases/완장봇_v1.6.0_검증.json`. 실서버 조치·장시간 운영 검증은 하지 않았습니다.
- [완장봇 갤러리 패치노트](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=296): 비로그인 작성, 관리자 권한으로 해당 글만 일반→패치 분류 변경, 로그아웃 화면에서 확인.

## 1.6.0-beta3

- 화면 구성을 새로 정리했습니다. 기능과 저장된 설정은 그대로입니다.
- 봇 상세 화면을 하단 탭(홈·필터·자동화·로그·설정)으로 나눴습니다. 한 화면에 모여 있던 항목을 성격별로 찾을 수 있습니다.
- 홈 탭에서 관리 중인 갤러리, 켜진 필터, 자동화 상태를 한눈에 보고 활동 로그·DB 기록·설정 내보내기로 바로 이동합니다.
- 관련 설정을 하나의 목록 카드로 묶고, 아이콘·여백·색을 통일했습니다. 다크 모드에서도 대화상자와 메뉴가 같은 색을 따릅니다.
- 봇 목록에 실행 상태 표시를 추가하고, 봇 추가·불러오기·DB 기록 버튼을 정리했습니다.
- 활동 로그의 내보내기·디버그·삭제는 오른쪽 위 메뉴로 옮겼습니다.
- [APK 다운로드](https://drive.google.com/file/d/1hMc1T6cI8B3HjLX96W423WoYXa56h7CK/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1xV0NEEZtTWHNNJ4gxdx3CQGOKk6mbvSe/view?usp=drivesdk)

## 1.6.0-beta2

- 예약 끌올·자동 탭 분류의 상세 화면 상단을 기존 필터 화면과 통일했습니다.
- 자동 탭 분류를 일반·우회 키워드의 줄바꿈 목록과 큰 편집창으로 개선하고, 규칙 화면을 정리했습니다.
- 금지어·유동 필터에 마스터 토글을 추가했습니다. 끄면 하위 설정을 보관하고 비활성화합니다.
- [APK 다운로드](https://drive.google.com/file/d/1fM50P7kBvPAtFlVzPiMgwK8OXUvmJfyz/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1iNt9e7ojXFHogs-iViQn3jByJoy4DgdK/view?usp=drivesdk)

## 1.6.0-beta1

- 자동 탭 분류의 권한 판정을 보완해, 관리 버튼과 말머리 변경 메뉴가 있어도 권한 확인에 실패하던 경우를 수정했습니다.
- 새 기능을 포함한 개발 버전을 1.6.0으로 변경했습니다. 이전 베타의 설정·규칙·DB를 유지하며 업데이트합니다.
- [APK 다운로드](https://drive.google.com/file/d/13OyI0NYFcvo46jOSfN7bTwNsRh1cnye2/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1sVLlr2FElDWixkgHjqMyHxfmKKH9DAjL/view?usp=drivesdk)

## 1.5.4-beta3

- 모바일 주소도 같은 방식으로 인식하고, 한 봇의 여러 갤러리에 자동 탭 분류 규칙을 따로 설정할 수 있습니다.
- 각 필터의 연필 왼쪽 구름 버튼에서 원격 목록을 따로 연결합니다. 목록별로 주소·유형·사용 여부를 정하고, 구분 열 없이 단순 문자열 목록을 불러옵니다.
- 예약 끌올 시각을 직접 입력하는 대신 시계 선택창에서 추가·변경합니다.
- [APK 다운로드](https://drive.google.com/file/d/1MPb2VZimN8869KOGt1MfANtWdqKKNsWX/view) · [사용 안내](https://drive.google.com/file/d/181VXnNdqmWvottHSPBCD46IfGqy8LdGt/view)

## 1.5.4-beta2

- ‘관리 자동화’에서 갤러리 설정 자동 갱신, 예약 끌올, 자동 탭 분류를 각각 설정합니다.
- ‘원격 목록’을 기본 탐색 설정으로 옮겼습니다.
- 봇 상세 화면에서는 켜고 끄고, 항목을 눌러 상세 설정을 엽니다. 긴 설명은 도움말로 옮겼습니다.
- 기존 예약·분류 규칙·원격 주소·로컬 목록은 그대로 유지됩니다.

## 1.5.4-beta1

- 예약한 시간에 지정한 글을 끌올할 수 있습니다.
- 제목·본문의 키워드에 맞춰 글을 지정한 탭으로 옮길 수 있습니다.
- GitHub JSON 또는 Google Sheets CSV 목록을 불러와 기존 로컬 목록과 함께 사용할 수 있습니다.

봇 상세 설정의 **게시글 자동화 · 원격 목록**에서 설정합니다. 세 기능은 직접 켜야 작동하며, 시트를 자동으로 공개하거나 로컬 목록을 지우지 않습니다. 끌올·탭 이동은 관리 권한이 있는 마이너/미니 갤러리를 대상으로 합니다.

원격 목록 예시: `docs/examples/remote-lists.json`, `docs/examples/remote-lists.csv`. Google Sheets는 첫 행에 `type,value`를 두고 `normal`, `bypass`, `user_blacklist`, `nickname_blacklist`, `nickname_bypass_blacklist` 중 하나와 값을 입력합니다. CSV 게시/내보내기 주소는 기존 열람 권한으로 접근 가능해야 합니다. 접속에 실패하면 같은 주소의 마지막 정상 목록을 유지합니다.

## 1.5.3 정식 배포 완료

- 도배 방지의 최근 활동 기록이 보관 한도를 넘어 오래된 항목만 남으면 감지가 멈출 수 있던 문제를 수정했습니다. 정식판 간 변경은 이 수정과 버전 승격입니다.
- versionCode 176 / versionName 1.5.3. 정식 APK: `releases/완장봇_v1.5.3.apk`.
- Debug·Release JVM 테스트 각 621개, 양쪽 lint 및 Release 빌드 통과. beta1 API 24 계측 51개, API 35 전체 재실행 53개 통과(실패·오류·건너뜀 0).
- API 35 격리 에뮬레이터에서 1.5.2→1.5.3 및 beta1→1.5.3 덮어 설치, 테스트 데이터 표식 보존, 앱 기동 확인. 기존 정식·beta1과 서명 인증서 일치. 실제 DC 계정 장시간 운영 검증은 하지 않았습니다.
- APK SHA-256: `f98a87f70765ea539e65371a9f89403e180cbe984e2d97a23b13608c37179140` (기기 설치본과 Drive 재다운로드본 일치).
- [정식 APK 다운로드](https://drive.google.com/file/d/1rWGk_iYgyB4WLxO5opIV234FfKd0LuqY/view?usp=drivesdk) · [매뉴얼/패치노트](https://docs.google.com/document/d/1AHVTh0MBFlqyCkFmPma0uYkU5k4g-hMTcOMmh6LGeGU/edit) · [처음 사용 가이드](https://docs.google.com/document/d/1aJNupe_DjjzQy0DWMkbSe_p6S0-ilclpN5vbVFMiZvE/edit).
- [완장봇 갤러리 패치노트](https://gall.dcinside.com/mini/board/view/?id=armbandbot&no=294): 비로그인 작성, 관리자 권한으로 해당 글만 일반→패치 분류 변경, 로그아웃 화면에서 확인.
- 승격 소스/태그: `6e3ac364a3e6e29b0b9b600142a8b0f672a503fa` / `v1.5.3`.

## 1.5.3-beta1 배포 준비

- 장시간 실행 뒤 도배 감지 이벤트가 최대 보관 수를 넘었을 때 최신 글 대신 오래된 글만 남아 감지가 멈출 수 있던 문제를 수정했습니다.
- 봇을 강제로 정리할 때 해당 봇의 도배 감지 기록도 함께 비우도록 보강했습니다.
- JVM Debug·Release 테스트, lintDebug·lintVitalRelease, release APK 빌드, 서명·DEX 검사와 API 24·35 에뮬레이터 설치·실행 확인을 통과했습니다.
- versionCode 175 / versionName 1.5.3-beta1
- APK: `완장봇_v1.5.3-beta1.apk`
- SHA-256: `1a20046b6213a6e919cebecb7a80587768d22519a6674da3b5480399035120c3`
- [APK 다운로드](https://drive.google.com/file/d/1JNYSvFby_TVd6tp18amEEGFgtnbUEXuQ/view?usp=drivesdk) · Drive 파일 ID: `1JNYSvFby_TVd6tp18amEEGFgtnbUEXuQ`

## 1.5.2-beta3 배포 완료

- 독립 검사 기록·작동 시간대 설정을 주변 설정과 같은 카드·스위치 형태로 정리했습니다.
- 검사 목록의 깔때기 버튼에서 갤러리·검사 범위를 함께 선택하고 적용합니다. 취소·뒤로가기·창 밖 터치는 기존 선택을 유지합니다.
- 기본 전체 범위 요약과 공용 행의 범위 배지를 숨기고, 범위를 좁힌 경우에만 요약을 표시합니다. 새 깔때기·필터 창은 앱의 밝은/어두운 테마에 맞춰 읽기 쉽게 수정했습니다.
- 초기화는 갤러리·검색·체크 행과 무관하게 적용된 검사 범위 전체를 지웁니다. 검사 범위가 전체이면 조치 이력까지 삭제하므로 먼저 DB를 백업하세요.
- [APK 다운로드](https://drive.google.com/file/d/1fuXQbxIpQO5EoHE5vuympZ6fX_nTkb5J/view) · [사용 안내](https://drive.google.com/file/d/1mQSvndMH1o3Qk_CLKcMb3aGzPUkPi8Jr/view)
- JVM 603개, API 24 40개·API 35 42개 통과(실패·오류·건너뜀 0). API 24는 API 26 이상 픽셀 검사 2개가 대상에서 제외됩니다. lintRelease 오류 0·경고 73, 서명·DEX 검사 통과.
- 최종 APK의 양 API 밝은/어두운 필터·설정 화면을 확인했습니다. 오프라인 합성 데이터 검증이며 실제 계정 연동·삭제·차단·장시간 반복 운용 및 측정된 접근성 준수를 보장하지 않습니다.
- versionCode 172 / versionName 1.5.2. APK·안내문 Drive 메타데이터 및 재다운로드 SHA-256 일치 확인.
- 소스 커밋: `093d141aae3eaabcbad6bcc2986d49113eaa47a3`
- APK SHA-256: `4460c3dcf81b2dea1ccc76f6bc3833f5009bcebc9d431ef2a8407dbb217d4329`
- 검증 근거: `releases/1.5.2-beta3-verification.json`. 정식 Google Docs는 수정하지 않았습니다.

## 1.5.2-beta2 배포 완료

- 한 봇에 여러 작동 시간대를 추가·편집·삭제할 수 있습니다. 야간 구간과 떨어진 구간을 함께 지정하고, 옵션을 꺼도 목록을 유지합니다.
- 갤러리 선택 아래에서 전체 / 공용 / 봇별 독립 검사 기록을 전환합니다. 범위 변경 중 오래된 검색 결과가 새 화면을 덮지 않도록 보강했습니다.
- 범위 초기화는 선택한 검사 범위 전체에 적용됩니다. 전체 탭의 초기화는 조치 이력까지 삭제하므로 먼저 백업하세요.
- [사용 안내](https://drive.google.com/file/d/1FnBj5h1Spf5Po7WyOZxFbEVvvu8r2_lE/view) · [APK 다운로드](https://drive.google.com/file/d/1ALI5Wg8up-rJOFZFUNyXAH-TGvH9Ii1H/view)
- JVM 596개, API 24·35 계측 각각 31개 통과(실패·오류·건너뜀 0). lintRelease·서명·DEX 검사 통과.
- 최종 APK로 양 API에서 독립 기록 탭과 시간대 편집·동일 시각 거부·재진입 보존을 확인했습니다. 다크 DB 일부 비선택 글자는 대비가 약하며 접근성 기준 충족을 측정하지 않았습니다.
- versionCode 171 / versionName 1.5.2. APK·안내문 Drive 메타데이터와 재다운로드 SHA-256 일치 확인.
- 소스 커밋: `bc85909e9794bd6a02f6b894e7fd309cd8596cab`
- APK SHA-256: `a391c4845a74fa318ce80b30aa118aa0e9a4811f1a6c3db9c2f07748c66c9ab2`
- 검증 근거: `releases/1.5.2-beta2-verification.json`. 이번 최종 검증은 오프라인 UI/자동 테스트이며 실제 계정 연동·장시간 운용 검증은 아닙니다.

## 1.5.2-beta1 배포 완료

### 주요 변화
- 봇마다 검사 기록을 분리해 같은 갤러리에 서로 다른 필터를 적용할 수 있습니다.
- 매일 작동할 시간대를 지정하고, 시간대 밖에서는 실행 스위치를 켠 채 예약 대기할 수 있습니다.
- 봇별 검사 기록 조회·초기화와 백업·복원에서 다른 봇의 기록과 스냅샷을 보호합니다.

### 사용 안내
- [독립 검사 기록과 작동 시간대](docs/independent-records-and-schedules.md)
- 정식판이 아닌 개발용 베타입니다. 기존 DB를 백업한 뒤 설치하세요.

### 검증 및 배포
- JVM 테스트 564개, API 24·35 계측 테스트 각각 19개 통과.
- lint 오류 0개, release 빌드·서명·DEX 한도와 양 기기의 봇 상세 화면 진입 확인.
- APK와 사용 안내문을 개발용 Drive 폴더에 업로드하고 재다운로드 SHA-256 일치를 확인했습니다.
- [APK 다운로드](https://drive.google.com/file/d/1nqhqyg0b3VojIT8zrqupqzg1gJjvscle/view?usp=drivesdk) · [사용 안내](https://drive.google.com/file/d/1RkrPZ5iYFFNcp7rDs_qpphn8G0gFWzCK/view?usp=drivesdk)
- 소스 커밋: `a58fab64befcb3ad5259a7ca6689380ff7ff1252`
- APK SHA-256: `106c57502fd798f3ad6cfc0c407f2bf53ed26c1aba63f4275982f085e65b2262`
- 실제 DC 로그인·삭제·차단 및 장시간 운용은 이번 자동 검증에 포함하지 않았습니다.

## 1.5.1-beta9 배포 준비

### 주요 변화
- DB 대시보드 검색창 안내를 `검색`으로 간단히 줄였습니다.
- 검색창 오른쪽의 깔대기 버튼에서 검색 범위를 선택할 수 있습니다.
  - 글 번호, 글 작성자, 글 제목, 글 내용, 댓글 작성자, 댓글 내용
  - 전체가 아닌 일부 범위를 선택하면 검색창 아래에 현재 범위를 한 줄로 표시합니다.
  - 선택한 검색 범위는 앱을 다시 열어도 유지됩니다.
- 검색 결과의 일치 항목을 작은 사각형 배지로 바꿔 카드 높이가 불필요하게 늘어나지 않도록 했습니다.
- 전체 목록, 차단 내역, 보류 내역에 같은 검색 범위와 배지 UI를 적용했습니다.
- 검색어 입력·검색 범위 변경·새로고침·DB 초기화가 겹쳐도 이전 검색 결과가 뒤늦게 화면을 덮지 않도록 비동기 결과 검사를 보강했습니다.
- Room DB 버전과 구조는 그대로 유지하며 DB 마이그레이션은 없습니다.

### 검증
- `clean testDebugUnitTest testReleaseUnitTest lintDebug lintVitalRelease assembleRelease`: 통과
- 단위 테스트: Debug 408개 + Release 408개, 실패·오류·건너뜀 0개
- 독립 명세·코드 품질 검토: 검색 범위 저장·접근성·동시 검색/DB 초기화 경쟁을 보강한 뒤 Critical/Important 차단 이슈 없음
- APK manifest: `versionCode 168`, `versionName 1.5.1` (beta8의 167보다 증가)
- APK 서명: v2 검증 통과, beta8과 같은 인증서 SHA-256 `06fb3453e0f0d73a33dc8676cc118096d2c72e2d8d085635211c5371999deb7f`
- DEX: 3개, 최소 method ID 여유 187개, 최소 field ID 여유 30,527개
- 현재 빌드 환경에는 실행 가능한 Android 기기가 없어 실제 기기 UI E2E는 미실시

### 개발 배포
- 파일: `완장봇_v1.5.1-beta9.apk`
- 크기: 13,010,990 bytes
- SHA-256: `92973ebc82bc82839c2f03d8b8c842cfeab9c635561427c26486d41799891d88`
- Drive 파일 ID: `1wxSNh6Wr8-BAK9zpi_rLL53lL_Rk_etG`
- Drive 링크: https://drive.google.com/file/d/1wxSNh6Wr8-BAK9zpi_rLL53lL_Rk_etG/view?usp=drivesdk
- 업로드 후 재다운로드 SHA-256 일치 확인

## 1.5.1-beta8 배포 준비

### 주요 변화
- Groq AI 필터의 기본 모델을 종료된 `llama-3.3-70b-versatile`에서 `openai/gpt-oss-120b`로 변경했습니다.
- 기존 Groq 설정도 앱 실행 시 자동으로 현재 모델로 전환합니다.
  - `llama-3.3-70b-versatile` → `openai/gpt-oss-120b`
  - `llama-3.1-8b-instant` → `openai/gpt-oss-20b`
- Groq에서 사용자가 직접 입력한 다른 모델과 다른 AI 제공자의 모델 설정은 변경하지 않습니다.
- 앱 화면을 열기 전에 자동 복구되는 봇과 과거 설정을 가져온 봇에도 모델 전환이 먼저 적용됩니다.
- AI 모델 입력 도움말의 Groq 예시도 새 기본 모델로 교체했습니다.
- Room DB 버전과 구조는 그대로 유지하며 DB 마이그레이션은 없습니다.

### 검증
- `clean testDebugUnitTest testReleaseUnitTest lintDebug lintVitalRelease assembleRelease`: 통과
- 단위 테스트: Debug 382개 + Release 382개, 실패·오류·건너뜀 0개
- 독립 코드 리뷰: 자동 복구·설정 가져오기 경로를 보강한 뒤 차단 이슈 없음
- APK manifest: `versionCode 167`, `versionName 1.5.1` (beta7의 166보다 증가)
- APK 서명: v2 검증 통과, beta7과 같은 Android Debug 인증서 SHA-256 `06fb3453e0f0d73a33dc8676cc118096d2c72e2d8d085635211c5371999deb7f`
- DEX: 3개, 최소 method ID 여유 187개, 최소 field ID 여유 30,527개
- 현재 빌드 환경에는 실행 가능한 Android 기기가 없어 실제 Groq 호출 E2E는 미실시

### 개발 배포
- 파일: `완장봇_v1.5.1-beta8.apk`
- 크기: 12,994,606 bytes
- SHA-256: `24fa324e61744aa62af50ee21dd80aa9a893916dad94758bafef2ff71c169fcf`
- Drive 파일 ID: `1Qa8PmSRK45tlonT-5WO5w2u_fcluyrIt`
- Drive 링크: https://drive.google.com/file/d/1Qa8PmSRK45tlonT-5WO5w2u_fcluyrIt/view?usp=drivesdk
- 업로드 후 재다운로드 SHA-256 일치 확인

## 1.5.1-beta7 배포 준비

### 주요 변화
- DB 대시보드의 `전체 목록`, `차단 내역`, `보류 내역`에서 저장된 글을 통합 검색할 수 있습니다.
  - 글 번호, 글 작성자, 글 제목, 글 내용, 댓글 작성자, 댓글 내용을 대소문자 구분 없이 검색합니다.
  - 각 결과에 `일치: 글 번호 · 글 작성자 · 글 제목 · 글 내용 · 댓글 작성자 · 댓글 내용` 중 실제로 일치한 항목만 표시합니다.
- DB에 바로 저장된 정보뿐 아니라 최초·최신 스냅샷의 제목·작성자·본문·댓글도 함께 검색합니다.
  - 과거 단일 스냅샷과 백업에서 복원한 스냅샷도 지원합니다.
  - 검색할 때는 앱 캐시 안의 정상적인 스냅샷 HTML만 읽도록 경로를 제한했습니다.
- 검색어 입력을 잠시 기다린 뒤 검색하고, 새 검색이나 새로고침이 시작되면 이전 작업 결과가 뒤늦게 화면을 덮지 않도록 했습니다.
- 검색 문서와 스냅샷을 제한된 크기로 재사용해 같은 검색 범위를 반복해서 읽는 부담을 줄였습니다.
- 검색 입력창 안내 문구가 밝은 테마에서도 잘 보이도록 색상을 수정했습니다.
- Room DB 버전과 구조는 그대로 유지하며 마이그레이션은 없습니다.

### 검증
- `clean testDebugUnitTest testReleaseUnitTest lintDebug lintVitalRelease assembleRelease`: 통과
- 단위 테스트: Debug 377개 + Release 377개, 실패·오류·건너뜀 0개
- 독립 코드 리뷰: 검색 정확성·취소 경쟁·캐시 상한·스냅샷 경로 보안을 보강한 뒤 Critical/Important 차단 이슈 없음
- APK manifest: `versionCode 166`, `versionName 1.5.1` (beta6의 165보다 증가)
- APK 서명: v2 검증 통과, Android Debug 인증서 SHA-256 `06fb3453e0f0d73a33dc8676cc118096d2c72e2d8d085635211c5371999deb7f`
- DEX: 3개, 최소 method ID 여유 187개, 최소 field ID 여유 30,527개, invoke-range 보수 상한 여유 7개

### 개발 배포
- 파일: `완장봇_v1.5.1-beta7.apk`
- 크기: 12,994,606 bytes
- SHA-256: `272835840aeabcd4cb628b003088ab824243a90eef953779c7b37b79644dcd0f`
- Drive 파일 ID: `1QVFUNJwMDdTr0IhTrMCdybSshzvtV7Df`
- Drive 링크: https://drive.google.com/file/d/1QVFUNJwMDdTr0IhTrMCdybSshzvtV7Df/view?usp=drivesdk
- 업로드 후 재다운로드 SHA-256 일치 확인

## 1.5.1-beta6 배포 준비

### 주요 변화
- 저장 HTML에서 실제 iframe은 제거하되 원래 동영상 위치에 검은 화면·재생 아이콘·안내 문구가 있는 정적 디시 플레이어 모양을 남깁니다.
- 기본 스냅샷 뷰어에서 저장된 동영상 카드를 누르면 앱 내부 전용 플레이어로 재생합니다.
  - 저장 당시 원문 글 주소를 디시 플레이어 요청에 함께 전달합니다.
  - 앱이 백그라운드로 가거나 재생 화면을 닫으면 플레이어를 일시정지·종료합니다.
- 주소 정보가 없는 과거 스냅샷은 기존 정적 문구만 표시하고 재생 버튼을 임의로 만들지 않습니다.
- 최초·최신 스냅샷은 각 파일에 저장된 당시 동영상 정보를 독립적으로 표시합니다.
- 동영상과 텍스트·이미지가 같은 영역에 있어도 원래 순서를 유지합니다.
- 정확한 디시 동영상 플레이어 주소와 숫자 동영상 번호만 허용하며, 복원할 때 동영상 주소와 원문 글 주소를 다시 검사합니다.

### 검증
- `clean testDebugUnitTest testReleaseUnitTest lintDebug lintVitalRelease assembleRelease`: 통과
- 단위 테스트: Debug 337개 + Release 337개, 실패 0개
- 독립 코드 리뷰: 생명주기 일시정지와 혼합 본문 순서 보존을 보강한 뒤 Critical/High 차단 이슈 없음
- 실제 디시 플레이어 응답에서 JavaScript 없이 재생 가능한 HTML5 `<video>` 요소 확인
- APK manifest: `versionCode 165`, `versionName 1.5.1` (beta5의 164보다 증가)
- APK 서명: v2 검증 통과, beta5와 같은 Android Debug 인증서
- DEX: 3개, 최소 method ID 여유 187개, 최소 field ID 여유 30,527개, invoke-range 보수 상한 여유 7개
- 현재 빌드 환경에는 실행 가능한 Android 기기가 없어 실제 기기 터치 재생 E2E는 미실시

### 개발 배포
- 파일: `완장봇_v1.5.1-beta6.apk`
- 크기: 12,978,222 bytes
- SHA-256: `333dcbc02f959b5d846467eae7cbfaadf6d3f9885e9f4197da59949c1eb9f170`
- Drive 파일 ID: `1QQRifFRz8AhRGaKLix5UlawRWa4h_0mf`
- 업로드 후 재다운로드 SHA-256: 일치 확인

## 1.5.1-beta5 배포 준비

### 주요 변화
- 디시의 갤로그 응답 형식 변경으로 깡계 판정이 일시적으로 실패하던 문제를 수정했습니다.
  - 글·댓글 수 뒤에 추가 숫자 항목이 붙는 현재 응답과 기존 응답을 모두 인식합니다.
  - 깡계 작성자의 디시 동영상 첨부 글이 갤로그 응답 형식 오류로 정상 통과하던 문제를 해결했습니다.
  - 응답에 숫자가 아닌 값이나 비정상 항목이 섞이면 기존처럼 조치하지 않고 다음 검사에서 다시 시도합니다.

### 검증
- `clean testDebugUnitTest testReleaseUnitTest lintDebug lintVitalRelease assembleRelease`: 통과
- 단위 테스트: Debug 332개 + Release 332개, 실패 0개
- 독립 코드 리뷰: 유니코드 숫자 허용 범위를 ASCII 숫자로 제한하고 범위 초과 회귀 테스트를 보강한 뒤 Critical/High 차단 이슈 없음
- APK manifest: `versionCode 164`, `versionName 1.5.1`
- APK 서명: v2 검증 통과, beta4와 같은 Android Debug 인증서
- DEX: 3개, 최대 method ID 65,349개(여유 187개), 최대 명시적 호출 인자 248개(한도 255)

### 개발 배포
- 파일: `완장봇_v1.5.1-beta5.apk`
- 크기: 12,961,838 bytes
- SHA-256: `1417f0c83e8ebb05dfdefd5255e3b1481259b99e5ad5b38218cb756a386a5af1`
- Drive 파일 ID: `1B5NUCo0dsz0ehMlFe_ECsYEJX5K44uWU`
- 업로드 후 재다운로드 SHA-256 일치 확인

## 1.5.1-beta4 배포 준비

### 주요 변화
- `깡계 필터`에 `깡계 디시 동영상 첨부 금지 (게시글)` 설정을 추가했습니다.
  - 설정을 켜면 깡계 기준에 해당하는 작성자가 본문에 첨부한 디시 자체 동영상만 깡계 필터의 삭제·차단·보류 정책으로 처리합니다.
  - 비깡계 글, 유튜브·보이스리플·일반 iframe, 펌 원문 카드의 동영상은 이 설정으로 처리하지 않습니다.
  - 설정은 기본적으로 꺼져 있으며 백업 내보내기·가져오기에 포함됩니다.
- 설정을 처음 켠 뒤 현재 탐색 범위의 기존 동영상 표시 글을 한 번 다시 확인합니다.
  - 페이지·상세 요청, 조치 또는 깡계 판정용 갤로그 조회가 실패하면 다음 사이클에 다시 시도합니다.
  - 다른 필터가 먼저 처리한 글은 중복 처리하지 않으면서 완료 상태를 정상 반영합니다.

### 검증
- `clean testDebugUnitTest testReleaseUnitTest lintDebug lintVitalRelease assembleRelease`: 통과
- 단위 테스트: Debug 331개 + Release 331개, 실패 0개
- 독립 코드 리뷰: 실패 전파·갤로그 응답 검증 보완 후 Critical/High 차단 이슈 없음
- APK manifest: `versionCode 163`, `versionName 1.5.1`
- APK 서명: v2 검증 통과, beta3와 같은 Android Debug 인증서
- DEX: 3개, 최대 method ID 65,349개(여유 187개), 최대 명시적 호출 인자 247개(한도 255)

### 개발 배포
- 파일: `완장봇_v1.5.1-beta4.apk`
- 크기: 12,961,838 bytes
- SHA-256: `8367fd29e444fbb8b9400ac187608d29a26731c9be7c1f53c2cd0086f243f5a6`
- Drive 파일 ID: `1Ptbs8XVV3Ta2tR73UMuxLS6pusT0UyFO`
- 업로드 후 재다운로드 SHA-256 일치 확인

## 1.5.1-beta3 배포 준비

### 주요 변화
- `유동 필터`에 `유동 디시 동영상 첨부 금지 (게시글)` 설정을 추가했습니다.
  - 설정을 켜면 유동 작성자가 본문에 첨부한 디시 자체 동영상만 유동 필터의 삭제·차단·보류 정책으로 처리합니다.
  - 회원 글, 유튜브·보이스리플·일반 iframe, 펌 원문 카드의 동영상은 이 설정으로 처리하지 않습니다.
  - 설정은 기본적으로 꺼져 있으며 백업 내보내기·가져오기에 포함됩니다.
- 설정을 처음 켠 뒤 현재 탐색 범위의 기존 동영상 표시 글을 한 번 다시 확인합니다.
  - 페이지·상세 요청이나 조치가 실패하면 다음 사이클에 다시 시도합니다.
  - 이미 보류된 글은 중복 보류하지 않되, 펌 재검사와 겹친 글은 필요한 검사를 생략하지 않습니다.
- 스냅샷에서는 디시 동영상 플레이어를 실행하지 않고 `디시 동영상 첨부` 증거 카드로 안전하게 보존합니다.

### 검증
- `clean testDebugUnitTest testReleaseUnitTest lintDebug lintVitalRelease assembleRelease`: 통과
- 단위 테스트: Debug 323개 + Release 323개, 실패 0개
- 독립 코드 리뷰: Critical/High 차단 이슈 없음
- APK manifest: `versionCode 162`, `versionName 1.5.1`
- APK 서명: 검증 통과, beta2와 인증서 SHA-256 일치
- DEX: 3개, 최대 method ID 65,349개(여유 187개), 최대 호출 인자 246개(한도 255)

### 개발 배포
- 파일: `완장봇_v1.5.1-beta3.apk`
- 크기: 12,961,838 bytes
- SHA-256: `4040b74d463f54bb73ff95ab92b5ae7e4ca24dd2dc0a313455b7613368266ef2`
- Drive 파일 ID: `116PMkXbH_Za0M_oX0puS-UXTByZB06pR`
- 업로드 후 재다운로드 SHA-256 일치 확인

## 1.5.0 정식 릴리즈 완료

### 주요 변화
- 펌 게시글 원문 검사를 추가했습니다.
  - 디시인사이드가 실제 펌 게시글로 표시하는 글은 바깥 글과 함께 원문의 제목·본문·작성자가 넣은 링크와 이미지 정보도 기존 필터 및 AI 필터에서 검사합니다.
  - 제목에 `(펌)`을 직접 적은 일반 글은 펌 전체 차단 대상으로 잘못 처리하지 않습니다.
  - 원문에서 위반이 발견돼도 현재 갤러리에 올라온 바깥 펌 글과 그 작성자를 처리하며, 화이트리스트로 보호한 작성자는 제외합니다.
  - 원문이 삭제됐거나 잠시 불러오지 못해도 바깥 글 검사는 계속하고, 원문 확인 실패만으로 차단하지 않습니다.
- 펌 전용 운영 설정을 추가했습니다.
  - `게시물 차단 필터 → 펌 필터`에서 모든 펌 게시글을 삭제·차단·보류하는 정책을 따로 설정할 수 있습니다.
  - `기본 탐색 설정 → 탐색 범위 및 속도 설정`에서 현재 탐색 범위 안의 변경 없는 펌 글을 매사이클 다시 검사할 수 있습니다.
- 스냅샷에서 당시의 펌 원문을 확인할 수 있습니다.
  - 최초·최신·차단 스냅샷에 당시 확인한 원문의 제목·작성정보·본문·이미지·댓글 모양과 확인 상태를 보존합니다.
  - 백업에서 복원한 구버전 스냅샷의 최초·최신 구분과 누락 파일 복구를 더 안정적으로 처리합니다.
- AI와 장시간 운영 안정성을 개선했습니다.
  - 서로 다른 갤러리의 글을 정확히 구분하고, 글이나 댓글이 바뀌면 이전 AI 판단을 그대로 적용하지 않습니다.
  - AI 또는 펌 원문 확인이 잠시 실패해도 다음 검사에서 다시 확인할 수 있습니다.
- 설정 화면을 개선했습니다.
  - 개발자 설정을 숨겨진 연속 누르기 대신 `개발자 설정 열기` 버튼으로 엽니다.
  - 펌 반복 검사 설정을 탐색 범위 및 속도 화면으로 옮겼습니다.
  - 특수문자 필터를 `@` 모양 아이콘으로 구분했습니다.
- 상세 매뉴얼, 패치노트, 초심자 가이드를 1.5.0 기준으로 갱신했습니다.
  - 펌 원문 검사, 펌 전체 차단, 매사이클 재검사의 차이를 실제 사용 예시로 설명합니다.

### 검증
- `./gradlew.bat clean testDebugUnitTest testReleaseUnitTest lintDebug lintVitalRelease assembleRelease` 통과
- Debug/Release 단위 테스트 각각 265개 통과, 실패·오류·건너뜀 0개
- APK `versionCode 159` / `versionName 1.5.0` 확인
- APK Signature Scheme v2 및 기존 1.4.5와 동일한 인증서 지문 확인
- DEX 3개 검증 통과, 최대 호출 인자 246, 주 DEX 메서드 여유 187
- Google Drive 스테이징 재다운로드 파일의 크기와 SHA-256이 로컬 APK와 일치
- 매뉴얼·패치노트·초심자 가이드의 탭·번호·문단 스타일·글머리표와 PDF 렌더링 검증
- 연결된 Android 기기가 없어 실제 업데이트 설치 검증은 수행하지 못했습니다.

### 배포 정보
- versionCode: `159`
- versionName: `1.5.0`
- APK: `완장봇_v1.5.0.apk`
- SHA-256: `66a3156c1d7121be55bb9bb6fac53149a22bf3e823760e442a8bb21f7c6d21b2`
- 파일 크기: `12,945,102 bytes`
- Google Drive file ID: `16PCv3zIuFR6FP93DsWCWqxE7F16sunzo`
- Google Drive link: https://drive.google.com/file/d/16PCv3zIuFR6FP93DsWCWqxE7F16sunzo/view?usp=drivesdk

## 1.4.5 정식 릴리즈 완료

### 주요 변화
- 우회 금지어에 두 가지 독립적인 강화 설정을 추가했습니다.
  - 영문 대소문자를 섞은 우회 표현을 감지할 수 있습니다.
  - 전각 문자, 보이지 않는 문자와 일부 비슷하게 생긴 외국 문자를 이용한 우회를 감지할 수 있습니다.
  - 두 설정은 기존 사용자와 새 봇에서 기본적으로 꺼져 있으며, 일반 금지어·닉네임 우회 블랙리스트·원문·차단 기록은 변경하지 않습니다.
- 스냅샷 보존과 복구를 개선했습니다.
  - 구버전 또는 DB 불러오기로 연결이 끊긴 스냅샷을 다시 연결합니다.
  - 복원된 최초 스냅샷은 보존하고 첫 재검사 결과부터 최신본으로 분리합니다.
  - 첫 재검사 직후부터 최초/최신 스냅샷을 전환할 수 있습니다.
- 큰 상세 설정 화면을 하위 Composable로 분리하고, 릴리즈 APK의 DEX 입력 한계를 검사하는 회귀 검증을 추가했습니다.
  - beta3에서 봇 상세 화면 진입 시 종료되던 DEX 인자 초과 회귀를 beta4에서 수정했습니다.

### 검증
- `./gradlew.bat clean testDebugUnitTest assembleRelease lintVitalRelease` 통과
- 단위 테스트 79개 통과, 실패·오류·건너뜀 0개
- DEX invoke-range 검사 통과: 최대 `ins=246`, 한계 대비 여유 9
- APK `versionCode 145` / `versionName 1.4.5` 확인
- APK Signature Scheme v2 및 기존 1.4.4와 동일한 인증서 지문 확인
- Google Drive 재다운로드 파일의 크기와 SHA-256이 로컬 APK와 일치
- 매뉴얼·패치노트·처음 사용 가이드 수정 후 탭·문단 순서·스타일 재검증
- 연결된 Android 기기가 없어 실제 업데이트 설치 검증은 수행하지 못했습니다.

### 배포 정보
- versionCode: `145`
- versionName: `1.4.5`
- APK: `완장봇_v1.4.5.apk`
- SHA-256: `cfbc25ce9301234e5c50325a97aee5036de5f908f368692b89c040141f50fb7a`
- 파일 크기: `12,830,414 bytes`
- Google Drive file ID: `1vr0XmqInIAzTEnC1oICjMHmT3cbHBeaH`
- Google Drive link: https://drive.google.com/file/d/1vr0XmqInIAzTEnC1oICjMHmT3cbHBeaH/view?usp=drivesdk

## 1.4.5-beta2 배포 완료

### 주요 변화
- DB 백업에서 복원한 스냅샷을 첫 재검사할 때 기존 최초본이 현재 상태로 대체되던 문제를 수정했습니다.
  - 복원된 최초 스냅샷을 현재 봇 저장 폴더로 먼저 승계하고, 재검사 결과는 최신 스냅샷으로 저장합니다.
  - 첫 재검사 직후부터 최초/최신 스냅샷 전환 UI를 사용할 수 있습니다.
  - 반복 복원으로 파일명에 번호가 붙은 스냅샷도 최초본을 찾아 승계합니다.
  - 승계 중 오류가 발생해도 불완전한 최초 파일이 남지 않도록 임시 파일 저장 후 확정합니다.
- 신규 글의 최초 저장과 기존 활성 최초본 보존 동작을 포함한 회귀 테스트를 추가했습니다.

### 검증
- `./gradlew.bat testDebugUnitTest --tests 'com.heyheyon.armbandbot.SnapshotRecoveryTest'` 통과
- `./gradlew.bat clean testDebugUnitTest assembleRelease lintVitalRelease` 통과
- 독립 코드 리뷰 통과
- APK `versionCode 142` / `versionName 1.4.5-beta2` 확인
- APK Signature Scheme v2 서명 검증 통과
- Drive 재다운로드 파일의 SHA-256이 로컬 APK와 일치

### 배포 정보
- versionCode: `142`
- versionName: `1.4.5-beta2`
- APK: `완장봇_v1.4.5-beta2.apk`
- SHA-256: `2b74336490d5facb7fe74c56781776cf9ef539edfe8f6c06869b884b5caf9da7`
- 파일 크기: `12,814,034 bytes`
- Google Drive file ID: `1Qp6alkRJOVQjuwBdhbEovhFjj0POjzg7`
- Google Drive link: https://drive.google.com/file/d/1Qp6alkRJOVQjuwBdhbEovhFjj0POjzg7/view?usp=drivesdk

## 1.4.5-beta1 배포 완료

### 주요 변화
- 글 상태가 바뀌거나 원문을 다시 불러올 수 없을 때도 기존 스냅샷 연결이 사라지지 않도록 수정했습니다.
- 1.4.4에서 연결이 끊긴 스냅샷도 다시 사용할 수 있도록 자동 복구를 추가했습니다.
  - DB 대시보드 진입 시 캐시에 남은 최초/최신 스냅샷을 찾아 해당 글 기록에 다시 연결합니다.
  - 최신 스냅샷이 있으면 최신본을 우선하고, 없으면 최초 스냅샷을 연결합니다.
  - 복구된 항목이 있으면 복구 개수를 안내합니다.
- 스냅샷 보존과 자동 복구 동작을 검증하는 회귀 테스트를 추가했습니다.

### 검증
- `./gradlew.bat testDebugUnitTest` 통과
- `./gradlew.bat clean testDebugUnitTest assembleRelease lintVitalRelease` 통과
- APK `versionCode 141` / `versionName 1.4.5-beta1` 확인
- APK Signature Scheme v2 서명 검증 통과
- Drive 재다운로드 파일의 SHA-256이 로컬 APK와 일치

### 배포 정보
- versionCode: `141`
- versionName: `1.4.5-beta1`
- APK: `완장봇_v1.4.5-beta1.apk`
- SHA-256: `f030e70814286e767a19865ecce79c7c1b1241483c30440d979918f4c0bd9b75`
- 파일 크기: `12,814,034 bytes`
- Google Drive file ID: `12MGz-BTJrlmeeZIwapa3wjAXQlvSkceM`
- Google Drive link: https://drive.google.com/file/d/12MGz-BTJrlmeeZIwapa3wjAXQlvSkceM/view?usp=drivesdk

## 1.4.4 정식 릴리즈 완료

### 주요 변화
- 닉네임 예외 키워드와 특수문자 기반 필터를 추가했습니다.
  - 공백/기호 변형을 포함한 우회 표현을 더 안정적으로 감지합니다.
  - 운영자가 지정한 닉네임 예외는 우선 제외됩니다.
- DB 백업/불러오기를 추가하고, 기존 기록과 병합 복원되도록 개선했습니다.
  - 백업 ZIP에 DB와 스냅샷 HTML을 함께 포함합니다.
  - 불러오기 시 글/차단/보류 기록을 현재 DB와 병합하고 스냅샷 경로를 보정합니다.
  - 구버전/컬럼 누락 백업도 가능한 범위에서 읽도록 보완했습니다.
- DB 업데이트 안정성을 강화했습니다.
  - 스키마 마이그레이션을 추가해 업데이트 중 기존 DB가 삭제되지 않도록 했습니다.
- 글 변경 감지 기준에 제목 변경을 포함했습니다.
  - 댓글 수가 같아도 제목이 바뀐 글은 다시 검사합니다.

### 검증
- `./gradlew.bat testDebugUnitTest assembleRelease` 통과
- `lintVitalRelease` 포함 릴리즈 빌드 통과

### 배포 정보
- versionCode: `140`
- versionName: `1.4.4`
- APK: `완장봇_v1.4.4.apk`
- SHA-256: `82e9dff8338eae9af0c67adf27237a9c9e34eaea3648bf97783114cbff30607b`
- 파일 크기: `12,814,034 bytes`
- Google Drive file ID: `1500I51NCWgeJuNTHpPUAlrka7nQ2ooXJ`
- Google Drive link: https://drive.google.com/file/d/1500I51NCWgeJuNTHpPUAlrka7nQ2ooXJ/view?usp=drivesdk

## 1.4.4-beta5 배포 완료

### 주요 변화
- DB 백업 불러오기 중 `Syntax error in regexp pattern`이 계속 발생할 수 있는 남은 후보를 제거했습니다.
  - beta4에서 제거한 파일명 정규식 외에, 복원 경로에 남아 있던 `_blocked_(\d+)\.html$` 정규식이 더 유력한 원인이었습니다.
  - `near index 11`이 맞다면 이 패턴의 `\d` 위치와 맞습니다.
  - manifest 파싱 정규식도 함께 제거하고 JSON 파서 기반으로 변경했습니다.
  - 결과적으로 `DatabaseBackup.kt`의 백업/복원 경로에는 `Regex(...)` 사용이 남아 있지 않습니다.

### 검증
- `./gradlew.bat testDebugUnitTest --tests 'com.heyheyon.armbandbot.DatabaseBackupTest'` 통과
- `./gradlew.bat testDebugUnitTest assembleRelease` 통과

### 배포 정보
- versionCode: `139`
- versionName: `1.4.4-beta5`
- APK: `완장봇_v1.4.4-beta5.apk`
- SHA-256: `f3bc693aaca7cc42073791f59e70209e7c8179c1ca59ca5a8be147453bfa6afc`
- Google Drive file ID: `1rEFXHVoBgErMqHuFF8BRCWoea7JvgwCl`
- Google Drive link: https://drive.google.com/file/d/1rEFXHVoBgErMqHuFF8BRCWoea7JvgwCl/view?usp=drivesdk

## 1.4.4-beta4 배포 완료

### 주요 변화
- DB 백업 불러오기 중 `Syntax error in regexp pattern` 토스트가 뜨던 문제를 수정했습니다.
  - 스냅샷 복원 파일명 정리에서 Android 런타임에 취약한 한글 범위 정규식을 제거했습니다.
- DB 백업 팝업을 간단하게 정리했습니다.
  - 장황한 설명 제거.
  - `백업 저장하기` / `백업 불러오기` / `취소` 버튼을 알약 모양으로 세로 배치.
- 글 변경 감지 기준에 제목 변경을 추가했습니다.
  - 기존에는 댓글 수가 같으면 건너뛰었지만, 이제 제목이 바뀐 글은 댓글 수가 같아도 상세 재검사합니다.

### 검증
- `./gradlew.bat testDebugUnitTest --tests 'com.heyheyon.armbandbot.DatabaseBackupTest.safeRestoreFileNameDoesNotUseAndroidFragileRegex' --tests 'com.heyheyon.armbandbot.PostChangeDetectionTest'` 통과
- `./gradlew.bat testDebugUnitTest assembleRelease` 통과

### 배포 정보
- versionCode: `138`
- versionName: `1.4.4-beta4`
- APK: `완장봇_v1.4.4-beta4.apk`
- SHA-256: `976dbe06186e34d030692c5a20086dcf9e2d0c6b07ead02300123ce1302908cc`
- Google Drive file ID: `1H2NYOiY8nK1p58UlYY3bLxl9JneBYlVX`
- Google Drive link: https://drive.google.com/file/d/1H2NYOiY8nK1p58UlYY3bLxl9JneBYlVX/view?usp=drivesdk

## 1.4.4-beta3 배포 완료

### 주요 변화
- DB 백업 ZIP에 기존 DB 파일뿐 아니라 스냅샷 HTML도 함께 포함하도록 개선했습니다.
  - `manifest.json`을 추가해 백업 포맷 버전, 앱 버전, 스냅샷 원래 경로/ZIP 경로/시점 정보를 함께 남깁니다.
  - ZIP 내부에는 절대경로가 들어가지 않도록 상대 경로만 사용합니다.
- DB 백업 버튼을 메인 하단에서 DB 대시보드 상단 `초기화` 버튼 왼쪽으로 이동했습니다.
  - `백업 저장하기` / `백업 불러오기` 선택 팝업을 추가했습니다.
- 백업 불러오기는 전체 덮어쓰기 대신 병합 복원 방식으로 추가했습니다.
  - 현재 DB를 유지하면서 백업 DB의 글/차단/보류 기록을 병합합니다.
  - 스냅샷은 현재 캐시 영역으로 복사한 뒤 경로를 보정합니다.
- DB 양식 변경 호환성을 반영했습니다.
  - 백업 DB는 현재 Room 스키마로 강제 오픈하지 않고 SQLite 컬럼 존재 여부 기준으로 읽습니다.
  - 없는 컬럼은 기본값으로 보완해 구버전/다른 양식 백업도 가능한 범위에서 복원합니다.
  - 없는 테이블은 건너뛰어 DB-only 구형 백업도 처리할 수 있게 했습니다.
- 스냅샷 병합 규칙을 반영했습니다.
  - 기존 기록이 없으면 백업 기록/스냅샷을 가져옵니다.
  - 기존 기록이 있으면 최초 스냅샷은 더 오래된 쪽, 최신 스냅샷은 더 최신 쪽을 우선합니다.
- 백업 포맷/스냅샷 포함/스냅샷 병합/구버전 컬럼 누락 호환 회귀 테스트를 추가했습니다.

### 검증
- `./gradlew.bat testDebugUnitTest --tests 'com.heyheyon.armbandbot.DatabaseBackupTest'` 성공.
- `./gradlew.bat testDebugUnitTest assembleRelease` 성공.

### 빌드 정보
- versionCode = 137
- versionName = 1.4.4-beta3
- APK: `완장봇_v1.4.4-beta3.apk`
- SHA256: `835d4c6592b5b33f986c44af4ec8bd025a77b6446f35a661ad9d041204538e9a`
- Google Drive file ID: `1IEnzB13Yn7Kn7XtEKJ6qd3MGdVM2ndlN`
- Google Drive link: https://drive.google.com/file/d/1IEnzB13Yn7Kn7XtEKJ6qd3MGdVM2ndlN/view?usp=drivesdk

## 1.4.4-beta2 배포 완료

### 주요 변화
- DB 스키마 6→7, 7→8 마이그레이션을 추가해 업데이트 시 기존 DB 기록이 삭제되지 않도록 수정했습니다.
  - 7→8에서는 `block_history.targetNo` 컬럼을 기본값과 함께 추가합니다.
  - 기존 `fallbackToDestructiveMigration()`을 제거해 이후 마이그레이션 누락 시 조용히 DB를 삭제하지 않게 했습니다.
- 하단 메뉴에 `DB 백업` 기능을 추가했습니다.
  - 앱의 `bot_database`, `bot_database-wal`, `bot_database-shm` 파일을 ZIP으로 저장합니다.
  - 저장 위치는 Android 파일 저장 창에서 사용자가 직접 선택합니다.
- DB 백업 ZIP 생성과 마이그레이션 SQL 회귀 테스트를 추가했습니다.

### 검증
- `./gradlew.bat testDebugUnitTest --tests 'com.heyheyon.armbandbot.DatabaseBackupTest'` 성공.
- `./gradlew.bat testDebugUnitTest assembleRelease` 성공.

### 빌드 정보
- versionCode = 136
- versionName = 1.4.4-beta2
- APK: `완장봇_v1.4.4-beta2.apk`
- SHA256: `aa8d71ade9715a3ac2af29bde8b234e66a4140a963da70408ff1eca77d9131d8`
- Google Drive file ID: `183FXeTvzNe1zDjbIKAf2lGQfVMnR-BI9`
- Google Drive link: https://drive.google.com/file/d/183FXeTvzNe1zDjbIKAf2lGQfVMnR-BI9/view?usp=drivesdk

## 1.4.4-beta1 배포 완료

### 주요 변화
- 닉네임 필터에 `닉네임 블랙리스트 (우회 방지)`를 추가했습니다.
  - 기존 우회 금지어와 같은 규칙을 사용해 등록 닉네임 앞뒤나 글자 사이에 다른 문자가 섞여도 감지합니다.
  - 기존 닉네임 블랙리스트는 완전 일치 방식으로 유지하고, 닉네임 화이트리스트는 우회 방지 목록보다 우선 적용됩니다.
- `특수문자 필터`를 추가했습니다.
  - 한글/영문/숫자/공백/일반 문장부호와 별도 화이트리스트 외 문자를 차단합니다.
  - 오탐 방지를 위해 기본값은 OFF입니다.
  - 댓글은 HTML 원문이 아니라 표시 텍스트 기준으로 검사합니다.
- 신규 설정의 기본값/런타임 마이그레이션/설정 내보내기·가져오기를 반영했습니다.
- 닉네임 우회 감지와 특수문자 허용/차단 회귀 테스트를 추가했습니다.

### 검증
- `./gradlew testDebugUnitTest` 성공.
- `./gradlew assembleRelease` 성공.

### 빌드 정보
- versionCode = 135
- versionName = 1.4.4-beta1
- APK: `완장봇_v1.4.4-beta1.apk`
- SHA256: `17dd913f5dcee48143c8758aa8d3e98aa7d5aaf9e1d5214e19a0e4124bd7dd14`
- Google Drive file ID: `1LWtHfHnVAMTA8BNxfpuiEy9prtm2U8bG`
- Google Drive link: https://drive.google.com/file/d/1LWtHfHnVAMTA8BNxfpuiEy9prtm2U8bG/view?usp=drivesdk

## 1.4.3-beta9 배포 완료

### 주요 변화
- 이미지 alt 추출 결과를 바로 차단 목록에 자동 저장하지 않고, 결과 팝업에서 필요한 항목만 골라 추가하도록 개선했습니다.
- 이미지 alt 추출 결과 팝업에서 `모두 복사`와 `모두 추가`를 분리해 실수로 목록이 커지는 문제를 줄였습니다.
- 디시콘 필터에 개별 차단 설정을 추가했습니다.
  - 디시콘만 별도 처리 방식/차단 기간/차단 사유/글·댓글 함께 삭제 여부를 설정할 수 있습니다.
  - 런타임에서도 디시콘이 이미지 필터 설정이 아니라 `dccon_*` 설정을 읽도록 수정했습니다.
- 차단된 디시콘 목록 카드에서 등록된 디시콘을 썸네일로 미리 볼 수 있게 했습니다.
- 디시콘 개별 차단 설정과 목록 프리뷰 회귀 테스트를 추가했습니다.

### 검증
- `./gradlew testDebugUnitTest --tests 'com.heyheyon.armbandbot.DcconFilterTest'` 성공.
- `./gradlew testDebugUnitTest assembleRelease` 성공.

### 빌드 정보
- versionCode = 132
- versionName = 1.4.3-beta9
- APK: `완장봇_v1.4.3-beta9.apk`
- SHA256: `52c7c9d43c0cc242e63c1410ed5b36aeb895af3ba2901f1ceec696ca97361f43`
- Google Drive file ID: `1-x14nq8xoGYm3wygGk-l5TKUQOW3E__X`
- Google Drive link: https://drive.google.com/file/d/1-x14nq8xoGYm3wygGk-l5TKUQOW3E__X/view?usp=drivesdk

## 1.4.3-beta8 배포 완료

### 주요 변화
- 스냅샷 뷰어에서 같은 디시콘이 연속 2개 이상 있어도 중복 제거하지 않고 모두 표시하도록 수정했습니다.
- 연속 디시콘은 같은 줄에 간격 없이 붙여서 표시되도록 개선했습니다.
- 스냅샷 목록 스와이프 액션의 `원문 열기` 문구를 `링크`로 변경하고, 원문 WebView에서 뒤로가기는 현재 원문 창만 닫도록 수정했습니다.
- 이미지 alt 추출 범위를 게시글 본문 영역으로 제한해 사이트 UI 이미지가 섞이지 않도록 수정했습니다.
- 이미지 alt 미리보기에 DCInside Referer/User-Agent 헤더를 적용해 본문 이미지 미리보기 로딩을 개선했습니다.
- 이미지 차단 목록에 게시글 주소로 찾아 넣기 기능을 통합하고, 직접 alt값 추가와 함께 한 화면에서 관리하도록 개선했습니다.
- 디시콘 필터를 이미지 필터 내부가 아닌 별도 상세 세션으로 분리해 목록 구분감을 강화했습니다.

### 검증
- `testReleaseUnitTest`
- `assembleRelease`

## 1.4.3-beta7 배포 완료

### 주요 변화
- 스냅샷 뷰어에서 디시콘을 `[디시콘]` 텍스트가 아니라 실제 이미지 미리보기로 표시합니다.
  - 본문/댓글 디시콘 모두 `dccon.php?no=` 토큰 기반으로 복원합니다.
  - Coil 요청에 DCInside Referer/User-Agent를 넣어 저장 스냅샷에서도 로딩 안정성을 높였습니다.
- 스냅샷의 원본 HTML 보기 화면에 상단 뒤로가기 바와 설명 문구를 추가했습니다.
- 이미지 alt 추출/차단 관리 UI를 미리보기형으로 개선했습니다.
  - 추출 결과에서 이미지 썸네일, alt, 추가됨 상태를 같이 표시합니다.
  - 차단 목록도 이미지 미리보기/체크박스/선택 삭제 방식으로 관리합니다.
  - 저장 포맷은 `alt #이미지URL`을 허용하지만, 실제 차단 비교는 기존처럼 `#` 앞의 alt 본문만 사용합니다.
- 이미지 alt 저장 포맷 호환 및 스냅샷 디시콘 파싱 회귀 테스트를 추가했습니다.

### 검증
- `./gradlew.bat testReleaseUnitTest` 성공.
- `./gradlew.bat testReleaseUnitTest assembleRelease` 성공.

### 빌드 정보
- versionCode = 130
- versionName = 1.4.3-beta7
- APK: `완장봇_v1.4.3-beta7.apk`
- SHA256: `0A3F54121EC9A8C6981A569D727415BEE9CB135C449E8B92B0060E1054F5BC0A`
- Google Drive file ID: `18ViEc0a94PmCDVTHNZGPZMTvNxrK25h_`
- Google Drive link: https://drive.google.com/file/d/18ViEc0a94PmCDVTHNZGPZMTvNxrK25h_/view?usp=drivesdk

## 1.4.1-beta2 배포 준비 완료

### 주요 변화
- 디시 비밀번호 변경/보안 캠페인 중간 화면 대응
  - WebView 로그인 중 `비밀번호 규칙이 변경되었습니다`, `30일 후 변경`, `다음에 변경` 화면을 최종 로그인 성공으로 오판하지 않도록 분리했습니다.
  - 해당 화면이 감지되면 `30일 후 변경`/`다음에 변경`/`나중에 변경` 버튼을 자동 클릭해 메인 화면 진입을 재시도합니다.
- 로그인 성공 판정 강화
  - `ci_c` 쿠키 단독 존재만으로 로그인 성공 처리하지 않도록 변경했습니다.
  - 최종 성공은 `로그아웃`, `MY갤로그`, `고정닉정보` 등 강한 로그인 증거가 확인될 때만 인정합니다.
- WebView 쿠키 수집 안정화
  - `dcinside.com`, `www.dcinside.com`, `m.dcinside.com`, `sign.dcinside.com`, `msign.dcinside.com` 쿠키를 병합해 저장합니다.
- 세션 유효성 검증 강화
  - 비밀번호 변경 캠페인 화면은 유효 세션으로 인정하지 않습니다.
  - 로그인 전에도 생길 수 있는 `ci_c` 쿠키에 의존하지 않도록 조정했습니다.
- 회귀 테스트 추가
  - 비밀번호 변경 캠페인을 최종 로그인 성공으로 보지 않는지 검증
  - `ci_c` 단독 쿠키를 로그인 증거로 보지 않는지 검증
  - `로그아웃` 문구는 강한 로그인 증거로 인정하는지 검증
  - 비밀번호 변경 유예 클릭 스크립트 생성 검증

### 검증
- `./gradlew.bat testReleaseUnitTest --tests 'com.heyheyon.armbandbot.DcLoginHeuristicsTest'` 성공.
- `./gradlew.bat testReleaseUnitTest assembleRelease` 성공.

### 빌드 정보
- versionCode = 118
- versionName = 1.4.1-beta2
- APK: `완장봇_v1.4.1-beta2.apk`
- SHA256: `C8E80AFB9B2C994A92BE5B401B85F54BCFBAC92C67BF55BBE3E181B1D50B97C0`

## 1.4.1-beta1 배포 완료

### 주요 변화
- 세션 만료 오판/자동 로그인 복구 루프 핫픽스
  - 사이클 시작 직후 세션 복구가 성공하면 다음 사이클로 넘기지 않고 같은 사이클에서 검사를 계속 진행합니다.
  - 자동 로그인으로 새 세션을 확보했을 때 기존 저장 쿠키와 무조건 병합하지 않고 새 로그인 쿠키 기준으로 저장해 오래된 쿠키 조각이 남는 문제를 줄였습니다.
  - 세션 유효성 확인을 `로그아웃` 텍스트 단일 기준에서 보강해, 로그인 페이지로 확정되지 않고 주요 세션 쿠키가 있으면 유효 세션으로 인정합니다.
- 증상 대응: 매 사이클마다 “자동 로그인 성공”만 반복되고 실제 게시글/댓글 검사가 진행되지 않는 상태 완화.

### 검증
- `./gradlew.bat assembleRelease` 성공.

### 빌드 정보
- versionCode = 117
- versionName = 1.4.1-beta1
- APK: `완장봇_v1.4.1-beta1.apk`
- SHA256: `E4E956C0589CE4391CC13F2474F3A9E69221B538B5E56BD441B46DD7D58642B2`
- Google Drive file ID: `1QAutcvazVgtQBGF_E3g3qMBY5Fcea7qP`

## 1.4.0 beta16 (최신 업로드본)

### 주요 변화
- AI compact 응답 형식을 composite key + evidence 방식으로 변경
  - 새 형식: `TYPE|POST_ID|COMMENT_ID|DECISION|REASON|EVIDENCE`
  - 게시글 예: `P|123123|-|0|문제없음|-`
  - 댓글 예: `C|123123|456|2|욕설포함|씨발`
- 댓글 차단 신호의 글/댓글 매칭 안전성 강화
  - 댓글 판정은 `postNo + commentNo`가 모두 요청 입력과 일치해야만 반영
  - 동일 댓글 번호가 다른 글에 있어도 잘못된 글의 댓글로 연결되지 않도록 변경
- AI 차단 evidence 검증 추가
  - `2=차단` 응답은 EVIDENCE가 해당 항목 원문에 실제 포함되어야만 유효
  - 댓글 evidence는 해당 댓글 본문에서만 인정
  - 게시글 evidence는 해당 게시글 제목/본문에서만 인정
  - 근거가 없거나 다른 항목에서 가져온 근거면 차단을 허용으로 무효화
- 댓글만 판정되고 게시글 P 줄이 빠진 경우에도 댓글 판정을 보존하도록 보강
  - 부모 게시글 판정은 내부적으로 허용 처리하고 댓글 판정만 적용

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta16.apk`
- SHA256: `71A96D5DDA662CA332CAE9AC3D2D7166727FDAD57DCEDE4EB1FA94D51D7FA249`
- Google Drive file ID: `1Ztl4N2AmnJy8SINRfnKuYtFGZowVsdBq`

### 다음 작업 메모
- beta16에서 확인할 것: AI 응답이 새 6필드 형식을 따르는지, `AI 차단 무효화: 근거 불일치` 로그가 과도하게 나오지 않는지, 같은 사유가 여러 댓글에 복붙되어도 evidence가 없는 댓글은 보류/삭제되지 않는지.

## 1.4.0 beta15 (최신 업로드본)

### 주요 변화
- AI compact 응답의 P/C 타입 혼동 방지 프롬프트 강화
  - 게시글 번호는 반드시 `P` 줄에만 출력
  - 댓글 번호는 반드시 `C` 줄에만 출력
  - 게시글 번호를 `C|...`로 출력하거나 댓글 번호를 `P|...`로 출력하는 것 금지
- AI 배치 내 문맥 간섭 방지 프롬프트 강화
  - 배치는 처리 효율용 포장일 뿐 여러 글을 한 사건/대화/흐름으로 묶어 해석하지 않도록 명시
  - 한 글/댓글에서 나온 금지 주제·분위기·결론을 다른 항목에 전염시키지 않도록 제한
  - 현재 항목 텍스트 안에 `user_prompt` 위반 근거가 직접 없으면 허용하도록 보강

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta15.apk`
- SHA256: `B9AB78D4DE3082F5866462267B8D5D1B409EF4707FDA6B92F338575E07C3FE47`
- Google Drive file ID: `19mQg0Cuhs53i35D2oErlryXGf7F4Tku4`

### 다음 작업 메모
- beta15에서 확인할 것: `요청에 없는 comment_id=게시글번호` 로그가 줄어드는지, 한 배치에서 여러 정상 글이 한꺼번에 보류/삭제 대상으로 번지는 현상이 줄어드는지.

## 1.4.0 beta14 (최신 업로드본)

### 주요 변화
- AI 댓글 즉시 집행 경로의 차단 기록 사유 수정
  - 기존 hardcoded `AI 댓글 배치 즉시 집행` 대신 AI가 반환한 개별 판단 이유를 사용
- AI 기반 게시글/댓글 차단·보류 기록 사유에 `[AI]` prefix 적용
  - 예: `[AI] 여장관련`, `[AI] 동성애`
  - 기존 `[AI]`가 이미 붙은 경우 중복 prefix 방지
- 삭제된 댓글 안내문을 AI 배치 입력에서 제외
  - `해당 댓글은 삭제되었습니다.` 등 삭제 placeholder/빈 댓글을 AI 판단 대상에서 제거
- AI 시스템 프롬프트 정책 경계 강화
  - `user_prompt`를 유일한 차단 정책으로 명시
  - `user_prompt`에 없는 사유로 차단하지 않도록 제한
  - 일반 성적 내용/욕설/취향/정체성/논쟁성은 사용자 지침이 직접 금지하지 않으면 허용하도록 보강
  - 입력에 없는 ID 생성/출력 금지 문구 추가

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta14.apk`
- SHA256: `2FC0ADE0B51BF9DC8B7CE10791AC97757FDDD69FB768F604EC3A207F843241E9`
- Google Drive file ID: `1lRiuGAcojHPk-gfV_dzJqykzsf0RTxWd`

### 다음 작업 메모
- beta14에서 확인할 것: AI 댓글 차단 기록이 `[AI] <짧은 이유>`로 저장되는지, 삭제 댓글이 AI 대상에서 빠지는지, user_prompt 밖의 넓은 성적/논쟁성 사유로 보류하지 않는지.

## 1.4.0 beta13 (최신 업로드본)

### 주요 변화
- AI 필터 응답 표준을 JSON에서 압축 줄 형식으로 변경
  - 출력 형식: `TYPE|ID|DECISION|REASON`
  - `TYPE`: `P` 게시글, `C` 댓글
  - `DECISION`: `0` 허용, `1` 보류, `2` 차단
  - 예: `P|123123|0|문제없음`, `C|126|2|광고성`
- AI 시스템 프롬프트에서 category/confidence 요구 제거
- 판단 이유는 10글자 이내로 생성하도록 제한
  - 파서에서도 reason을 최대 10자로 보정
- OpenAI/Groq/LM Studio/Gemini 요청에서 JSON 전용 응답 강제 제거
  - 외부 API와 로컬 LLM 모두 압축 형식 사용
  - 기존 JSON 응답은 fallback 파서로 임시 호환 유지
- 댓글 AI 차단 기록 개선
  - 댓글 차단 시에도 AI가 반환한 개별 판단 이유를 DB/차단 기록에 반영

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta13.apk`
- SHA256: `8AC806CF3F0F4168684640E9F9D01DD2AD7B7811480C8ED64BD61844D1592B21`
- Google Drive file ID: `1L-5mlx4se46o-NSiJyklSD-CD_76-kOK`

### 다음 작업 메모
- 실제 AI 호출에서 compact 응답 예: `P|글번호|0|문제없음`, `C|댓글번호|2|광고성` 형태로 나오는지 확인.
- 댓글 차단 기록에서 AI 개별 reason이 저장되는지 확인.
## 1.4.0 beta12 (최신 업로드본)

### 주요 변화
- beta11 AI 필터 설정 진입 크래시 수정
  - 로그캣 원인: `IllegalStateException: Vertically scrollable component was measured with an infinity maximum height constraints`
  - `AiFilterSettingsPanel`이 이미 스크롤되는 봇 상세 화면 안에서 다시 `verticalScroll()`을 사용해 발생
  - 패널 내부 `verticalScroll(rememberScrollState())` 제거, 상위 상세 화면 스크롤만 사용하도록 변경
- beta11의 AI 필터 전체 분리 구조는 유지

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta12.apk`
- SHA256: `FADA2C9E6C3CFDC0171DBCC04A263F4B0C16632B3DC20E350ACA23789D1D6434`
- Google Drive file ID: `1_nCUNCE8BsXUVQ2KqMAfvSqxhRi9lP4B`

### 다음 작업 메모
- beta12에서 확인할 것: 봇 상세 진입 → AI 필터 설정 진입 → 화면 스크롤/저장 동작.
## 1.4.0 beta11 (최신 업로드본)

### 주요 변화
- 봇 상세 페이지 `VerifyError` 추가 대응
  - beta10 로그에서도 동일한 `Verifier rejected class ... BotDetailScreenKt.BotDetailScreen ... invalid arg count` 확인
  - 작은 카드 분리로는 부족해, AI 필터 설정 UI 전체를 `AiFilterSettingsPanel.kt` 별도 Composable/file로 분리
  - `BotDetailScreen.kt` 내부 AI 설정 본문 약 300줄 제거, 상세 화면에는 `AiFilterSettingsPanel(botId)` 호출만 남김
- AI timeout UI 유지
  - `호출 타임아웃(초)` 설정 포함
  - key `ai_filter_timeout_sec`, 기본값 20초, 최소 5초
- AI 설정 UI는 독립 패널에서 SharedPreferences를 직접 읽고 저장하도록 변경
  - provider / endpoint / API key / model / prompt / batch / timeout / AI 개별 차단 설정 포함

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta11.apk`
- SHA256: `B73FC990E739206DCE2239CE68CC3D1951215B20D3B2E8E0729F150A29B9E6DD`
- Google Drive file ID: `1XlcvvdsUnrnbxmx7jbv-wjlnN6PKCFI3`

### 다음 작업 메모
- beta11에서도 VerifyError가 남으면 AI 외 섹션도 추가 분리해야 함. 하지만 이번에는 상세 본문에서 AI 섹션 전체를 제거했으므로 가장 유력한 한계 초과 원인을 크게 줄인 상태.

## 1.4.0 beta10 (최신 업로드본)

### 주요 변화
- beta9 상세 페이지 진입 크래시 추가 대응
  - 로그캣상 beta9도 동일한 `VerifyError: Verifier rejected class ... BotDetailScreenKt ... invalid arg count` 확인
  - `AiBatchSettingsCard`와 `SharedPreferences.safeInt`를 `BotDetailScreen.kt` 밖의 별도 파일 `AiBatchSettingsCard.kt`로 분리
  - `BotDetailScreen.kt`에서 beta9에 추가했던 top-level Composable/helper 코드를 제거해 `BotDetailScreenKt`/상세 화면 쪽 바이트코드 부담 축소
- AI timeout UI 자체는 유지
  - 위치: AI 필터 `배치 기준` 카드
  - key: `ai_filter_timeout_sec`, 기본값 20초, 최소 5초

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta10.apk`
- SHA256: `45FA5E76CB3FBFB78B84BBEB19FF2E05C70C56847CBCA99F16EF11E765E8EC90`
- Google Drive file ID: `1TirliDvwC9K-Q_rGdtuF71uQWus2Vobg`

### 다음 작업 메모
- beta10에서도 VerifyError가 남으면 `BotDetailScreen` 내부의 AI 필터 섹션 전체를 별도 Composable/file로 분리해야 함

## 1.4.0 beta9 (최신 업로드본)

### 주요 변화
- AI 필터 타임아웃 조절 UI 재추가
  - `배치 기준` 카드에 `호출 타임아웃(초)` 버튼 추가
  - 저장 key: `ai_filter_timeout_sec`
  - 기본값: 20초, 최소 저장값: 5초
  - LM Studio/로컬 LLM처럼 응답이 느린 환경에서는 60~180초 입력 권장
- beta5~beta7의 상세 페이지 `VerifyError` 재발 방지
  - timeout 버튼을 `BotDetailScreen` 본문에 직접 늘리지 않고 `AiBatchSettingsCard` 별도 Composable로 분리
  - 기존 배치 기준 버튼 3개도 함께 분리해 `BotDetailScreen` 메서드 크기 증가를 완화

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta9.apk`
- SHA256: `0DF3FE404B6C8989399E0CA9ACDC4DEE53EC6A9173F0DF1D2552568EFD2F2F07`
- Google Drive file ID: `1lse4weSnxTmXEHxVftT5a5UasoaQl7Ky`

## 1.4.0 beta8 (최신 업로드본)

### 주요 변화
- 봇 상세 페이지 진입 강제 종료 원인 확정 및 긴급 회피
  - 로그캣상 원인: `java.lang.VerifyError: Verifier rejected class ... BotDetailScreenKt ... invalid arg count`
  - 설정값 타입 문제가 아니라 `BotDetailScreen` Compose 함수가 너무 커져 Dex verifier가 메서드 검증을 거부한 문제
  - beta5~beta7에서 상세 화면에 추가한 timeout UI/광범위 preference 안전 읽기 변경을 상세 화면에서 제거해 beta4 수준으로 축소
  - AI timeout은 서비스 설정 로드/실행 경로에는 유지하되, 상세 화면 진입 안정성을 우선해 UI 노출은 임시 보류

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta8.apk`
- SHA256: `879FC16FEE8E5072998D955BC62539E135F7E5EC5A2E5DF84AC8D3ADD484A57F`
- Google Drive file ID: `1jsiDQlfasG9R8h9xxYBPYgwUvJ5lJJaf`

### 다음 작업 메모
- timeout UI를 다시 넣으려면 `BotDetailScreen` 내부에 더 추가하지 말고, AI 설정 섹션을 별도 Composable/file로 분리한 뒤 넣어야 함

## 1.4.0 beta7 (최신 업로드본)

### 주요 변화
- beta6 이후에도 남은 봇 상세 진입 크래시 추가 대응
  - 상세 화면 진입 시 읽는 SharedPreferences 값을 전반적으로 안전 읽기 처리
  - `getInt/getFloat/getBoolean/getString/getStringSet` 직접 호출로 인한 타입 불일치 크래시 방지
  - 숫자/소수/불리언/문자열/문자열 목록 값이 예상 타입과 달라도 기본값 또는 안전 변환으로 복구
  - BotService 설정 로드의 숫자/소수 값도 안전 처리 보강

### 예상 원인
- 특정 신규 AI 설정 하나가 아니라, 기존 저장값 중 하나가 예상 타입과 다르게 저장되어 상세 화면 초기화 중 `ClassCastException`이 발생했을 가능성이 큼

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta7.apk`
- SHA256: `6B78B2333D377BF28496D7BF8AFA0749EBD894B0BF43ED5D52A117DCBFBC88F4`
- Google Drive file ID: `1MY9UXBR4Wp3mG7YMzB2ybPFsPftwD0ht`

## 1.4.0 beta6 (최신 업로드본)

### 주요 변화
- beta5 봇 상세 진입 크래시 대응
  - 새로 추가된 `ai_filter_timeout_sec` 및 AI 배치 숫자 설정을 안전 읽기 방식으로 변경
  - SharedPreferences에 숫자 설정이 문자열/Long/Float 등 예상과 다른 타입으로 저장되어도 기본값으로 복구
  - BotDetailScreen 초기 진입과 BotService 설정 로드 양쪽 모두 안전 처리

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta6.apk`
- SHA256: `4D08A9F012DB8257C24E53763CD4D0DDDDB8BE309D0A2C945F36946C32C650B4`
- Google Drive file ID: `1nYTWCaCUFz9YVBqLw8kU8Vc8CRwFWadM`

## 1.4.0 beta5 (최신 업로드본)

### 주요 변화
- AI 호출 타임아웃 직접 설정 추가
  - AI 설정의 배치 기준 카드에 `호출 타임아웃(초)` 항목 추가
  - 저장 키: `ai_filter_timeout_sec`
  - 기본값: 20초
  - 최소 적용값: 5초
  - LM Studio/로컬 LLM이 느릴 때 60~180초 등으로 직접 늘릴 수 있음
- AI 필터 호출부가 설정된 timeout 값을 실제 HTTP connect/read timeout에 반영하도록 수정

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta5.apk`
- SHA256: `DA437BC5661F692CE63D68D517415253C226C1DCD6DDFB9762363F45BA9ECC02`
- Google Drive file ID: `15XYquwhT9yOwojfjxX_b-iae_dsPxm4D`

## 1.4.0 beta4 (최신 업로드본)

### 주요 변화
- LM Studio 요청 형식 호환성 수정
  - LM Studio provider에서는 `response_format.type=json_object` 대신 `text` 사용
  - 프롬프트의 JSON-only 지시와 기존 응답 파싱은 유지
  - LM Studio 오류 `response_format.type must be json_schema or text` 대응
- LM Studio endpoint 입력 간소화
  - 전체 endpoint 대신 PC IP만 입력해도 자동으로 `http://IP:1234/v1/chat/completions` 구성
  - 포트가 다르면 `IP:PORT` 입력 가능
  - 전체 URL을 직접 입력하는 기존 방식도 유지
- AI 설정 안내 문구 수정
  - 실제 폰에서 `127.0.0.1`은 PC가 아니라 휴대폰 자신임을 안내
  - 같은 Wi-Fi는 `192.168.x.x`, 셀룰러/Tailscale은 `100.x.x.x` 형태의 PC IP 입력 안내

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta4.apk`
- SHA256: `4AA0BB16A28CD9544F1E11BD291A719E1F8FBE27214B8487D2E0E918FAD2CEE9`
- Google Drive file ID: `1tSxhB6F_7DqPnto4gPsdpRWQRD6lfHNx`

## 1.4.0 beta3 (최신 업로드본)

### 주요 변화
- LM Studio HTTP 연결 실패 수정
  - Android cleartext HTTP 차단으로 `http://...:1234` 호출이 실패하던 문제 대응
  - 앱 manifest에 `usesCleartextTraffic=true` 적용
- LM Studio endpoint 안내 보강
  - 실제 폰에서 `127.0.0.1`은 PC가 아니라 휴대폰 자신이므로 사용 불가 안내
  - 같은 Wi-Fi: `http://PC_LAN_IP:1234/v1/chat/completions`
  - 셀룰러/Tailscale: `http://PC_TAILSCALE_IP:1234/v1/chat/completions`
- AI 배치 실패 재시도 완화
  - AI 호출 실패 시 묶음은 재큐하되 60초 백오프 후 재시도
  - 연결 실패 상황에서 5건→6건→7건처럼 즉시 반복 호출/로그가 쌓이는 문제 완화

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta3.apk`
- SHA256: `6BD4E3E23070BDAED041EF54E6A6CF22733283FE16394BCA5B806D6DD64FE7DF`
- Google Drive file ID: `19LCWa-dWNUxSYK0UrBTpwssY-1-sbiDk`

## 1.4.0 beta2 (최신 업로드본)

### 주요 변화
- AI 필터에 `LM Studio (로컬 LLM)` 제공자 추가
  - LM Studio의 OpenAI 호환 `/v1/chat/completions` API를 사용
  - API Key 없이 호출 가능하도록 지원
  - API Key가 입력된 경우에만 Bearer 헤더 전송
  - 기본 endpoint: `http://10.0.2.2:1234/v1/chat/completions`
- AI 설정 UI 안내 보강
  - 에뮬레이터: 기본 endpoint 사용
  - 실제 기기: PC와 같은 Wi-Fi에서 LM Studio 서버를 켠 뒤 `http://PC_IP:1234/v1/chat/completions` 직접 입력
  - 모델명은 LM Studio Developer 탭의 모델 ID를 직접 입력하도록 안내
  - LM Studio는 API Key를 보통 비워도 된다는 안내 추가

### LM Studio 연결 방법
1. PC에서 LM Studio 실행
2. 사용할 모델 다운로드 후 로드
3. Developer / Local Server에서 서버 시작
4. 앱 AI 필터 제공자를 `LM Studio (로컬 LLM)`으로 선택
5. Android 에뮬레이터는 기본 endpoint 사용
6. 실제 휴대폰은 LM Studio의 Local Network 접근을 허용하고 endpoint를 `http://PC_IP:1234/v1/chat/completions`로 직접 입력
7. 모델명은 LM Studio에 표시되는 모델 ID와 맞춤

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta2.apk`
- SHA256: `BA227DFA98E18900A4959593C629E49C76ABAD22F0F9531AC4A0601D1207F874`
- Google Drive file ID: `132pRWR-0HYbozs6zRW1cS_RnOrUj8cP2`

## 1.4.0 beta1 (최신 업로드본)

### 주요 변화
- 금지어 필터 오탐 수정 1차 반영
  - 댓글 금지어/URL/스팸코드 검사는 API `memo` HTML 원문이 아니라 Jsoup 표시 텍스트 기준으로 수행
  - 멘션 HTML의 `href="javascript:focusComment(...)"` 내부 문자열이 우회 금지어로 잡히는 문제 방지
  - 영문 대문자를 포함한 우회 금지어는 대소문자 구분 매칭으로 변경해 `AV`가 `javascript`의 `av`에 매칭되지 않도록 수정
- 디시콘 이미지 첨부 오탐 수정
  - 게시글 이미지 첨부 판정에서 `img.written_dccon`, `dccon.php`, `conalt`, `data-dcconoverstatus` 디시콘 요소 제외
  - 유동/깡계 이미지 첨부 금지에서 디시콘만 포함된 글이 이미지 첨부로 처리되지 않도록 수정
- 테스트 게시글 `armbandbot/201` 구조 분석 반영
  - 본문 디시콘은 `.write_div img.written_dccon` 형태
  - 댓글 디시콘은 API `memo`에 `<img class="written_dccon" src="...dccon.php...">` 형태
  - 대댓글 멘션은 API `memo`에 `<a href="javascript:focusComment(...)" class="mention">...</a>` 형태

### 검증
- `./gradlew.bat assembleRelease` 성공
- APK: `완장봇_v1.4.0-beta1.apk`
- SHA256: `911A7E003F62E0913F98896B457B44F55BC918196BD051B4C59AE1F5AC77D706`
- Google Drive file ID: `1AuiOzXycFWJfxnJdiIHZ_xsWaSkiYEdr`


## 1.3.0 beta1 (최신 업로드본)

### 주요 변화
- 1.3.0 작업 시작
- 차단/삭제 집행 공통 정책 구조(`ModerationActionConfig`) 추가
- `BLOCK` / `DELETE_ONLY` 모드 분기 추가
- 기본 차단 설정에 `차단 없이 삭제만 실행` 토글 추가
- 댓글 delete-only 경로 확정 및 동작 확인 (ajax/mini_manager_board_ajax/delete_comment)
- 게시글 delete-only 경로 확정 및 동작 확인 (ajax/mini_manager_board_ajax/delete_list, nos[]=targetNo)
- `ModerationActionOverride` / `loadModerationActionOverride` / `resolveModerationActionConfig` 공통 override 구조 추가
- 금지어 필터 개별 차단 설정 UI 추가 (금지어 필터 화면 하단)
  - 개별 차단 설정 사용 토글
  - 차단 시간 (기본 설정과 동일 옵션)
  - 차단 시 글/댓글 함께 삭제
  - 차단 없이 삭제만 실행
  - 사유 텍스트 (개별)
- 금지어 개별 차단 설정 실제 집행 연결 수정
  - 문자열(`blockReasonPrefix`) 추측 대신 명시적인 `filterSource=KEYWORD` 기반으로 override 적용
  - 게시글/댓글 모두 금지어 감지 시 `keyword_*` 설정이 실제 차단/사유/삭제모드에 반영되도록 수정
- 기존 차단+삭제 경로 회귀 수정
  - `update_avoid_list` 요청의 `del_chk` 값을 `Y/N`이 아니라 서버가 허용하는 `1/0`으로 복구
  - delete-only 추가 이후 깨진 기본 차단/삭제 요청 호환성 복구
- 처리 방식 드롭다운 추가로 UI 구조 재정리
  - `삭제` / `차단`을 먼저 선택하고, `차단` 선택 시에만 차단 기간/차단 시 삭제/차단 사유가 보이도록 변경
  - 차단 기간 드롭다운은 원래 형태(시간만 선택)로 복구
  - 기본 차단 설정과 금지어 개별 차단 설정 모두 동일 구조로 통일
- 유저 필터 / 닉네임 필터 개별 차단 설정 1차 적용
  - UI에 `개별 차단 설정 사용` + `처리 방식(삭제/차단)` + 차단 상세 설정 추가
  - 서비스 집행부에서 `USER` / `NICKNAME` filter source 기준 override 적용
  - 저장 키: `user_*`, `nickname_*`
- URL 필터 / 보이스 필터 개별 차단 설정 1차 적용
  - UI에 `개별 차단 설정 사용` + `처리 방식(삭제/차단)` + 차단 상세 설정 추가
  - 서비스 집행부에서 `URL` / `VOICE` filter source 기준 override 적용
  - 저장 키: `url_*`, `voice_*`
- 이미지 필터 / 스팸코드 필터 개별 차단 설정 1차 적용
  - UI에 `개별 차단 설정 사용` + `처리 방식(삭제/차단)` + 차단 상세 설정 추가
  - 서비스 집행부에서 `IMAGE` / `SPAM` filter source 기준 override 적용
  - 저장 키: `image_*`, `spam_*`
- AI 필터 개별 차단 설정 1차 적용
  - AI 설정 화면에 `개별 차단 설정 사용` + `처리 방식(삭제/차단)` + 차단 상세 설정 추가
  - 저장 키: `ai_use_custom_action_config`, `ai_delete_only_mode`, `ai_block_duration_hours`, `ai_delete_post_on_block`, `ai_block_reason_text`
  - AI `BLOCK` 결과 집행 지점에서만 `ai_*` override 적용 (review/fallback에는 미적용)
- beta APK Drive 업로드를 서비스 계정으로 자동화 (수동 OAuth 불필요)

### 기술 포인트
- 게시글 삭제: mini/board/delete 상세 삭제 경로는 서버가 막아서 포기하고 목록 체크 삭제 AJAX 경로로 전환
- 금지어 필터 집행부는 `keyword_use_custom_action_config=true` 시 keyword_* 저장 키 기준 override 적용
- 개별 차단 설정 disabled 상태에서는 기본 차단 설정이 그대로 적용됨
- Drive 업로드는 service-account.json 경로의 서비스 계정(drive-uploader@armbandbot.iam.gserviceaccount.com)으로 처리

- debug: ����� �α� �������Ⱑ ��ü �α׸� �����ϵ��� ����, AI ��ġ ���л��� ����Ȯ�� ��Ŀ �߰�

- debug: AI ��ġ ��� ���� ��Ŀ(MARKER_AI_*_V2) �߰� �� ���� ������ ���� �ٷ� ����

- fix: AI ��ġ �������(Ÿ ��/Ÿ ���) ��θ� �ӽ� ��Ȱ��ȭ�� ���� �� �߽� ���� �帧���� ���

- debug: AI ���� ���� �α� �߰� (provider/model/key fingerprint/urlHasKey/header mode)

- debug: AI �α� ���ڵ�/ǥ�� ���� ȸ�ǿ����� ���� ���� �α� ���ο� auth/url/key ������ ����

- debug: AI ���� logger ��� BotService sendLog�� ȣ�� ��Ÿ(provider/model/endpointHost/urlHasKey/key����) ���� ���

- debug: �� AI �α� �� ��� ���� 'ȣ�� ����'/'AI ��ġ ȣ�� ����' ���ο� provider/endpointHost/urlHasKey/keyLen ���� ���� ����

- debug: ������ ���ϼ� ������ build stamp b8103ef�� ���� AI �α� ������ ���� ����

- debug: �ѱ� ���ڵ� ���� ������ ���� ASCII build stamp(AISTAMP/AIFAILSTAMP)�� AI �α� �� �տ� ����

- beta2 ����: ���ϸ�/�������� 1.3.0-beta2�� �����Ͽ� �� APK ���� �� ���ε� ��� �и� ����

- AI ��ġ ������� ����: ���� �� �� ��ġ ����� ��/��� �����ȹ���� �ٽ� �����ϰ�, ������� ���� �α׸� �߰�

- AI ��ġ ��ó�� ����: ��ġ���� �߰ߵ� �ٸ� ��/��� ���� ��ȹ�� �� ���� pending ��ȹ���� �����ϰ�, �ش� �� ��湮 �� �Һ� �α׿� �Բ� ���� ����ǵ��� ����

- AI ��ġ ������� ���� 2��: ���� immediate post/comment ��ó�� ������ ���� ai_override ��å �ؼ��� ������ ä �����ϰ�, ���� �� pending fallback ����

- 1.3.0 ����ȭ: AI ��û �غ�/���� �̸�����/���� ��Ÿ �� �ű� AI ���� ���� �α׸� ����� ��忡���� ����ϵ��� ����

- ���� �غ�: 1.3.0 / 1.3.1 ���� ���� ���� �߰� �� ������/Ȩ ȭ�� ǥ�⸦ 1.3.0���� ����

- ���� �� ����: AI ������ ��� ī��Ʈ �α� ���ŷ� ����� ���� �α׸� �߰� ����

- ���� ������: ���庿_v1.3.0.apk ���ε� �� Google Docs ��ġ��Ʈ �ǿ� 1.3.0 �׸� �ݿ�

- ���� ����: �Ŵ��� �ǿ� ���� ����/���ͺ� ���� ����/AI ���� � ���� �ݿ�, ��ġ��Ʈ ���� �������� ����1�������� �Ϲ� �ؽ�Ʈ ��Ÿ�Ϸ� ����

- ���� ����: ���� ���� ������ ó�� ����� ���� �帧(ó�� ��� �� ������ ���� �Ⱓ/���� �� ���� ���� ����)���� ���ۼ�

- ���� ������ ����: �Ŵ��� ���� ���� �帧�� AI ���� ���� ���� ��踦 �߰� ����

- ���� ���� ����: AI ���� ���� ����/� ���� AI ���� ���η� ���ġ�ϰ� ����/���� �ܶ� ��Ÿ���� �Ŵ��� ��Ģ�� �°� ����

- ���� ����: �Ŵ��� ������ 1.3.0���� �����ϰ� 4�� ���� ������ ����/�������� �ܶ� ��Ÿ���� �Ŵ��� ��Ģ�� �°� ����

- 1.3.1 �غ�: beta1 ���� ���� ��ȯ �� 1.3.1 �۾� ��ȹ ���� �߰�

- 1.3.1 �غ�: ��� �켱������ �ܰ躰 ���� ������ docs/roadmap_1_3_1.md �ε�� ������ ����

- 1.3.1-beta1: �����/PC ��� URL�� ����ۡ����Ӹ� ������ ���� stable list URL�� �����ϰ�, �˻��� ��忡���� ����� ���Ǹ� �����ϵ��� ����

- 1.3.1-beta1: �˻��� ��� �α��� ������� ���� ������ stable list URL�� �����ϵ��� ����

- 1.3.1 �غ�: ���� ���� 1�� ��å�� ���� �߽� �������� Ȯ���ϰ� �ε�� �� ���� �޸� ���� �߰�

- 1.3.1-beta1: ���� ���� 1���� �������� ��Ÿ�� ���� ����� BotService�� �߰�

- 1.3.1-beta1: ����/���� BLOCK_EXECUTE �߻� �� �ֱ� �̺�Ʈ�� �����ϰ� �Ӱ�ġ �ʰ� �� ���� ���� ���¸� �ڵ� Ȱ��ȭ�ϵ��� ��� �߰�

- 1.3.1-beta1: ���� ���� ���� Ȱ��ȭ �� �ű� ����/���� ���� ���� �������� �ٷ� ó���ϴ� ��� �߰�

- 1.3.1-beta1: ���� ���� ������ ���� BLOCK_EXECUTE ��ݿ��� �� ����/���� �� ���� ���� �������� ��ȯ

- 1.3.1-beta1: BotDetailScreen�� ���� ���� ���� ���� �׸�� ���� ���� ȭ�� �߰�

- 1.3.1-beta1: ���� ������ �� ���� �ð��� �ƴ϶� �Խñ� �ۼ� �ð� ��� ���� �������� �ٲٰ� anchor ���� �۸� �����ϵ��� ����

- 1.3.1-beta1: ���� ���� ���� ȭ�� ������ �ۼ� �ð� ��� ���� ��� �𵨿� �°� ����

- 1.3.1-beta1: ���� ������ ������ ���� ���� ��� ���� ���� �ߵ��ϵ��� ��ġ��, ������ ���� ���� �۵� ���� ��� �����ϵ��� ����

- 1.3.1-beta1: ���� ���� ���� ���� �� ��ȣ ������ ��� �����ϴ� ��ó���� ���� ���� ���� �α� �߰�

- 1.3.1-beta1: ���� ���� ����� ����, ���� ������ ���� ������ ���� ���� ���ذ����� ���� ����, ���� ���� ����â�� ���� ���� �ȳ� ���� �߰�

- 1.3.1-beta1: ���� ���� ���� ���տ� ���� �ݺ� �����Ǵ� ���� ����, ���� ���� ������ ���� ���� ������ ���� ��� ��� ���η� �̵�

- 1.3.1-beta1: 게시글/댓글 검사에서 꺼진 필터는 아예 실행하지 않도록 정리해 유저/닉네임/유동/깡계/금지어/URL/스팸코드/이미지/보이스의 불필요한 검사와 디버그 로그를 줄임

- 1.3.1-beta2: 꺼진 필터 검사 생략 수정본을 별도 베타2 파일명으로 재빌드하고 업로드해, 기존 beta1과 구분해서 재설치 검증할 수 있도록 정리

## 1.3.3 release

### 주요 변화
- 도배 방지 기능 추가: 최근 글의 작성 시각 간격을 기준으로 도배 상황을 감지하고, 감지에 사용된 샘플 글부터 이후 대상 글까지 삭제하도록 정리
- 일반/개념글/말머리/검색 감시 경로 정리 및 추천 페이지/특정 말머리/검색 추천 페이지 감시 지원 강화
- 검색 모드와 일반 모드의 페이지 순회 로직을 분리 유지하면서 URL 안정화 처리 개선
- 꺼진 필터는 실제 검사에서 제외하도록 최적화해 불필요한 검사와 디버그 로그 감소
- 디버그 성능 로그 추가: 페이지 fetch, 상세 fetch, 댓글 fetch, 스냅샷 저장, 게시글 전체 처리 시간 확인 가능
- 디버그 로그 검토 결과 beta2에서 켜진 필터만 실제 검사되는 동작 확인
- 2026-04-22 핫픽스 1차: mgallery(`gallType=M`) 게시글 삭제 요청이 일반 gallery 경로로 나가던 문제를 수정해, 게시글 삭제-only와 도배 방지 샘플/신규 글 삭제가 모두 `mini_manager_board_ajax/delete_list` 경로를 사용하도록 보정
- 2026-04-22 핫픽스 2차: 게시글 삭제 요청의 `ci_t`를 cookie의 `ci_c`가 아니라 상세 페이지에서 읽은 실제 `ci_t(tokenToUse)`로 전송하도록 수정
- 2026-04-22 핫픽스 3차: 실제 브라우저 cURL 기준으로 마이너(`M`)는 `minor_manager_board_ajax/delete_list`, 미니(`MI`)는 `mini_manager_board_ajax/delete_list`를 사용하고, 게시글 삭제 referer를 목록 URL로 맞춤
- 2026-04-22 핫픽스 4차: 도배 감지 샘플을 최신 글 전체가 아니라 유동/깡계 후보만 추린 뒤 그중 최신 N개로 계산하도록 수정
- 2026-04-23 핫픽스 5차: 도배 방지 깡계 후보 판정은 UID가 있는 작성자에만 적용되도록 정리해, 유동 글이 깡계로 섞여 보이거나 오판정되는 문제를 줄임
- 도배 방지 삭제 진단용 최소 디버그 로그 추가: 디버그 모드에서 `gallType`, `gallId`, `글번호`, 실제 `deleteUrl` 확인 가능

### 릴리즈 산출물
- versionCode = 50
- versionName = 1.3.3
- APK 파일명: 완장봇_v1.3.3.apk
- SHA256: 4688457FA01C2D9744BAAB8C3A8964EC62314C9912598577A431C254FD9BDD9B
- Release Drive file ID: 1st-5cq6m0yf7ZCNgmmv2_2pukxjXJ6gH
- Google Docs `완장봇 매뉴얼 & 패치노트`에 1.3.3 항목 추가 반영

## 1.3.4-beta1 구현 완료

### 주요 변화
- 해외 IP 필터 추가
- DC에 표시되는 IP 앞 두 자리 기준으로 한국 할당 IPv4 대역이 아니면 해외 IP로 판단
- 해외 IP 게시글/댓글 차단 토글 추가
- 해외 IP 차단 로그와 사유 문구 추가
- KRNIC 기준 한국 IPv4 대역을 앱 내부 목록으로 반영하고 중복 없이 정리

### 빌드 정보
- versionCode = 51
- versionName = 1.3.4-beta1
- APK: 완장봇_v1.3.4-beta1.apk
- SHA256: 6F18599320592BDC88E1EFFE0B061CC780DD4186DE743EA844FF26C8DD9EDB40
- Drive file ID: 1pziDpqOOiFSUkrl_sTNGuEFAtDzaQMmn

## 1.3.4-beta2 구현 완료

### 주요 변화
- 해외 IP 필터의 한국 IP 기준 목록을 IP2Location LITE KR 데이터로 확장
- DC에 표시되는 앞 두 자리 IP 기준 한국 prefix가 2,130개에서 2,927개로 증가
- 해외 IP 필터에도 개별 차단 설정 추가
  - 차단 없이 삭제만 실행
  - 차단 기간
  - 차단 시 글/댓글 함께 삭제
  - 차단 사유 개별 설정
- 해외 IP 게시글/댓글 차단 모두 개별 설정을 따르도록 연결

### 빌드 정보
- versionCode = 52
- versionName = 1.3.4-beta2
- APK: 완장봇_v1.3.4-beta2.apk
- SHA256: 91439E6264152DB92AA17ADFC27F3C62585174055880B6E01B333415349CA329
- Drive file ID: 13uxZtcROtND6immCGvSekKHvcTo5reT4

## 1.3.4-beta3 구현 완료

### 주요 변화
- 갤러리 설정 자동 갱신 기능 추가
- 봇 사이클 시작 시 마지막 갱신 성공 시각과 현재 시각을 비교해, 설정한 주기가 지났을 때만 갱신 요청 실행
- 실패 시 성공 시각은 갱신하지 않고 최소 5분 간격으로 재시도하도록 보호
- 마이너/미니 갤러리 모두 `update_ipblock` 저장 요청 지원
- VPN 제한, 전체 통신사 IP 제한, 특정 통신사 IP 대역 제한, 이미지/동영상 첨부 제한 갱신 설정 추가
- DC 드롭다운에 있는 허용 시간만 선택 가능하도록 고정 선택지 적용
- 여러 대상 URL이 있을 경우 갤러리별로 중복 없이 갱신 요청 수행

### 빌드 정보
- versionCode = 53
- versionName = 1.3.4-beta3
- APK: 완장봇_v1.3.4-beta3.apk
- SHA256: DD5B9606FD0CB229F951FF5994F66395A39A3E1A78F560D4B36912DB0A15B2A1
- Drive file ID: 1eRljHma1fHRYfXQm_ojDo5_FKSubtxuJ

## 1.3.4-beta4 구현 완료

### 주요 변화
- 봇 설정 메인 목록에 `갤러리 설정 자동 갱신` 진입 항목 추가
- 자동 갱신 상세 화면은 유지하고, 기본 탐색 설정 영역에서 바로 들어갈 수 있도록 연결

### 빌드 정보
- versionCode = 54
- versionName = 1.3.4-beta4
- APK: 완장봇_v1.3.4-beta4.apk
- SHA256: 5EBD32E8C4816BB0D7D948195BE8D5B01FD2644866201C1944D23AB6702A4942
- Drive file ID: 1BHUQF3EBTwsmrLJhDX4sgwmbJNEZQMuy

## 1.3.4-beta5 구현 완료

### 주요 변화
- 갤러리 설정 자동 갱신의 마지막 성공/시도 시각이 봇별 설정 저장소에 저장되는 구조 확인
- 봇을 새로 시작할 때 해당 봇의 마지막 갱신 성공 시각과 마지막 시도 시각을 초기화하도록 수정
- 긴급 설정 변경 후 봇 재시작 시 다음 사이클에서 즉시 갱신 요청을 보낼 수 있도록 개선

### 빌드 정보
- versionCode = 55
- versionName = 1.3.4-beta5
- APK: 완장봇_v1.3.4-beta5.apk
- SHA256: 3145A889461C69C14B5F0C7E6F044AF85E633FC507979F255F76316D27B903C7
- Drive file ID: 1AiMvDQmwpt5UVgHkfuIw3sJhj630g0e4

## 1.3.4-beta6 구현 완료

### 주요 변화
- 갤러리 설정 자동 갱신 상세 화면 UI 정리
- 마스터 토글이 꺼져 있으면 하위 설정을 흐리게 표시하고 조작되지 않도록 변경
- `IP 제한 갱신 payload` 문구를 `IP 제한 갱신`으로 변경
- VPN/전체 통신사 IP/특정 통신사 IP 대역 토글의 개별 설명을 제거하고, 상위 설명으로 통합
- 전체 상태 저장형 주의 문구를 마스터 토글 상세 설명으로 이동

### 빌드 정보
- versionCode = 56
- versionName = 1.3.4-beta6
- APK: 완장봇_v1.3.4-beta6.apk
- SHA256: C45B5B3009652540639717D152199433FB23DDC76CAAB48D0303A3CEC63EA965
- Drive file ID: 1In6DxtlxgCtenWEARBcJEEMVuirueY9d

## 1.3.4-beta7 구현 완료

### 주요 변화
- 갤러리 설정 자동 갱신 상세 화면 문구 정리
- 마스터 토글 설명을 짧고 명확하게 변경
- 갱신 주기 안내를 사이클 시작 기준 동작 설명으로 변경
- 이미지/동영상 첨부 제한 안내를 갱신 주기 기준 설명으로 변경

### 빌드 정보
- versionCode = 57
- versionName = 1.3.4-beta7
- APK: 완장봇_v1.3.4-beta7.apk
- SHA256: 03A60D55268487F7892747A71EF2AE89C875C8261844D66D989A5B427FEE04F0
- Drive file ID: 19G5QHUD1uKg8RFcT3j4Qh3bILfkwnJ0D

## 1.3.4-beta8 구현 완료

### 주요 변화
- 금지어 필터 적용 대상 제한 추가
- 금지어 필터 화면에 `유동에게만 적용`, `깡계에게만 적용` 토글 추가
- 두 토글이 모두 꺼져 있으면 기존처럼 모든 작성자에게 금지어 필터 적용
- 유동/깡계 토글 중 하나 이상 켜져 있으면 금지어가 감지된 경우에만 작성자 조건을 확인해 최종 차단 여부 결정
- 유동 판정은 기존 UID 없음 기준을 재사용하고, 깡계 판정은 기존 갤로그 글/댓글 수 기준과 캐시를 재사용

### 빌드 정보
- versionCode = 58
- versionName = 1.3.4-beta8
- APK: 완장봇_v1.3.4-beta8.apk
- SHA256: 7BAE1B021DC42C85EF0B8066D60372EC92F2D4F34963E7BF9F6060A13F8890C6
- Drive file ID: 1iyQafdAKchHAQ-UdLumA_lJgDA4ccxvs

## 1.3.4-beta9 구현 완료

### 주요 변화
- 깡계 판정 방식 선택 추가
  - 글+댓글 수
  - 글 수/댓글 수
  - 신규 고정닉 표시
- 글+댓글 수 방식에서는 글 수와 댓글 수의 합이 기준값 미만이면 깡계로 판단
- 글 수/댓글 수 방식은 기존처럼 둘 중 하나라도 기준 미만이면 깡계로 판단
- 신규 고정닉 표시 방식에서는 `newnik.gif`, `fix_newnik.gif`를 모두 감지해 디시 자체 신규 고정닉 표시 계정으로 판단
- 댓글은 댓글 API의 `gallog_icon` 필드에서 신규 고정닉 표시를 감지하도록 연결
- 신규 고정닉 표시 선택 시 설정 방법 안내 문구 추가

### 빌드 정보
- versionCode = 59
- versionName = 1.3.4-beta9
- APK: 완장봇_v1.3.4-beta9.apk
- SHA256: F4E6A82D66574DC872743080A466020C7980F44F87672D9D1E85E5DCE1CB139D
- Drive file ID: 1uRZ_uvzlOdafLCA2OSMc4k2g_Rzl8VWz

## 1.3.4-beta10 구현 완료

### 주요 변화
- 봇 상세 화면 진입 시 크래시 가능성 보완
- 새로 추가된 깡계 판정 방식/글댓합 기준 설정을 읽을 때 SharedPreferences 타입이 예상과 달라도 안전하게 기본값으로 처리하도록 수정
- 기존 설정 복사/백업/이전 베타 설치 상태에서 설정 타입이 꼬여도 상세 화면이 종료되지 않도록 보호

### 빌드 정보
- versionCode = 60
- versionName = 1.3.4-beta10
- APK: 완장봇_v1.3.4-beta10.apk
- SHA256: F77B9212FBEF0A7AA5DBB968BE5ABFFB825A0551552DA94E1A91DDD815A8D4EC
- Drive file ID: 1jq_pduzgVPrUf9bysb9swQt-Qho2U2wq

## 1.3.4-beta11 구현 완료

### 주요 변화
- beta9 이후 봇 상세 화면 진입 직후 종료되는 문제 대응 범위 확대
- 깡계 판정 방식 드롭다운 관련 상태/설정 읽기를 BotDetailScreen 최상단 초기화에서 제거
- 해당 상태는 실제 `깡계` 설정 화면을 열 때만 초기화되도록 변경하여, 봇 상세 기본 진입 경로와 신규 UI 상태를 분리
- beta10의 SharedPreferences 타입 안전 처리도 유지

### 빌드 정보
- versionCode = 61
- versionName = 1.3.4-beta11
- APK: 완장봇_v1.3.4-beta11.apk
- SHA256: E1CB2251175BB4D38C715814A22844960B1FC43CA35E616F4C5A7B0E984AA458
- Drive file ID: 1qDxCaEzdaYdt-PWJ1clD-F9tYwyD3cd5

## 1.3.4-beta12 구현 완료

### 주요 변화
- 도배 방지의 `깡계 대상` 판정을 깡계 필터 설정의 판정 방식과 통합
  - `글+댓글 수`, `글 수/댓글 수`, `신규 고정닉 표시` 모두 반영
  - 신규 고정닉 표시 방식에서는 게시글 작성자 영역의 `newnik.gif`, `fix_newnik.gif` 감지 결과 사용
- 금지어 필터의 `깡계에게만 적용` 설명에 현재 깡계 판정 기준 표시 추가
- 도배 방지의 `깡계 대상` 설명에 현재 깡계 판정 기준 표시 추가
- 봇 설정 내보내기/가져오기에 `kkang_detection_mode`, `kkang_total_min` 포함
- BotService 설정 로딩에서도 깡계 판정 방식/기준값을 타입 안전하게 읽도록 보강

### 빌드 정보
- versionCode = 62
- versionName = 1.3.4-beta12
- APK: 완장봇_v1.3.4-beta12.apk
- SHA256: A44759C10DEF7A1731513FF9CCB4B66D60102D8DDD99B573111DC1F1156BA81C
- Drive file ID: 1IfUUaer4QFbQFY1bhyi28rLwN4tFEEJ_

## 1.3.4-beta13 구현 완료

### 주요 변화
- 봇 목록 화면의 우측 하단 세로 플로팅 버튼을 하단 고정 가로 버튼 영역으로 변경
  - 순서: 봇 추가, 불러오기, 다크/라이트모드
  - 동일 크기 버튼, 중앙 정렬, 버튼 간격 적용
  - 봇 목록 스크롤 영역이 하단 버튼 영역과 겹치지 않도록 조정
- 활동 로그 화면의 우측 하단 세로 버튼을 로그 영역 아래 하단 고정 가로 버튼 영역으로 변경
  - 순서: 맨 위로, 맨 밑으로, 로그 저장, 디버그 로그 저장, 로그 삭제
  - 로그 내용과 버튼이 겹치지 않도록 분리
- 메인 화면 표시 버전을 1.3.4-beta13으로 갱신

### 빌드 정보
- versionCode = 63
- versionName = 1.3.4-beta13
- APK: 완장봇_v1.3.4-beta13.apk
- SHA256: 12A2E5564EB2F581342279B0A5220248EEE6B67B7D55CD60CD561769C79E7AC4
- Drive file ID: 1SWFKsv5js1_tZefzBME13ly3l5dtH2oj

## 1.3.4-beta14 구현 완료

### 주요 변화
- 봇 목록/활동 로그 액션 바 스타일 통일
- 두 화면 모두 하단 전체를 차지하는 얇은 액션 바 형태로 정리
- 액션 바 버튼별 배경/그림자 제거
- 아이콘 색상 통일
  - 라이트 모드: 짙은 남색
  - 다크 모드: 흰색
- 버튼 크기와 액션 바 두께를 줄여 더 가볍고 모던하게 조정
- 메인 화면 표시 버전을 1.3.4-beta14로 갱신

### 빌드 정보
- versionCode = 64
- versionName = 1.3.4-beta14
- APK: 완장봇_v1.3.4-beta14.apk
- SHA256: F5BF8E1FD3E5A3CAEBD4E2BD53A582897A0D8F416CCA412ECBB363CD695715DD
- Drive file ID: 1J5a9rglsDHrDEoJr1CHFn7_LzrudH4IK

## 1.3.4-beta15 구현 완료

### 주요 변화
- 봇 목록 하단 액션 바를 더 얇게 조정
  - 버튼 크기 축소
  - 상하 여백 축소
- 활동 로그 액션 바를 별도 블록처럼 보이지 않도록 조정
  - 둥근 모서리/그림자/상단 여백 제거
  - 하단에 붙은 전체 폭 액션 바 형태로 변경
  - 버튼 크기와 상하 여백 축소
- 활동 로그 `로그 저장` 아이콘을 저장 아이콘에서 내보내기 아이콘으로 변경
- 스냅샷 상세 페이지의 스냅샷 저장/추출 아이콘도 내보내기 아이콘으로 변경
- 메인 화면 표시 버전을 1.3.4-beta15로 갱신

### 빌드 정보
- versionCode = 65
- versionName = 1.3.4-beta15
- APK: 완장봇_v1.3.4-beta15.apk
- SHA256: 11DB269303485A8198316A0CFEC67FBE14A1AC7A79309833EEAB3B38CA5A4B60
- Drive file ID: 1_HSoQ-1ffywyEHQ0TDCqfpMOprzAc70-

## 1.3.4-beta16 구현 완료

### 주요 변화
- 활동 로그 액션 바가 화면 하단에 붙지 않고 떠 보이던 문제 수정
- 원인: 활동 로그/설정 탭 공용 콘텐츠 `Box`에 좌우 패딩이 적용되어 액션 바도 그 내부 폭과 위치에 갇혀 있었음
- 수정: 공용 콘텐츠 영역의 전역 좌우 패딩을 제거하고, 설정 탭/로그 필터/로그 박스에만 개별 패딩 적용
- 활동 로그 액션 바는 전체 폭을 사용하도록 분리되어 봇 목록 화면 액션 바처럼 하단에 붙도록 조정
- 메인 화면 표시 버전을 1.3.4-beta16으로 갱신

### 빌드 정보
- versionCode = 66
- versionName = 1.3.4-beta16
- APK: 완장봇_v1.3.4-beta16.apk
- SHA256: AEEE4D63F5E7B56E9918E8DA2D66A73E69938A43C7BF7AEB0C552A83DE27D0A6
- Drive file ID: 1rbskRFIzUa8ZlSPJrhNodqJ4X-OCsUCb

## 1.3.4-beta17 구현 완료

### 주요 변화
- 활동 로그 액션 바를 로그 콘텐츠 Column 내부에서 분리해, 로그 탭 전용 `Scaffold(bottomBar)`의 하단 바 영역으로 이동
- 이제 로그 필터/로그 박스와 액션 바가 같은 수준의 콘텐츠에 들어가지 않고, 액션 바가 별도 하단 영역으로 배치됨
- 봇 목록 화면처럼 액션 바가 화면 하단 전체 폭에 붙도록 구조 조정
- 기존 로그 저장/디버그 로그 저장/삭제/맨위/맨아래 동작 유지
- 메인 화면 표시 버전을 1.3.4-beta17로 갱신

### 빌드 정보
- versionCode = 67
- versionName = 1.3.4-beta17
- APK: 완장봇_v1.3.4-beta17.apk
- SHA256: 9EE334CCA1604D7A1B28241BC284E307D91CE76E0BB5CB76E7CBA4F4D4BA1748
- Drive file ID: 1tgPcZAEvdyuNuAfVgKFf6tmQXeqzdloM

## 1.3.4-beta19 구현 완료

### 주요 변화
- 봇 목록/활동 로그 하단 액션 바를 유튜브식 `아이콘 + 한글 라벨` 구조로 변경
- 봇 목록 라벨
  - 봇 추가
  - 불러오기
  - 다크 모드 / 라이트 모드
- 활동 로그 라벨
  - 맨 위로
  - 맨 아래로
  - 내보내기
  - 디버그
  - 로그 삭제
- 기존 아이콘 색상 정책 유지
  - 라이트 모드: 짙은 남색
  - 다크 모드: 흰색
- 메인 화면 표시 버전을 1.3.4-beta19로 갱신

### 빌드 정보
- versionCode = 69
- versionName = 1.3.4-beta19
- APK: 완장봇_v1.3.4-beta19.apk
- SHA256: 2A3206D436372CE21B343126C6C9A9DBC521A6EF7ADA9400480B1603758EA7F8
- Drive file ID: 1fpDkmY0upkTuuZ7Uu2sFg9gtt81SZLy3

## 1.3.4-beta20 구현 완료

### 주요 변화
- 하단 액션 바 아이콘 크기를 더 크게 조정
- 아이콘뿐 아니라 라벨까지 포함한 전체 영역이 버튼으로 동작하도록 변경
- 봇 목록 하단 액션 바에 DB 대시보드 이동 버튼 추가
  - 아이콘: 플로피디스크
  - 라벨: DB
- DB 대시보드 우측 상단에 DB 삭제 버튼 추가
  - 삭제 전 확인 팝업 표시
  - 공용 DB의 검사 기록/차단 기록 전체 초기화
- 메인 화면 표시 버전을 1.3.4-beta20으로 갱신

### 빌드 정보
- versionCode = 70
- versionName = 1.3.4-beta20
- APK: 완장봇_v1.3.4-beta20.apk
- SHA256: 02260B40F2F36D1BFFB7B86654ACDACA9D2D5ED29B06DF53A0E17AF687196129
- Drive file ID: 1yydxRrCNIm3OCd6-CnVzrT0hTktDHLMA

## 1.3.4-beta21 구현 완료

### 주요 변화
- 봇 목록의 DB 버튼 진입/복귀를 다른 상세 화면처럼 슬라이드+페이드 애니메이션으로 변경
- 봇 목록에서 연 DB 대시보드에서 시스템 뒤로가기 시 봇 목록으로 복귀하도록 수정
- 봇 목록 상단 안내 블록 제거, 목록 표시 공간 확대
- 완장봇 제목/버전 카드 우측에 도움말 버튼 추가
  - 기존 기본 안내 문구는 도움말 팝업으로 이동
- 활동 로그 필터칩 상단 공백 축소, 로그 영역을 위로 확장
- 봇 상세 시스템 관리 영역의 공용 DB 초기화 버튼 제거
- 개발자 설정의 DB 대시보드 버튼 제거
- DB 대시보드 상단 버튼 재배치
  - 정렬 버튼 오른쪽에 알약형 `초기화` 버튼 배치
  - X 없는 휴지통 아이콘 사용
- DB 초기화 확인 팝업에 현재 기록된 게시글 수 표시
- DB 전체 초기화 시 저장된 스냅샷 파일/스냅샷 캐시도 함께 삭제
- DB 대시보드 기록 행 스와이프 삭제 추가
  - 오른쪽 스와이프로 삭제 버튼 표시
  - 확인 팝업 후 해당 DB 정보와 스냅샷 삭제

### 빌드 정보
- versionCode = 71
- versionName = 1.3.4-beta21
- APK: 완장봇_v1.3.4-beta21.apk
- SHA256: AF46DF9AE8845AC3189F81D61A527C22D22CD1E29D24332A2EE41CB1501C7A54
- Drive file ID: 17vtC7HQRJ-sIa1mawAUxJy9FWoBvN4bk

## 1.3.4-beta22 구현 완료

### 주요 변화
- 봇 목록 하단 액션바의 버튼 아래 공백 최소화
- DB 대시보드 기록 스와이프 방향을 왼쪽으로 변경
- DB 대시보드 스와이프 삭제 버튼 크기/모양을 봇 목록 삭제 버튼과 통일
- DB 대시보드 정렬 버튼을 검색창 우측으로 이동하고 검색창 폭 조정
- DB 대시보드 검색에서 글 번호(postNum) 검색 지원
- 활동 로그 태그 버튼 상단 공백 추가 축소
- 활동 로그 줄 간격을 절반 수준으로 축소
- 메인 화면 표시 버전을 1.3.4-beta22로 갱신

### 빌드 정보
- versionCode = 72
- versionName = 1.3.4-beta22
- APK: 완장봇_v1.3.4-beta22.apk
- SHA256: 4B8E8CBA0303EAE8BBDE766F49DD726221CA0D6249384EC33417FFB2A8FA9710
- Drive file ID: 1wDisVKtFnttdcyr20fEm0jxzM-VErnVp

## 1.3.4-beta23 구현 완료

### 주요 변화
- 장시간 운용 중 런타임 자원 누적 방어 로직 추가
- 스냅샷 큐를 무제한에서 최대 80개 대기 제한으로 변경
- AI 배치 결과/대기 실행 계획/도배 이벤트 런타임 캐시 상한 정리 추가
- 봇 STOP/종료 시 해당 봇의 런타임 캐시와 헬스 상태 정리
- 사이클 시작/종료 시 런타임 캐시 정리 수행
- 활동 로그 메모리 상한을 5000개에서 3000개로 축소
- 1시간 주기 헬스 로그 추가
  - 메모리 사용량
  - 스레드 수
  - 활성 봇 수
  - 스냅샷 큐 대기 수
  - AI/도배/로그 메모리 상태
- 메모리 사용량이 높고 장시간 운용 중일 때 보수적 정리 요청 실행
- 헬스 로그를 별도 카테고리로 분류
- 활동 로그 필터에 `헬스` 탭 추가

### 빌드 정보
- versionCode = 73
- versionName = 1.3.4-beta23
- APK: 완장봇_v1.3.4-beta23.apk
- SHA256: D16FEF8E7A943073AEA7AD9EDE576D6FB85FE1B688EEF83A93D7DD0001C576ED
- Drive file ID: 1tmMnGcqAVwsaTuhCcCu4IafaBLjfad26

## 1.3.4-beta24 구현 완료

### 주요 변화
- DB 대시보드 개별 기록 삭제 범위 분리
- 공용 모니터링 기록 탭에서 일반 기록을 삭제해도 같은 글의 차단 상세 기록은 삭제하지 않도록 수정
- 차단 상세 기록 탭에서 차단 기록을 삭제해도 같은 글의 일반 기록은 삭제하지 않도록 유지
- 각 탭에서 삭제한 기록의 자체 스냅샷만 삭제
- 메인 화면 표시 버전을 1.3.4-beta24로 갱신

### 빌드 정보
- versionCode = 74
- versionName = 1.3.4-beta24
- APK: 완장봇_v1.3.4-beta24.apk
- SHA256: 0969F36E0A1A466CE15D51167BCF612CED9DE36A84E20B1B31B41EEE6447D385
- Drive file ID: 1Y61z4Q2zkjnzVyBAd9sDas1fP7zIxZaJ

## 1.3.4-beta25 구현 완료

### 주요 변화
- 일반 스냅샷과 차단 스냅샷의 DB 경로 분리 문제 수정
- 차단 발생 시 일반 DB 기록의 snapshotPath가 차단 스냅샷 경로로 덮이지 않도록 변경
- 일반 DB 기록 삭제 시 차단 스냅샷 HTML이 함께 삭제되던 문제 수정
- 일반 스냅샷은 최초/최신 구조 유지
  - 최초 저장 시 `_initial.html`만 저장
  - 이후 변경 저장 시 `_latest.html`을 새 내용으로 교체
  - 중간 일반 스냅샷 파일은 별도 누적하지 않음
- 스냅샷 뷰어가 `_initial.html`만 있는 첫 저장 상태와 `_latest.html`이 생긴 이후 상태를 모두 처리하도록 보강
- 메인 화면 표시 버전을 1.3.4-beta25로 갱신

### 빌드 정보
- versionCode = 75
- versionName = 1.3.4-beta25
- APK: 완장봇_v1.3.4-beta25.apk
- SHA256: 958B2ECF9A22C275221B45F8827782B17827DDFD57369D3F18F2924BD0C0D34A
- Drive file ID: 1BXIhzvz8ckKj973rSkRWP_11JOE4sTYD


## 1.3.4 official release (2026-04-26)

### Release
- VersionCode: 76
- VersionName: 1.3.4
- APK: 완장봇_v1.3.4.apk
- SHA256: BE87CEDF9FA05C3B23D4C35743FFE6901F12AC83FF340D40758F98FD10D4E9AF
- Drive file ID: 1xAzbaky0WkllgLBaXLqlk6_4UDc8Wl5J
- Drive link: https://drive.google.com/file/d/1xAzbaky0WkllgLBaXLqlk6_4UDc8Wl5J/view?usp=drivesdk

### 주요 반영
- 1.3.4-beta25 기반 정식 릴리즈 전환.
- 앱 표시 버전과 Gradle versionName을 1.3.4로 변경.
- Google Docs 매뉴얼/패치노트 탭을 1.3.4 기준으로 재작성.
- 매뉴얼은 신규 사용자도 흐름을 이해할 수 있도록 봇 목록, 활동 로그, 필터, AI, DB/스냅샷, 장시간 운용 섹션을 전체 맥락 기준으로 정리.
- 패치노트는 DB 대시보드, 스냅샷 분리, 깡계 판정 방식, 금지어 대상 제한, 갤러리 설정 자동 갱신, 헬스 로그/런타임 보호를 1.3.4 항목으로 반영.


## 1.3.5-beta1 (2026-04-26)

### 주요 변화
- 갤러리 설정 자동 갱신의 ci_t 토큰 확보 로직 보강.
- 기존에는 저장 쿠키의 ci_c 값만 사용했으나, 이제 갤러리 관리 페이지를 먼저 열어 input[name=ci_t] 값을 직접 추출합니다.
- 관리 페이지 토큰 추출에 실패할 때만 기존 ci_c 쿠키를 fallback으로 사용합니다.
- 토큰이 없을 때 로그를 ci_t 토큰 없음(관리 페이지/쿠키 모두 실패)로 구체화했습니다.
- 갱신 성공/실패 메시지에 토큰 출처(management_page 또는 cookie_ci_c)를 표시해 기기별 쿠키 차이 진단이 쉬워졌습니다.

### Release
- VersionCode: 77
- VersionName: 1.3.5-beta1
- APK: 완장봇_v1.3.5-beta1.apk
- SHA256: 6EA34B1C7EAB0FFF356F9D9CAC8EE528C443A09C88CB4BE43597F3B47CB27D9E
- Drive file ID: 164ryIvndVyI_dMIB8NsLvYGIyygj61nc
- Drive link: https://drive.google.com/file/d/164ryIvndVyI_dMIB8NsLvYGIyygj61nc/view?usp=drivesdk


## 1.3.5-beta2 (2026-04-26)

### 주요 변화
- 갤러리 설정 자동 갱신 토큰 확보 로직 추가 보강.
- 관리 페이지 GET 응답을 Connection.Response로 받아 HTTP status와 응답 쿠키를 확인합니다.
- 관리 페이지 응답 Set-Cookie의 ci_c를 확인하고, 있으면 POST 요청 Cookie에 병합한 뒤 ci_t로 사용합니다.
- 토큰 우선순위: 관리 페이지 input[name=ci_t] → 관리 페이지 응답 ci_c 쿠키 → 기존 저장 쿠키 ci_c.
- 실패 시 pageStatus, input 존재 여부, Set-Cookie ci_c 여부, 저장 쿠키 ci_c 여부를 로그에 포함해 원인 추적을 쉽게 했습니다.

### Release
- VersionCode: 78
- VersionName: 1.3.5-beta2
- APK: 완장봇_v1.3.5-beta2.apk
- SHA256: 80C4E8DA6D3C4853EF50AD7D8812BDA7A1C167F59C3A1569EE3129CE12A80233
- Drive file ID: 137p_aYqBjE32OCaTDatex7QFMA__dUba
- Drive link: https://drive.google.com/file/d/137p_aYqBjE32OCaTDatex7QFMA__dUba/view?usp=drivesdk


## 1.3.5 official release (2026-04-27)

### Release
- VersionCode: 79
- VersionName: 1.3.5
- APK: 완장봇_v1.3.5.apk
- SHA256: 50D4F2EF45748FC4457D7812BEFEAE109C3EE9EBB842EE2AC978634F634EB268
- Drive file ID: 1TAFZxJJ_uR61F1xf1GPYxgs-GqyIAmsL
- Drive link: https://drive.google.com/file/d/1TAFZxJJ_uR61F1xf1GPYxgs-GqyIAmsL/view?usp=drivesdk

### 주요 반영
- 1.3.5-beta2 검증 성공 후 정식 릴리즈 전환.
- 갤러리 설정 자동 갱신의 ci_t 확보 로직을 안정화했습니다.
- 관리 페이지 input ci_t, 관리 페이지 응답 ci_c, 기존 저장 쿠키 ci_c 순서로 토큰을 확보합니다.
- 응답 Set-Cookie의 ci_c가 새로 내려오면 POST 요청 Cookie에 병합해 갤러리 설정 저장 요청에 사용합니다.
- 일부 기기에서 오래된 로그인 쿠키에 ci_c가 없어 갤러리 설정 갱신이 실패하던 문제를 보완했습니다.

## 1.3.6-beta1 (2026-05-02)

### 주요 변경
- 차단 후속/기본 설정에 `차단 예외 글 설정` 추가.
- 줄바꿈으로 입력한 글 번호는 게시글과 해당 글의 댓글 전체를 차단 예외 처리.
- 예외 글 처리 시 기존 AI 대기/결과 계획도 정리하여 뒤늦은 AI 차단이 실행되지 않도록 보강.
- 설정 내보내기/가져오기에 차단 예외 글 번호 목록 포함.

### Release
- VersionCode: 80
- VersionName: 1.3.6-beta1
- APK: 완장봇_v1.3.6-beta1.apk
- SHA256: BB8811E7CA748BBB6D51CA31C13CE48F2911DF3A90556819312190A81CCC3B68
- Drive file ID: 12Hq9r12zGPcahKmgtL_jrpx--itdQ-bG
- Drive link: https://drive.google.com/file/d/12Hq9r12zGPcahKmgtL_jrpx--itdQ-bG/view?usp=drivesdk

## 1.3.6-beta2 (2026-05-02)

### 주요 변경
- `차단 예외 글 설정`을 차단 기본 설정 화면에서 분리.
- 차단 후속 동작 섹션에 별도 항목으로 배치해 필터별 개별 차단 설정과 무관하게 작동한다는 점을 명확히 표시.
- 예외 글 설정 상세 화면에 “게시글과 댓글 전체가 모든 차단 검사에서 제외됨” 안내 문구 추가.

### Release
- VersionCode: 81
- VersionName: 1.3.6-beta2
- APK: 완장봇_v1.3.6-beta2.apk
- SHA256: 8AAC9E9F012502C26D929FA5F00BD3B3E9B8B5A2547477686217B6CE61E07E40
- Drive file ID: 1ynOXC3jexBRz08KTFQf8_BJg2iy8PGDi
- Drive link: https://drive.google.com/file/d/1ynOXC3jexBRz08KTFQf8_BJg2iy8PGDi/view?usp=drivesdk

## 1.3.6-beta3 (2026-05-02)

### 주요 변경
- 차단 예외 글도 `모든 글 스냅샷`이 켜져 있으면 일반 글처럼 스냅샷을 저장하도록 수정.
- 예외 처리로 차단 검사는 건너뛰되, 전체 스냅샷 저장과 DB snapshotPath 기록은 유지.

### Release
- VersionCode: 82
- VersionName: 1.3.6-beta3
- APK: 완장봇_v1.3.6-beta3.apk
- SHA256: 1A309D73D12CBFC4A326A3799408C3C0E6B899E4D897AF7628459A1EC3ADE2C9
- Drive file ID: 19CEyvp7rHqClIjYcm3pN-CP3dB6Y2zkw
- Drive link: https://drive.google.com/file/d/19CEyvp7rHqClIjYcm3pN-CP3dB6Y2zkw/view?usp=drivesdk

## 1.3.6 official release (2026-05-02)

### Release
- VersionCode: 83
- VersionName: 1.3.6
- APK: 완장봇_v1.3.6.apk
- SHA256: BE5E574E2BAD666369A485C668BE5BD5DDF1886676DE585A32BC4F040AF7EBC4
- Drive file ID: 1ay9xwfDDnjdJ-sAYTgzzpoFVX1HedltH
- Drive link: https://drive.google.com/file/d/1ay9xwfDDnjdJ-sAYTgzzpoFVX1HedltH/view?usp=drivesdk

### 주요 반영
- 1.3.6-beta3 검증 완료 후 정식 릴리즈 전환.
- `차단 예외 글 설정` 추가: 등록한 글 번호의 게시글과 해당 댓글 전체를 모든 차단 검사에서 제외.
- 필터별 개별 차단 설정과 관계없이 작동하도록 차단 후속 동작 섹션의 별도 설정으로 분리.
- 차단 예외 글도 `모든 글 스냅샷`이 켜져 있으면 일반 글처럼 스냅샷을 저장하고 DB snapshotPath를 기록.
- 설정 내보내기/가져오기에 차단 예외 글 번호 목록 포함.

## 1.3.7-beta1

### 주요 변화
- 차단/삭제 요청이 실제 성공했을 때만 완료 로그, 알림, 차단 이력, DB 차단 상태를 남기도록 수정.
- 실패 응답이면 `[차단 실패]` 또는 `[삭제 실패]`와 서버 응답 일부를 로그로 표시.
- 댓글 차단 완료 카운트도 실제 성공한 건만 집계하도록 수정.
- 차단 및 댓글 삭제 API endpoint를 갤러리 타입(일반/마이너/미니)에 맞게 분기.

### 확인 필요
- “인식은 되지만 실제 차단/삭제가 안 됨” 제보에 대한 원인 추적용 베타.
- 실패 시 로그에 나오는 서버 응답을 확인하면 권한/토큰/endpoint 문제를 더 정확히 구분 가능.

## 1.3.7-beta2

### 주요 변화
- 차단/삭제 요청이 실패하면 해당 글의 DB 검사 완료 상태를 갱신하지 않아 다음 사이클에서 다시 시도하도록 수정.
- AI 실행계획 기반 차단/삭제가 실패하면 실행계획을 복원해 다음 사이클에서 재시도할 수 있도록 수정.
- 댓글 삭제 성공 건은 DB 저장 시 댓글 수에서 차감해 불필요한 재검사를 줄이도록 수정.
- 댓글 삭제 후 더 처리할 실패 건이 없고 `전문가 모드 + 모든 글 스냅샷`이 켜져 있으면 최신 댓글 목록으로 일반 스냅샷을 다시 저장하도록 수정.

### 확인 필요
- 실패 시 다음 사이클에서 동일 글 재검사/재시도 여부.
- 댓글 삭제 성공 후 목록 댓글 수와 DB 댓글 수가 맞아 불필요한 반복 상세 접근이 줄어드는지.
- 모든 글 스냅샷 ON 상태에서 댓글 삭제 후 일반 스냅샷이 삭제 후 댓글 목록으로 갱신되는지.

## 1.3.7-beta3 구현 완료

### 주요 변화
- 활동 로그 필터를 단일 선택에서 다중 선택 방식으로 변경
  - `전체` 선택 시 모든 로그 탭 선택
  - `전체` 해제 시 모든 로그 탭 해제
  - 개별 탭 선택 상태가 모두 켜지면 `전체`도 자동 선택 상태로 표시
  - `차단` 탭 명칭을 `처리 내역`으로 변경해 삭제/차단/보류 로그를 함께 표현
- 처리 방식에 `보류` 추가
  - 보류는 삭제/차단 요청을 보내지 않고 알림, 활동 로그, 보류 기록, 스냅샷만 저장
  - 기본 처리 방식과 필터별 개별 처리 방식에서 `삭제` / `차단` / `보류` 선택 가능
- 보류 기록 DB 추가
  - `hold_history` 테이블 추가 및 Room DB version 7 반영
  - 동일 글/댓글 반복 스캔 시 중복 보류 기록/알림 방지
  - DB 대시보드에 주황 톤의 `보류 기록` 탭 추가
- 처리 결과 표기 개선
  - 알림/활동 로그/상세 기록에 실제 처리 방식(`삭제` / `차단` / `보류`)이 드러나도록 정리

### 빌드 정보
- versionCode = 86
- versionName = 1.3.7-beta3
- APK: 완장봇_v1.3.7-beta3.apk
- SHA256: E1A8D54E858DD5FE266C7254ADCD6272F6880DB581078A6BE7F6047FC45B477E
- Beta Drive file ID: 1TxQgJyYc1v4kWV-4eB8I1--A0JL5cqgU

### 정정
- 직전 `1.3.4_beta25` 업로드는 잘못된 워크스페이스에서 생성된 실수 업로드이며, 이번 APK는 실제 `projects/armbandbot` 1.3.7 코드베이스 기준으로 재빌드함

## 1.3.7-beta4 구현 완료

### 주요 변화
- 보류 처리 로그가 `처리 내역` 탭에 표시되도록 로그 분류 규칙 수정
  - `보류`가 포함된 활동 로그를 처리 내역(BLOCK category)으로 분류해 빨간색 로그로 표시
- 활동 로그 탭 선택 상태를 봇별로 저장
  - 저장 키: `activity_log_selected_filters`
  - 뒤로 나갔다가 다시 들어와도 마지막 선택 상태 유지
- 보류 중복 건너뜀 시 엉뚱한 차단/삭제 완료 요약 로그가 나오지 않도록 수정
  - `BlockExecutionResult`에 실제 처리 모드 정보를 포함
  - HOLD 처리/중복 HOLD는 악플 차단 카운트에서 제외
- HOLD 처리 시작 디버그 문구가 `차단요청`이 아니라 `보류처리`로 나오도록 정리

### 빌드 정보
- versionCode = 87
- versionName = 1.3.7-beta4
- APK: 완장봇_v1.3.7-beta4.apk
- SHA256: 1DAF42A70566BF22A9A81B666F926202376D9F61DDF0418A9EE452CC0617E380
- Beta Drive file ID: 1CBGSQDmOmkRXLS9oV75pS8FPzF1hqy1Y

## 1.3.7-beta5 구현 완료

### 주요 변화
- 활동 로그 `처리 내역` 분류 범위를 확장
  - 삭제/차단/보류/처리 성공/처리 실패/완료가 포함된 로그를 처리 내역으로 분류
  - `악플 N개 삭제 및 차단 완료`, `악플 N개 차단 완료` 같은 요약 로그도 처리 내역으로 표시
- AI로 인해 실제 삭제/차단/보류 처리된 로그도 AI 탭이 아니라 처리 내역 탭으로 우선 분류
- 기존 저장 로그(JSON line)에 남아 있던 과거 category 값보다 현재 분류 규칙을 우선 적용하도록 변경
  - 업데이트 후 기존 로그도 새 분류 기준으로 다시 보임

### 빌드 정보
- versionCode = 88
- versionName = 1.3.7-beta5
- APK: 완장봇_v1.3.7-beta5.apk
- SHA256: A68A2F75F81D25A24B44D36D9F48E213F461BBC51F52F7113975A6B4F215EB38
- Beta Drive file ID: 1q2WW8rBZrCD6NFqPU5JK4haOppxYACYv

## 1.3.7-beta6 구현 완료

### 주요 변화
- beta5에서 과하게 넓힌 활동 로그 처리 내역 분류 조건을 축소
  - `완료`, `처리 성공`, `처리 실패`, `처리됨` 같은 일반 조건은 제거
  - `삭제` / `차단` / `보류`가 명시된 로그만 처리 내역으로 분류
- AI 처리 로그도 실제 삭제/차단/보류가 명시된 경우에만 처리 내역으로 분류
- 기존 저장 로그는 계속 현재 분류 규칙으로 재분류되므로, beta5에서 잘못 처리 내역으로 보이던 일반 완료 로그는 다시 원래 탭으로 돌아감

### 빌드 정보
- versionCode = 89
- versionName = 1.3.7-beta6
- APK: 완장봇_v1.3.7-beta6.apk
- SHA256: A3DD07CD3C96EF7337A99121A7E325EA409FD0312928A53FC0959ED93B545B8F
- Beta Drive file ID: 1-gHRziAs0sPMDTpejoHOIpPv0kyd_NP6

## 1.3.7 정식 릴리즈 완료

### 주요 변화
- 처리 방식 `보류` 정식 반영
  - 삭제/차단 없이 알림, 활동 로그, 보류 기록, 스냅샷만 남김
  - 동일 글/댓글의 보류 알림·기록 중복 생성 방지
  - DB 대시보드에 주황 톤의 `보류 기록` 탭 추가
- 활동 로그 필터 개선
  - 다중 선택 지원
  - `전체` 선택/해제 연동
  - 봇별 활동 로그 탭 선택 상태 저장
  - 삭제/차단/보류 관련 로그는 `처리 내역` 탭으로 분류
- 처리 결과 표기 개선
  - 알림, 활동 로그, DB 기록에 실제 처리 방식(`삭제`/`차단`/`보류`) 표시
  - 보류 중복 건너뜀 시 차단/삭제 완료 요약이 나오지 않도록 수정

### 릴리즈 정보
- versionCode = 90
- versionName = 1.3.7
- APK: 완장봇_v1.3.7.apk
- SHA256: 27E9BFF40EA21703E93596970F39A5A6A9C58891FC3A7E75CE1E90CACF078C8A
- Release Drive file ID: 1P7Qm-mUDwGQANN47-deo4C32bNIWhc5K
- Release Drive folder ID: 1zyy7Yl8nmAge83JOaFBONm438432rxA3
- Google Docs 매뉴얼/패치노트 및 처음 사용자 가이드에 1.3.7 내용 반영

## 1.3.8-beta1 배포 완료

### 주요 변화
- 처리 실패 로그의 DC 응답 JSON을 사람이 읽을 수 있게 정리
  - `msg`/`message` 값을 파싱해 `\uc2dc...` 형태 대신 실제 한글 메시지로 표시
  - 실패 로그에 적용 정책(`ai_override`, `url_override` 등)을 함께 표시해 AI/URL/키워드 경로를 구분 가능
- 유효하지 않은 댓글 번호 방어 추가
  - 댓글 번호가 비어 있거나 `0`이면 차단/삭제 API 호출을 하지 않고 건너뜀
  - `댓글 번호: 0` 대상이 매 사이클 DC 서버 오류를 반복시키는 문제를 차단
- 반복 실패 재시도 억제 추가
  - 같은 봇/갤러리/게시글/대상/처리모드/정책 조합이 실패하면 10분간 동일 요청을 건너뜀
  - 일시적인 DC 서버 오류나 잘못된 대상 번호가 활동 로그를 계속 도배하지 않도록 완화
- 봇 정지 시 최근 처리 실패 억제 상태도 함께 정리

### 배포 정보
- versionCode = 91
- versionName = 1.3.8-beta1
- APK: 완장봇_v1.3.8-beta1.apk
- SHA256: 76FCF809FFD1569A2F1C6F30923AAA6AA8AE60102455FAF8E5C414AC10682411
- Beta Drive file ID: 1PMCVeTaDfshyWLOUUCEuhcnGnKIo5Kxw

## 1.3.8-beta2 배포 완료

### 주요 변화
- 디시 자체 광고/시스템 댓글인 댓글돌이를 전역 검사 대상에서 제외
  - `nicktype=COMMENT_BOY`, `no=0`, `gallog_icon`의 `cmtboy`, 작성자/시간 정보가 비어 있는 `reply_w=N` 시스템 댓글을 제외
  - 닉네임 `댓글돌이` 단독 조건은 사용하지 않음
- 댓글 API 응답을 받은 직후 시스템 댓글을 필터링해 이후 경로가 정상 댓글만 사용하도록 정리
  - AI 필터 입력
  - URL/금지어/유저/닉네임 등 일반 댓글 필터
  - 보류/삭제/차단 처리 후보
- 스냅샷 저장 댓글 목록에서도 댓글돌이를 제외
  - 전체 스냅샷
  - 댓글 삭제 반영 재저장 스냅샷
  - 댓글 차단 증거 스냅샷 재조회 경로
- 디버그 모드에서는 제외된 시스템 댓글 수와 실제 검사 대상 댓글 수를 표시
- beta1의 안전망 유지
  - 유효하지 않은 댓글 번호 API 호출 방지
  - 실패 응답 한글 표시
  - 동일 실패 대상 10분 재시도 억제

### 배포 정보
- versionCode = 92
- versionName = 1.3.8-beta2
- APK: 완장봇_v1.3.8-beta2.apk
- SHA256: C47FA55DD785ED461076E161F76AA499EC91AC31118223843A58A160A02977C8
- Beta Drive file ID: 19Zcz-dz2qx9vnI45AcRI4Kd66X08iQdd

## 1.3.8-beta3 배포 완료

### 주요 변화
- AI 필터 처리 알림을 실제 처리 방식에 맞춰 표시
  - 차단: `AI 필터 차단 처리됨` / `AI 필터로 게시글 또는 댓글을 차단 처리했습니다.`
  - 삭제: `AI 필터 삭제 처리됨` / `AI 필터로 게시글 또는 댓글을 삭제 처리했습니다.`
  - 보류: `AI 필터 보류 처리됨` / `AI 필터로 게시글 또는 댓글을 보류 처리했습니다.`
- AI 필터로 실제 삭제/차단/보류 처리된 활동 로그가 AI 탭이 아니라 처리 내역 탭으로 분류되도록 로그 카테고리 문구를 처리 방식 포함 형태로 변경
- 기존 댓글돌이 전역 제외, 댓글 번호 0 안전망, 실패 응답 한글 표시, 동일 실패 재시도 억제는 유지

### 배포 정보
- versionCode = 93
- versionName = 1.3.8-beta3
- APK: 완장봇_v1.3.8-beta3.apk
- SHA256: B52D0F617063AA1C34E0C769CC53C394A1956249D7AEAECE6ACF093A686A4566
- Beta Drive file ID: 1eXx9CoFAZULI9gtPgMCOZzV8B8QcwNGR

## 1.3.8 정식 릴리즈 완료

### 주요 변화
- 디시 자체 광고/시스템 댓글인 댓글돌이를 전역 제외
  - AI, URL, 금지어, 유저, 닉네임 등 댓글 검사 대상에서 제외
  - 삭제/차단/보류 처리 후보에서 제외
  - 전체 스냅샷과 댓글 처리 스냅샷에서도 제외
  - 판정 기준은 닉네임이 아니라 `COMMENT_BOY`, `no=0`, `cmtboy` 등 시스템 메타데이터
- AI 필터 처리 결과 표시 개선
  - AI 알림 문구가 실제 처리 방식(삭제/차단/보류)에 맞게 표시
  - AI로 실제 처리된 활동 로그는 처리 내역 탭에서 확인 가능
- 처리 실패 안정성 개선
  - 유효하지 않은 댓글 번호는 삭제/차단 API 호출 전에 차단
  - 실패 응답 JSON은 한글 메시지 중심으로 로그 표시
  - 같은 대상의 반복 실패는 일정 시간 재시도 억제
- 매뉴얼/패치노트/처음 사용 가이드에 1.3.8 내용 반영

### 릴리즈 정보
- versionCode = 94
- versionName = 1.3.8
- APK: 완장봇_v1.3.8.apk
- SHA256: 14B5197D527661866115FC92F10F54E1726F4F0DC125DBE936E08C293AE22567
- Release Drive file ID: 1Ugv0cdaWpdLzNJQ5x7E-dJ0Fe0tbL806
- Release Drive folder ID: 1zyy7Yl8nmAge83JOaFBONm438432rxA3





## 1.4.0-beta17 배포 완료

### 주요 변화
- AI 필터 compact 응답을 2+3 방식으로 변경
  - 게시글: `P|POST_ID|DECISION|REASON|EVIDENCE`
  - 댓글: `C|COMMENT_KEY|DECISION|REASON|EVIDENCE`
  - 댓글은 `POST_ID`/`COMMENT_ID`를 분리 출력하지 않고 입력의 `comment_key`(`POST_ID:COMMENT_ID`)를 그대로 복사하도록 변경
- AI 입력 댓글 JSON에 `comment_key`를 추가해 모델의 댓글 식별자 혼동을 줄임
- 파서는 beta17 5필드 형식을 우선 지원하고, 기존 beta16 6필드 형식도 임시 호환 유지
- 차단 근거 검증을 보강해 근거 문자열이 현재 게시글/댓글 원문에 실제 포함될 때만 차단/보류 판단을 인정

### 빌드 정보
- versionCode = 111
- versionName = 1.4.0-beta17
- APK: 완장봇_v1.4.0-beta17.apk
- SHA256: FA1955E3CE9815DF838804DB5C3DE8D1078B869682E837B501AE4A6F8F869B5C
- Beta Drive file ID: 1oLsUokcSr-dCL2fMJMmzEOrIURlZuMuH


## 1.4.0-beta18 배포 완료

### 주요 변화
- AI compact 응답 포맷 시스템 프롬프트를 강화
  - 모든 출력 줄은 `|` 기준 정확히 5칸이어야 한다고 명시
  - 허용/보류(`0`/`1`)도 `REASON`과 `EVIDENCE` 칸을 반드시 출력하도록 명시
  - `P|123123|0|-`, `C|123123:126|0|-` 같은 4칸 출력 금지 예시 추가
  - 최종 제출 전 각 줄의 `|` 문자가 정확히 4개인지 확인하라는 지시 추가
- LM Studio/local model이 REASON을 누락한 4칸 응답을 반환해도 배치 전체가 실패하지 않도록 4필드 보정 파서 추가
  - 보정된 항목의 reason은 `형식보정`으로 기록
  - 기존 beta17 5필드 형식과 beta16 6필드 임시 호환은 유지

### 빌드 정보
- versionCode = 112
- versionName = 1.4.0-beta18
- APK: 완장봇_v1.4.0-beta18.apk
- SHA256: 26872E80CA8A6C93B38A4EBE17BBD4F8D08113003F70228397955205A86C9553
- Beta Drive file ID: 1rb1R9ks0yRZ-RYj6QqGxZ5GGKnec6FLN


## 1.4.0-beta19 배포 완료

### 주요 변화
- AI 필터 기본 응답 포맷을 compact line에서 JSON structured 방식으로 변경
  - 기본 형식: `{ "results": [{ "type": "P|C", "key": "POST_ID 또는 POST_ID:COMMENT_ID", "decision": 0|1|2, "reason": "짧은 이유", "evidence": "근거 또는 -" }] }`
  - 게시글은 `type=P`, `key=post_no`
  - 댓글은 `type=C`, `key=comment_key(POST_ID:COMMENT_ID)`
- LM Studio provider 요청에는 OpenAI-compatible `response_format=json_schema`를 함께 전송하도록 추가
  - LM Studio Structured Output 설정과 같은 schema 구조를 사용
  - `type`, `key`, `decision`, `reason`, `evidence` 필수 / additionalProperties=false / decision은 숫자 enum 0,1,2
- Gemini direct 요청에는 `responseMimeType=application/json` 추가
- 파서는 JSON structured 응답을 1순위로 처리하고, 기존 legacy JSON 및 compact line 응답은 fallback으로 유지
- JSON 응답에서도 차단 근거는 현재 게시글/댓글 원문에 실제 포함될 때만 인정

### 빌드 정보
- versionCode = 113
- versionName = 1.4.0-beta19
- APK: 완장봇_v1.4.0-beta19.apk
- SHA256: 48957F566E6AD4BDCD002D77DE904C32CAB1396AB2F865D60C713DD055C43460
- Beta Drive file ID: 12PJRHPv9uLKx0DxUe2YJp1s3Y4FsZ4gg


## 1.4.0-beta20 배포 완료

### 주요 변화
- AI 필터 시스템 프롬프트를 봇별 설정에서 직접 수정할 수 있도록 추가
  - 새 봇/미설정 봇은 beta19의 기본 JSON structured 시스템 프롬프트를 자동 사용
  - AI 설정 화면에 `시스템 프롬프트` 입력란과 `기본값 복원` 버튼 추가
  - 저장 키: `ai_filter_system_prompt`
- AI 캐시 키에 시스템 프롬프트를 포함해 프롬프트 변경 후 이전 캐시가 재사용되지 않도록 보강
- 기존 사용자 프롬프트는 그대로 별도 유지
  - 시스템 프롬프트: 출력 형식/판단 방식/안전장치
  - 사용자 프롬프트: 실제 차단 정책

### 빌드 정보
- versionCode = 114
- versionName = 1.4.0-beta20
- APK: 완장봇_v1.4.0-beta20.apk
- SHA256: CB5924A386E296FE8A0FBF8851DF4E42E8D75345AD0CCC6A55AC6A4775E15130
- Beta Drive file ID: 13lsbcb-b6Cd_smvROGSQOAlE0bg_6Bbr

## 1.4.0-beta21 작업

### 주요 변화
- 디시 댓글 API에 남는 삭제 흔적 댓글을 검사 대상에서 제외했습니다.
  - `del_yn=Y` 또는 `is_delete != 0`인 댓글은 tombstone으로 판정합니다.
  - 작성자/운영진 삭제 흔적과 게시물 작성자 삭제 흔적을 모두 제외합니다.
- 삭제된 댓글 하나만 개별 스킵하고, 같은 글의 나머지 정상 댓글/답글 검사는 계속 진행되도록 중앙 댓글 필터에서 처리했습니다.
- 삭제 흔적 댓글은 ID/IP 블랙리스트, 닉네임 블랙리스트, 금지어/URL/스팸코드/AI 입력, 삭제·차단 후보, 스냅샷 댓글 목록에서 제외됩니다.
- 디버그 모드에서 시스템 댓글 제외 수와 삭제 흔적 댓글 제외 수를 분리해 확인할 수 있게 했습니다.

### 검증
- 예시 댓글 구조 기준 필터 검증: 삭제 흔적 2개와 시스템 댓글 1개만 제외, 정상 답글 2개 유지 확인.
- `./gradlew.bat assembleRelease` 성공.

### 빌드 정보
- versionCode = 115
- versionName = 1.4.0-beta21
- APK: `완장봇_v1.4.0-beta21.apk`
- SHA256: `F7EF06131618C8397CA95CB01345F55A9E0F9C8C36D6938AD0176DD9F99F1990`
- Google Drive file ID: `1J-VOTeTJIwv16eTxO5N6BnR8kvtLKtwL`


## 1.4.0 정식 릴리즈

### 주요 변화
- AI 필터에 Gemini direct와 LM Studio 로컬 LLM 지원을 포함했습니다.
- OpenAI 호환 endpoint 입력, AI 응답 파싱, evidence 검증, 캐시/배치 처리를 안정화했습니다.
- REVIEW/BLOCK 처리 분리와 AI별 처리 설정을 정리했습니다.
- 댓글돌이/시스템 댓글과 삭제된 댓글 흔적을 검사 대상에서 제외해 오탐과 반복 처리를 줄였습니다.
- 초심자 가이드, 상세 매뉴얼, 패치노트를 1.4.0 기준으로 갱신했습니다.

### 빌드 정보
- versionCode = 116
- versionName = 1.4.0
- APK: `완장봇_v1.4.0.apk`
- SHA256: `FC0168401B5ED5A9D5E55056A1FB6839A16872A9FD7A5E90A4C1BC0D09B723CB`
- Google Drive file ID: `1KHzEqaaTGcXsskG0rmLQ_t4ZPAIdbjR_`
