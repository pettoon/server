# PETTOON 백엔드 API 목록 (화면별)

화면 디자인과 DB 테이블을 대조해서, 백엔드가 제공해야 하는 API를 화면 단위로 정리한 문서입니다.
2026-10-22에 팀 답변(5장)을 반영해서 갱신했습니다. 공통코드 조회 API(L-1)는 2026-10-23에 추가했습니다 (`docs/공통코드_정리.md`). 2026-10-23에 개발 DB를 다시 조회해서 테이블 변경 반영 상태(4장 맨 위 표)와 API 상태를 갱신했습니다. 2026-10-27에는 최종 UI(Figma 페이지 `1P_Final Version`)를 기준으로 홈·캘린더(C), 만화 생성(D), 만화 수정(E), 상세(F), 마이페이지(J), 설정(K)을 갱신하고 알림(M)을 추가했습니다. 최종 UI에 화면이 없는 영역(G, H, I)과 글자를 읽지 못한 영역(A, B)은 Draft 기준 그대로입니다. 같은 날 개발 DB를 다시 조회해서 3장 테이블 사용 현황과 4장 DB 반영 현황을 갱신했습니다. 2장 API의 `상태` 표기(`보완`, `DB 반영됨`)는 아직 2026-10-23 기준입니다. 2026-10-28에는 약관 처리 방식을 확정해서 A-5를 폐기하고 A-7(`POST /auth/signup`)을 추가했으며 K-3을 폐기했습니다(A장 "약관 처리 방식" 참고).

## 0. 작성 기준

| 항목 | 내용 |
|---|---|
| 디자인 | Figma `[스위프] 앱 7기 3팀_디자인팀` → 페이지 **`1P_Final Version (최종 UI)`** (노드 `0:1`). 2026-10-27 갱신 기준. 이전 판은 `3P_Draft (작업 공간)`의 **Hi-Fi 와이어프레임 2차 (10/21)** (노드 `465:7318`)이며, 아래 표에서 `Draft`라고 적은 노드 번호와 A·B·G·H·I 영역은 아직 이 Draft 기준 |
| 읽은 범위 | Draft: 화면(모바일 프레임) 68개의 이름·위치·화면 문구, 화면 밖 디자이너 메모 27개. 최종 UI: 홈 2종과 월별 캘린더 1종은 Figma에서 직접 확인했고, 나머지(알림, 리스트, 만화 생성, 만화 수정, 상세, 마이페이지·설정)는 팀에서 받은 스크린샷으로 읽음. Figma MCP 호출 한도 때문에 전체를 직접 읽지 못했고, 글자가 작아 읽지 못한 문구와 Figma 코멘트(`예빈`)는 5장 "최종 UI 확인 사항"에 따로 적음. 디자인 파일은 수정하지 않음 |
| DB | 개발서버 RDS `pettoon` 의 `public` 테이블 14개 (users, pets, webtoon_generations, webtoons, albums, stories, story_likes, story_comments + album_webtoons, common_code_groups, common_codes, follows, photos, story_comment_likes). 2026-10-27 조회 기준 공통코드(그룹 7, 코드 33)를 빼고 모두 0건임(`album_webtoons`도 012 적용 후 0건 확인). 반영 상태는 4장 맨 위 표 |
| 코드 | `develop_ldh` 의 JPA 엔티티, `BaseResponse`, `CustomErrorCode` |
| 조회일 | 화면·테이블 최초 조회 2026-10-22, DB 구조 재조회 2026-10-23·2026-10-27, 최종 UI 반영 2026-10-27 |
| 답변 반영 | 2026-10-22 (5장) |

**상태 표기**

| 표기 | 뜻 |
|---|---|
| 가능 | 지금 테이블로 구현할 수 있음 |
| 보완 | 디자인·정책을 만족하려면 테이블 변경이 필요하고 아직 개발 DB에 반영되지 않음 (4장 참고) |
| DB 반영됨 | 필요한 테이블 변경이 2026-10-23 개발 DB에 반영된 것을 확인함. 단, 엔티티는 4장 맨 위 표의 주의 참고. (2장의 이 표기는 2026-10-23 기준이고, 최신 반영 상태는 2026-10-27 기준인 4장 표를 따름) |
| 추정 | 화면에 메뉴나 버튼만 있고 상세 화면이 없어서, 일반적인 동작을 가정한 API |
| 보류 | 추후 개발·결정으로 이번 범위에서 제외 |

> 화면 문구와 위치는 Figma에서 읽은 그대로이고, API 경로·요청·응답은 제안입니다.

---

## 1. 공통 규칙 (제안)

| 항목 | 내용 |
|---|---|
| 기본 경로 | `/api/v1` |
| 인증 | 카카오 로그인 후 서버가 발급한 JWT. `Authorization: Bearer <accessToken>` |
| 비회원 | 게스트 토큰은 발급하지 않음. 토큰 없이 호출할 수 있는 API는 `GET /stories/feed`(전체 공개 스토리만)뿐이고, 나머지는 `401`(`AUTH_REQUIRED`)로 응답해서 앱이 로그인을 유도. 홈의 샘플 이미지는 앱 내 정적 리소스로 가정 |
| 응답 형식 | 기존 `BaseResponse` 유지: `success`, `code`, `message`, `data` |
| 에러 코드 | 기존 `CustomErrorCode` 규칙(1xxx 공통)을 이어서 도메인별 대역을 나눔. 인증 2xxx, 사용자·반려동물 3xxx, 웹툰 4xxx, 앨범 5xxx, 스토리 6xxx, 팔로우 7xxx |
| 목록 | 커서 방식 `cursor`, `size` (피드, 갤러리). 캘린더는 기간 조회 |
| 날짜·시간 | 날짜는 `yyyy-MM-dd`, 시각은 ISO 8601. 기준 시간대는 한국 시간 |
| 기록 날짜 | 만화의 기록 날짜는 **만들기를 시작한 날**(서버 기준, 한국 시간). 오늘 날짜만 만들 수 있고 과거·미래 날짜는 지정할 수 없음. 저장(D-4) 때 날짜를 바꾸지 않음. 최종 UI에는 `오늘의 만화`·`오늘의 하루` 같은 문구와 과거 날짜를 골랐을 때의 빈 화면이 없어서, 이 규칙의 근거는 팀 답변(5장 9번)임 |
| 생성 한도 | 계정당 **하루 2회, 월 20회**. 생성·컷 수정(컷 재생성)을 합산하며, 초과 시 `429`(하루 한도와 월 한도는 에러 코드로 구분). **이미지 생성 API를 실제로 호출한 건**만 센다(호출 전에 검증이나 중단으로 끝난 건은 제외). 초기화는 하루 한도는 매일 한국 시간 00:00, 월 한도는 매월 1일 00:00 |
| 호출 제한 | 이미지 생성 전 단계(판별 포함)에서 사용자당 단시간(1분에 10회)을 넘으면 `429`(`RATE_LIMITED`). 하루·월 한도 초과와 에러 코드를 구분. 서비스 전체 월 예산 1만원을 넘으면 `503`. 상세는 [이미지_생성_파이프라인.md](이미지_생성_파이프라인.md) |
| 이미지 | S3 presigned URL로 앱이 직접 업로드하고, 서버에는 업로드한 파일 정보만 전달. 구성은 `docs/S3_이미지_업로드_가이드.md` 참고 |
| 비동기 작업 | 만화 생성은 요청 후 `generationId`를 받고 앱이 상태를 폴링 |
| 이미지 생성 방식 | 앱이 사진 3장을 올리면 서버가 **세로로 하나로 합쳐** AI를 **한 번** 호출. 결과(3컷 만화 1장)는 서버가 **만화 컷 프레임 기준**으로 잘라 3장으로 앱에 전달. 목록·썸네일에는 **3컷 합성 이미지**를 쓰고, 컷을 수정하면 서버가 합성 이미지를 다시 만듦. 처리 절차는 [이미지_생성_파이프라인.md](이미지_생성_파이프라인.md) 참고 |

**열거값 (제안)**

| 대상 | 값 | 근거 |
|---|---|---|
| `pets.gender` | `MALE`, `FEMALE` | 성별 선택 (여자/남자) |
| `pets.species` | `DOG`, `CAT`, `OTHER` | 종류 선택 (강아지/고양이/해당 없음, 수정 화면은 기타) |
| `webtoon_generations.style` | `ANTHROPOMORPHIC`(행동 의인화), `LINE_ART`(라인아트), `FLAT_COLOR`(플랫 컬러) | 그림체 선택 화면 |
| `webtoon_generations.status` | `PENDING`, `RUNNING`, `SUCCEEDED`, `FAILED`, `CANCELED` | 생성 중, 생성 중단 화면 |
| `webtoon_generations.kind` (DB 반영됨) | `CREATE`, `REVISION` (DB 제약에는 `REGENERATE`도 있으나 전체 재생성을 없애서 사용하지 않음) | 생성, 컷 수정 |
| `stories.visibility` | `PUBLIC`(전체 공개), `FRIENDS`(친구 공개) | 공개 범위 선택 |
| 태그 | 최고, 슬픔, 화남, 잘못함, 기쁨, 행복 (6개, 여러 개 선택 가능). `행복`과 `행복함`은 같은 태그이고 표시 문구는 디자인에서 통일 필요. 상세의 `#산책` `#한강`은 예시 문구라 제외. **최종 UI의 일기 작성(W-04)에는 태그 선택 화면이 없고**, 홈·캘린더·상세에는 해시태그가 표시만 됨(샘플 `#세글자`, `#산책 #한강 #행복`). 해시태그를 어디서 만드는지는 확인 필요(5장 최종 UI 확인 사항 1번) | 홈, 캘린더, 상세 (Draft는 일기 저장의 선택 화면) |

위 값 중 성별, 종류, 그림체, 공개 범위, 태그는 **공통코드**(`docs/공통코드_정리.md`)로 관리하고, 품종(`pets.breed`)도 공통코드입니다. 생성 상태(`status`)와 생성 유형(`kind`)은 서버 열거형입니다. 서버가 받은 값을 공통코드와 비교하는 것은 태그이고, 그림체(`style`)는 서버가 검증하지 않습니다(2026-10-23 결정).

---

## 2. 화면별 API

### A. 시작 · 로그인 · 약관

> 최종 UI(`1P_Final Version`)의 `로그인 및 온보딩` 영역도 스플래시, 온보딩 4장, 로그인, 약관 동의 2장, 반려동물 정보 입력(시트 포함 13개 프레임)으로 구성이 같아 보이지만, 받은 스크린샷의 글자가 작아 문구를 읽지 못했습니다. A·B장의 Figma 노드와 동작은 Draft 기준이고, 최종 문구와 달라진 점은 확인이 필요합니다.

| 화면 (Figma 노드) | 동작 |
|---|---|
| 스플래시 (`465:8074`) | 앱 시작. 토큰이 있으면 내 정보로 다음 화면 결정 |
| 온보딩 4장 (`465:8094`, `8136`, `8178`, `8217`) | 건너뛰기, 다음. **서버 API 없음** (정적 화면) |
| 로그인 (`465:8258`) | 카카오로 계속하기, 비회원 둘러보기 |
| 약관 동의 (`465:8306`, `465:8371`) | 모두 동의, 만 14세 이상(필수), 서비스 이용약관(필수), 개인정보 수집·이용(필수). 선택 동의 항목은 없음 |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| A-1 | `POST /auth/kakao` | 카카오로 계속하기 | `kakaoAccessToken` | `accessToken`, `refreshToken`, `user`(id, nickname), `isNewUser`, `termsAgreed`, `hasPet` | users | 가능. **카카오 닉네임을 그대로 사용**(확정). 가입 시 카카오에서 받은 닉네임으로 users 생성, 50자를 넘으면 잘라서 저장. 카카오 개발자 설정에서 닉네임 동의항목을 필수로 해 두어야 함 |
| A-2 | `POST /auth/refresh` | 토큰 갱신 | `refreshToken` | 새 토큰 | 없음 | 보완. 리프레시 토큰 저장 방식 결정 필요 |
| A-3 | `POST /auth/logout` | 로그아웃 | - | - | 없음 | 보류. 계정 관리는 추후 결정 |
| A-4 | `GET /users/me` | 앱 시작 분기, 홈 인사말(`안녕하세요, 코코님`) | - | `id`, `nickname`, `termsAgreed`, `hasPet`, `petName?` | users, pets(존재 여부) | 가능. 최종 UI 홈의 인사말 `코코님`은 마이페이지의 반려동물 이름(`코코`)과 같아서 **반려동물 이름으로 보임**(확인 필요). 알림 설정은 K-1로 분리 |
| A-5 | `POST /users/me/terms-agreement` | 약관 동의 후 다음 | - | - | - | **폐기 (2026-10-28)**. 신규 회원은 가입 전이라 토큰이 없어서 `/users/me/*`를 호출할 수 없음. 약관 동의는 가입 요청에 포함(A-7) |
| A-4 | `GET /users/me` | 앱 시작 분기, 홈 인사말(`안녕하세요, 코코님`) | - | `id`, `nickname`, `termsAgreed`, `hasPet` | users, pets(존재 여부) | 가능. 홈 인사말의 이름은 카카오에서 가져온 사용자 닉네임임(2026-10-27 답변. 최종 UI의 `코코`는 샘플 이름). 알림 설정은 K-1로 분리 |
| A-5 | `POST /users/me/terms-agreement` | 약관 동의 후 다음 | `ageOver14`, `serviceTerms`, `privacyPolicy` (모두 true) | `termsAgreedAt`, `privacyAgreedAt` | users | 보완. 만 14세 확인을 저장할 컬럼 없음 |
| A-6 | `PATCH /users/me/nickname` | 닉네임 수정 | `nickname`(최대 50자) | `nickname` | users | 보류. 카카오 닉네임을 쓰기로 해서 이름 입력 폼이 필요 없고, 닉네임을 바꾸는 화면도 디자인에 없음 |
| A-7 | `POST /auth/signup` | 약관 동의 후 회원가입 (A-5 대체) | 카카오 `accessToken`, `ageAgreed`, `termsAgreed`, `privacyAgreed` (모두 true) | `accessToken`, `refreshToken` | users | **구현됨** (develop, #13). A-1 응답이 신규 회원(코드의 `registered=false`)이면 약관 화면을 거쳐 이 API를 호출. 동의 3종이 모두 true일 때만 가입시키고 아니면 `400`(`REQUIRED_AGREEMENT_MISSING`, 2009). 이미 가입한 카카오 계정이면 `409`(`ALREADY_REGISTERED_USER`, 2010). 토큰 없이 호출하도록 `permitAll`에 `/api/auth/signup` 등록됨 |

**비회원 둘러보기 (확정)**: 홈 등에 샘플 이미지를 보여 주고, `만화 생성하기`를 누르면 로그인을 유도합니다. 스토리 피드만 비회원에게 공개하고, 글쓰기·생성 같은 쓰기 동작은 로그인을 유도합니다.

**닉네임 (확정)**: 카카오 닉네임을 그대로 사용합니다. 별도의 이름 입력 폼은 만들지 않고, 닉네임 중복은 허용합니다.

**약관 처리 방식 (확정, 2026-10-28)**

| 항목 | 내용 |
|---|---|
| 동의 항목 | 만 14세 이상, 서비스 이용약관, 개인정보 수집·이용. **3종 모두 필수이고 선택 동의는 없음**. 광고성 푸시를 보내지 않고 위치정보와 제3자 제공이 없어서 마케팅·위치·제3자 제공 동의는 두지 않음. 광고성 푸시를 보내기로 하면 그때 선택 동의를 추가 |
| 항목 이름 | 동의 항목은 `개인정보 수집·이용`으로 통일. 코드의 필드명 `privacyAgreed`는 그대로 두고, Swagger 설명(`개인정보 처리방침 동의 여부`)만 맞춰 고치면 됨 |
| 본문 제공 | **웹 URL + 앱 뷰어**(Custom Tabs 또는 WebView). 서버에 약관 본문 저장소나 조회 API를 두지 않음(K-3 폐기, 공통코드 `TERMS_TYPE` 만들지 않음). 뷰어 방식은 `약관 및 정책`(`921:5424`) 디자인 확정 후 정함 |
| 게시 문서 | 2종: 서비스 이용약관, 개인정보 처리방침(수집·이용 내용 포함). 만 14세 이상은 본문이 필요 없음 |
| 앱 | 동의 화면의 `보기`와 마이페이지 `약관 및 정책`이 같은 뷰어와 같은 URL 상수를 사용. 카카오 `accessToken`은 동의 화면까지 메모리에 보관했다가 A-7에 전달 |
| 서버 | 동의 3종 검증과 동의 시각 저장(A-7)만 담당 |
| 보류 | 약관 버전·재동의·철회 이력. 개정 때 재동의가 필요해지면 `terms_version` 컬럼을 추가. URL 방식은 동의 시점의 본문이 서버에 남지 않으므로 본문에 시행일을 적고 개정 이력은 별도 보관 |

**약관 관련 확인이 필요한 것 (기획·법무)**
- 사용자 사진이 OpenAI API(동물 판별, 이미지 생성)로 전송되고 S3에 저장됨(`이미지_생성_파이프라인.md`). 개인정보 처리방침에 수탁자·목적·이전 국가를 적어야 하고, 해외 사업자라서 **국외 이전에 별도 동의가 필요한지** 확인이 필요함. 필요하면 필수 동의 항목이 하나 늘어남
- 개인정보 처리방침에 보유기간·파기를 적어야 하는데 회원 탈퇴(K-2)가 보류라서 탈퇴·삭제 정책이 먼저 정해져야 함
- 이용약관에 스토리·댓글의 금지 콘텐츠와 신고·삭제 기준, AI 생성물의 한도·권리·책임을 포함. 스토어 정책이 신고·차단 기능을 요구하는지 확인
- 만 14세 확인을 체크 자기선언으로 충분하다고 볼지 확인

### B. 반려동물 등록 (온보딩 이어서)

> 이 장의 Figma 노드와 문구는 Draft 기준입니다. (A장 안내 참고) 반려동물 정보 수정 화면(B-5)은 최종 UI를 확인했습니다.

| 화면 (Figma 노드) | 입력 |
|---|---|
| 기본 정보 (`465:8439`, `8483`) | 이름, 성별 (필수) |
| 나이·생일 (`465:8527`, `8582`) | 생년월일 (건너뛰기 가능) |
| 세부 정보 (`465:8637`) | 종류(강아지/고양이/해당 없음), 품종(선택). 건너뛰기 가능 |
| 품종 선택 시트 (`465:8694`, `8779`, `8868`, `8892`) | 말티즈, 푸들, 포메라니안, 비숑 프리제, 시츄, 믹스, 기타 / 코리안 숏헤어, 러시안 블루, 페르시안, 스코티시 폴드, 샴, 믹스, 기타 |
| 프로필 이미지 (`465:8919`, `8959`) | 사진 등록 (건너뛰기 가능) |
| 완료 (`465:8997`, `9028`) | `프로필을 완성했어요!` → 시작하기 |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| B-1 | `GET /pets/options` | 종류·품종 선택 목록 | `species`(선택) | `species[]`, `breeds[]` | 없음(서버 상수) 또는 common_codes | 보완. 품종 목록을 서버 상수로 정의하거나, 공통코드(`PET_SPECIES`, `PET_BREED_DOG`, `PET_BREED_CAT`)로 관리하고 L-1로 대체 |
| B-2 | `POST /files/presigned-url` | 프로필·만화 원본·스토리 원본 이미지 업로드 | `purpose`, `contentType`, `fileSize` | `uploadUrl`, `fileKey`, `expiresIn` | 없음(S3) | **구현됨(2026-10-28)**: `POST /api/files/presigned-url`. `purpose`는 `PET_PROFILE`, `WEBTOON_SOURCE`, `STORY_ORIGINAL`. `contentType`은 jpeg, png, webp만 허용(그 외 `400`, 코드 1004). 크기는 설정값 이하(기본 10MB 임시값, 초과 시 `400`, 코드 1005). 주소 유효 5분이고 서명에 Content-Type과 크기가 포함됨. `fileKey`를 받는 다른 API는 `FileService.requireOwnedKey`로 내 폴더·같은 용도인지 확인(아니면 `400`, 코드 1006). `local` 프로파일은 PUT 가능한 주소가 아니라 파일 위치를 돌려주므로 업로드 흐름은 개발서버에서 확인. 버킷과 EC2 IAM 역할은 AWS에서 확인 필요(가이드 9장) |
| B-3 | `POST /pets` | 반려동물 등록 (마지막 단계에서 한 번에) | `name`, `gender`, `birthDate?`, `species?`, `breed?`, `profileImageUrl?` | `pet` | pets | 보완. **사용자당 1마리**라 이미 있으면 `409`. `species`는 NOT NULL이라 건너뛰기 시 서버 기본값(`OTHER`) 필요 |
| B-4 | `GET /pets/me` | 내 반려동물 조회 | - | `pet` 또는 `null` | pets | 가능 |
| B-5 | `PATCH /pets/me` | 반려동물 정보 수정 (최종 UI `921:5290`, `921:5489`, `921:5342`. J장 참고) | `name`, `gender`, `birthDate`, `species`, `breed`, `profileImageUrl` | `pet` | pets | 가능 |

### C. 홈

| 화면 (Figma 노드) | 내용 |
|---|---|
| 홈 (`876:5152`) | 인사말(`안녕하세요, 코코님`), 상단 알림(종)·월별 캘린더 아이콘, 주간 캘린더, 선택한 날짜에 만화가 없으면 `생성된 만화가 없어요` / `AI 만화를 통해 추억을 기록하세요`와 `만화 생성하기` 버튼. `만화 생성하기`는 **오늘 날짜**를 선택했을 때만 표시(과거·미래 날짜는 숨김. 이 경우의 화면은 디자인에 없어서 임시 가정으로 진행, 2026-10-27 답변) |
| 홈 만화 있음 (`876:5100`) | 선택한 날짜의 만화(3컷 카드)와 그 아래 해시태그 chips, 날짜(`26.10.15`). **일기 문구는 홈에 표시하지 않음** (Draft는 표시) |
| 월별 캘린더 (`876:4859`, `876:4983`) | 연·월 이동(다음 달은 비활성), 날짜를 고르면 그 날짜의 만화(3컷, 일기 문구, 해시태그, 날짜) 또는 빈 상태와 `만화 생성하기`. 오른쪽 위 목록 아이콘으로 리스트 보기 |
| 캘린더 리스트 (`876:5258`) | `만화` 화면: `전체 만화 24개`, `이번 달 6개`, 월 이동, 그 달의 만화 목록(썸네일, 일기 문구 2줄, 해시태그, 날짜) |
| 하단 탭 | 홈, 갤러리, **만화 생성(가운데 버튼)**, 커뮤니티, 마이페이지 (Draft는 4개 탭). 가운데 버튼은 날짜 선택 없이 오늘 만화를 만드는 진입점으로 보임(확인 필요) |
| 알림 (`876:5390`) | 홈 상단 알림(종) 아이콘으로 이동하는 `알림 센터`. M장 참고 |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| C-1 | `GET /webtoons/calendar` | 주간·월간 캘린더, 리스트 보기 | `from`, `to` | `days[]`: `date`, `webtoonId`, `thumbnailUrl`(3컷 합성), `content`(리스트용 일기 문구), `tags`(해시태그), `monthCount`(이번 달 만화 수), `totalCount`(전체 만화 수) | webtoons | DB 반영됨. 태그는 `webtoons.hashtags`에 저장(응답 필드명은 `tags`). 최종 UI의 리스트 보기(`전체 만화 24개`, `이번 달 6개`)를 위해 `content`, `monthCount`, `totalCount`를 추가(DB 변경 없음). **구현됨(2026-10-28)**: `GET /api/webtoons/calendar?from&to`, 양끝 포함 최대 62일(넘거나 to가 앞서면 `400`), `days[]`는 만화가 있는 날만 날짜순, `monthCount`는 `from`이 속한 달, 이미지는 fileKey를 임시 주소로 바꿔 내려줌 |
| C-2 | `GET /webtoons/by-date` | 선택한 날짜의 만화 | `date` | `webtoon`(id, imageUrl, content, tags, recordDate) 또는 `null` | webtoons | DB 반영됨. 태그. 홈은 `content`를 표시하지 않고 월별 캘린더는 표시함. **구현됨(2026-10-28)**: `GET /api/webtoons/by-date?date=yyyy-MM-dd`, 없으면 `webtoon`이 null, 날짜 형식이 틀리면 `400` |

비회원 홈은 샘플 이미지를 보여 주므로 위 API를 호출하지 않습니다.

### D. 만화 만들기

| 화면 (Figma 노드) | 동작 |
|---|---|
| W-01 사진·상황 입력 (`876:5197`, `876:5214`, `876:5435`, `876:5241`) | `만화 생성` 화면. 사진 업로드 3칸 → `사진 촬영` / `갤러리 선택` 시트 → **사진 자르기 및 업로드**(프레임 안에 배치, `완료`) → 3장이 차면 `다음`. 상황 설명(`반려동물이 무엇을 하고 있나요?`) 0/100. 사진이 없으면 `사진을 첨부해주세요`(비활성) |
| W-02 그림체 선택 (`876:5454`. 최종 UI에서는 이름이 `W-01_만화생성`) | 그림체 카드 3개 중 1개 선택, `생성하기`. 카드의 이름 문구는 스크린샷에서 읽지 못함 |
| 생성 중 (`876:4820`. 수정 흐름은 `808:8259`) | `만화를 그리고 있어요`, 약 30초, 단계 문구(`반려동물 얼굴이 분석되었어요` → `이미지를 생성하고 있어요` → `거의 다 됐어요`), 생성 중단 링크. **처음 생성과 수정이 같은 화면**(최종 UI에서 처음 생성용 화면이 생김) |
| W-03 만화 결과 확인 (`876:5347`) | 3컷 결과, `수정`(수정 흐름으로 이동), `다음`(W-04로 이동). Draft의 `만화 확정` 버튼과 `한 번 더 수정할 수 있어요` 말풍선은 최종 UI 스크린샷에서 확인되지 않음 |
| W-04 일기 작성 (`876:5377`) | 3컷 미리보기, 텍스트 입력 0/100(라벨이 W-01과 같은 `반려동물이 무엇을 하고 있나요?`). **W-01(`876:5241`)에서 입력한 상황 설명이 그대로 채워져 나옴**(2026-10-27 답변). `저장`. **태그 선택 없음**(Draft는 있었음). 같은 날 만화가 있을 때의 팝업(`기존 만화를 삭제하고 새 만화를 저장하시겠습니까?`)은 최종 UI에서 확인하지 못해 Draft(`466:2162`) 기준. 연결된 스토리가 있으면 이 알럿에 `스토리도 함께 삭제돼요` 안내를 추가(2026-10-27 결정. 디자인 반영 필요) |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| D-1 | `POST /webtoon-generations` | 스타일로 생성하기 | `prompt`(최대 100자), `style`, `sourceImageKeys[]`(3장. B-2의 `WEBTOON_SOURCE` `fileKey`. 이전 이름 `sourceImageUrls`는 URL이 아니라 키라서 바꿈) | `generationId`, `status`(`PROCESSING`), `remainingToday`, `remainingThisMonth` | webtoon_generations, pets | DB 반영됨(`kind`, `record_date`, `ai_requested_at`). 동물 사진이 아니면 `422`(예: `NOT_ANIMAL_PHOTO`, 문제 컷 `invalidCuts[]`)로 응답하고 생성 건·한도 차감 없음. 하루 2회·월 20회 한도는 이미지 생성 AI 호출 시점에 차감(초과 시 `429`). 사용자당 단시간(1분에 10회) 호출 제한을 넘으면 `429`(`RATE_LIMITED`, 한도 초과와 에러 코드 구분). 서비스 전체 월 예산(1만원)을 넘으면 `503`(예: `SERVICE_BUDGET_EXCEEDED`). 반려동물은 사용자의 1마리를 서버가 자동 사용. 기록 날짜는 호출 시점의 오늘(한국 시간)을 `record_date`에 저장하고, 클라이언트는 날짜를 보내지 않음. `style`은 서버가 값을 검증하지 않음(결정). 최종 UI는 `사진 자르기 및 업로드` 화면에서 앱이 사진을 자른 뒤 올리므로, 서버는 자른 3장의 업로드 정보를 받음(자르기 비율은 확인 필요). **구현됨(2026-10-28, 실제 OpenAI 호출은 미시험)**: `POST /api/webtoon-generations`. 동기 구간(키 확인, 반려동물, 호출 제한, 예산, 사진 합치기, 판별, 한도 확인과 생성 건 저장)에서 `PROCESSING`을 돌려주고, 이미지 생성·3컷 자르기·S3 저장은 뒤에서 처리(스레드 2개, 대기 10건). 오류 코드: 422 `NOT_ANIMAL_PHOTO` 4002(`data.invalidCuts`는 1부터 시작하는 컷 번호), 429 `DAILY_LIMIT_EXCEEDED` 4003 / `MONTHLY_LIMIT_EXCEEDED` 4004 / `RATE_LIMITED` 4005, 503 `SERVICE_BUDGET_EXCEEDED` 4006 / `GENERATION_BUSY` 4009, 404 `PET_REQUIRED` 4007, 400 `INVALID_IMAGE` 4008(읽을 수 없는 사진)·`INVALID_FILE_KEY` 1006(남의 키, 올리지 않은 파일), 502 `AI_SERVICE_ERROR` 4010(판별 호출 실패). 사진은 JPEG, PNG만(B-2가 WebP를 거부). 모르는 `style`은 `FLAT_COLOR` 템플릿으로 생성. 처리 방식은 [이미지_생성_파이프라인.md](이미지_생성_파이프라인.md) |
| D-2 | `GET /webtoon-generations/{id}` | 생성 중 폴링 | - | `status`, `stage?`, `cuts[]`(컷 1~3 이미지), `prompt`(W-04 입력란에 채울 상황 설명), `errorMessage` | webtoon_generations | DB 반영됨. **앱에 생성된 만화를 주는 API.** 서버가 AI 결과를 3컷으로 잘라 S3에 올리고, 그 URL 3개를 `result_cut_image_urls`에 저장해서 `cuts[]`로 제공 (4장 9번). `status`가 `SUCCEEDED`일 때만 `cuts[]`가 채워짐. 진행 문구용 `stage`는 응답 값으로만 제공. **구현됨(2026-10-28)**: `GET /api/webtoon-generations/{id}`. 내 생성 건만 조회(아니면 `404`, 4011). `status`는 `PROCESSING`, `SUCCEEDED`, `FAILED`, `CANCELED`. `stage`는 `PROCESSING`일 때만 `FACE_ANALYZED`(0~5초) → `GENERATING`(5~18초) → `ALMOST_DONE`(18초~)로, 이미지 생성을 시작한 뒤 경과 시간으로 추정한 값(저장하지 않음, 실제 생성 시간 10~17초 기준). `cuts[]`는 `SUCCEEDED`일 때만 읽기용 임시 주소 3개, `errorMessage`는 `FAILED`일 때만. `prompt`는 W-04 입력란에 채울 값 |
| D-3 | `POST /webtoon-generations/{id}/cancel` | 이미지 생성 중단 | - | `status`(`CANCELED`) | webtoon_generations | 가능. **구현됨(2026-10-28)**: `POST /api/webtoon-generations/{id}/cancel`. `PROCESSING`만 중단되고 이미 중단된 건은 그대로 `CANCELED`(멱등), 이미 성공·실패한 건은 `409`(4012), 내 건이 아니면 `404`(4011). **한도**: 이미지 생성 API를 호출하기 전(대기 중)에 중단하면 `ai_requested_at`을 비워 한도에서 빼고 호출도 하지 않으며, 이미 호출 중이면 한도에 남음. 호출 중이던 작업이 끝나면 결과 파일을 지움. 호출 중 표시는 서버 메모리라 서버 한 대 기준 |
| D-4 | `POST /webtoons` | 일기 저장 (W-04 `저장`) | `generationId`, `content?`(최대 100자. 생략하면 생성 건의 `prompt`를 씀), `tags[]?`(최종 UI에 선택 화면 없음), `replaceExisting?` | `webtoon` | webtoons | DB 반영됨(태그는 `webtoons.hashtags`, `(user_id, record_date)` 유니크). 같은 날 1개 규칙: 같은 날짜의 만화가 있으면 `409`(`WEBTOON_ALREADY_EXISTS`)와 함께 `linkedStoryCount`(그 만화에 연결된 스토리 수)를 응답하고, `replaceExisting=true`면 기존 만화와 연결된 스토리를 함께 지운 뒤 저장(2026-10-27 결정, 아래 "같은 날 만화 교체와 스토리" 참고). 기록 날짜는 생성 건의 `record_date`를 그대로 씀(요청에 날짜 없음). 저장 시점의 날짜로 바꾸지 않음. `tags[]`는 공통코드 `WEBTOON_TAG`의 사용 중인 코드와 비교해서 저장하고, 없는 값이 있으면 `400`(예: `INVALID_TAG`)으로 거부, 중복은 제거. 최종 UI의 W-04에는 태그 선택이 없어서 `tags[]`는 선택 항목으로 두고, 태그 목록은 공통코드에 수기로 입력해 서버가 내려 줌(2026-10-27 답변). 만화에 태그를 붙이는 방법은 확인 필요(5장 최종 UI 확인 사항 1번). **구현됨(2026-10-28)**: `POST /api/webtoons`. 응답은 `id`, `generationId`, `imageUrl`(합성 이미지 임시 주소), `content`, `hashtags`, `recordDate`, `isFavorite`. 완성(`SUCCEEDED`)된 내 생성 건만 저장(아니면 `404` 4011 / `409` `GENERATION_NOT_READY` 4013), 한 생성 건은 한 번만(`409` `WEBTOON_ALREADY_SAVED` 4014). 같은 날짜가 있으면 `409` `WEBTOON_ALREADY_EXISTS` 4015와 `data.recordDate`, `data.linkedStoryCount`. 없는 태그는 `400` `INVALID_TAG` 4016(공백 제거, 중복은 한 번만). 같은 사용자의 저장 요청은 사용자 행을 잠가 한 줄로 처리 |
| D-6 | `GET /users/me/generation-quota` | 남은 생성 횟수 (오늘, 이번 달) | - | `daily`(limit 2, used, remaining, resetAt), `monthly`(limit 20, used, remaining, resetAt) | webtoon_generations | 추정. 남은 횟수를 보여 주는 화면은 디자인에 없음. **구현됨(2026-10-28)**: `GET /api/users/me/generation-quota`. `ai_requested_at`이 한국 시간 오늘/이번 달 안에 있는 내 건수를 셈(한도는 `pettoon.generation.*`, 기본 2/20). `resetAt`은 `+09:00` 형식. 서버 시계는 한국 시간(`Clock` 빈)이고 `ai_requested_at`도 한국 시간 값으로 저장해야 함(D-1) |

이미지 생성의 처리 절차(합치기, 동물 판별, 생성, 컷 자르기, S3 업로드)와 모델 테스트 결과는 [이미지_생성_파이프라인.md](이미지_생성_파이프라인.md)에서 관리합니다.

**D-5(전체 재생성)는 2026-10-23에 없애기로 결정했습니다.** 다른 문서의 번호 참조를 위해 D-6 번호는 그대로 둡니다. 컷 단위 재생성은 E-1이 담당하고 생성 건당 1회입니다.

`D-4`에서 같은 날짜의 만화가 이미 있으면 `409`(예: `WEBTOON_ALREADY_EXISTS`)로 응답하고, 앱이 삭제 후 저장 팝업을 보여 준 뒤 `replaceExisting=true`로 다시 요청하는 흐름을 제안합니다.

팝업 문구에는 기록 날짜를 넣습니다(예: `10/23에 이미 만화가 있어요. 삭제하고 저장할까요?`). 날짜가 빠지면 사용자가 어느 날짜를 지우는지 알 수 없습니다.

**같은 날 만화 교체와 스토리 (2026-10-27 결정)**: 교체할 기존 만화에 연결된 스토리가 있으면 **스토리도 함께 삭제**하고, 앱이 알럿으로 알립니다.
- 앱은 `409` 응답의 `linkedStoryCount`가 1 이상일 때 알럿에 이 사실을 덧붙입니다. 예: `10/23에 이미 만화가 있어요. 삭제하고 저장할까요? 이 만화로 올린 스토리 2개와 그 좋아요·댓글도 함께 삭제돼요.` (디자인에는 이 문구가 없어서 디자인 쪽에 추가를 요청함, 2026-10-27)
- 서버는 `replaceExisting=true`일 때 한 트랜잭션에서 `story_comment_likes` → `story_comments`(답글 먼저) → `story_likes` → `stories` → `webtoons` 순서로 지우고 새 만화를 저장합니다. 저장이 실패하면 삭제도 되돌립니다. `album_webtoons`는 DB의 `ON DELETE CASCADE`로 함께 지워집니다.
- 개발 DB의 스토리 관련 외래키에는 `ON DELETE` 규칙이 없어서(2026-10-27 확인) DB가 알아서 지워 주지 않으므로, 위 순서를 서비스 코드에서 지켜야 합니다. DB에 `CASCADE`를 걸지 않는 이유는 다른 삭제 경로에서 스토리가 실수로 지워지는 것을 막기 위해서입니다.
- 지운 만화의 **S3 파일도 함께 지웁니다**(2026-10-27 결정). 대상은 합성 이미지, 컷 3장, 올린 원본 사진이고, 삭제된 스토리의 원본 사진도 포함합니다. S3 삭제는 DB 삭제가 커밋된 뒤에 하고, 파일 삭제가 실패해도 DB는 되돌리지 않고 로그만 남깁니다(제안). 스토리의 좋아요·댓글도 함께 삭제하는 것으로 확정했습니다.
- 생성 건(`webtoon_generations`) 행은 하루·월 한도 집계(`ai_requested_at`)에 쓰이므로 지우지 않고 남깁니다. **구현됨(2026-10-28, `WebtoonDeletionService`)**: 지운 파일을 가리키지 않도록 `result_image_url`과 `result_cut_image_urls`는 NULL, `source_image_urls`(NOT NULL)는 빈 목록으로 비웁니다. 파일 삭제는 `AfterCommitStorageCleaner`가 커밋 뒤에 하고(롤백이면 안 지움, 실패는 로그만), 개발 DB의 `album_webtoons` CASCADE와 상관없이 앨범 연결도 코드가 직접 지웁니다. F-4가 같은 서비스를 씁니다.
- 만화 삭제(F-4)에도 같은 규칙을 씁니다(2026-10-27 결정). 화면은 아직 없습니다.

**기록 날짜 규칙 (기획서 확인)**: 기록 날짜는 오늘만 가능하며, 만들기를 시작한 날(한국 시간)로 고정합니다. 과거·미래 날짜는 화면에서 생성 버튼을 숨기고, 서버는 D-1에서 날짜를 받지 않습니다. 자정 전후에 생성과 저장이 나뉘어도 날짜는 시작일로 유지됩니다. 최종 UI에서 날짜를 고르는 곳은 홈·월별 캘린더뿐이고, 하단 가운데 `만화 생성` 버튼은 날짜 선택 없이 오늘로 만드는 것으로 보입니다(확인 필요).

W-03의 `다음`(Draft의 `만화 확정`)은 화면 이동만 있고 서버 상태 변경이 필요 없다고 보았습니다. 서버에서 확정 상태를 관리하려면 별도 API가 필요합니다.

**생성 한도 규칙 (팀 답변 해석)**: 1계정당 하루 2회이고, `생성 후 1회 수정 가능`, `생성 후 삭제하고 1회 다시 생성 가능`이라는 답변을 아래처럼 해석했습니다.

| 하루 순서 | 가능한 조합 |
|---|---|
| 1회차 | 생성 (`CREATE`) |
| 2회차 | 컷 수정 (`REVISION`) 또는 삭제 후 다시 생성 (`CREATE`) |

횟수는 **이미지 생성 API를 실제로 호출한 건**을 기준으로 셉니다. AI를 호출한 뒤 실패하거나 중단된 건도 포함하고, 호출 전에 막힌 건(검증 실패, 호출 전 중단)은 제외합니다. 초기화는 한국 시간 00:00입니다. 동시에 두 번 요청해도 2회를 넘지 않도록, 호출 직전에 횟수를 원자적으로 확인하고 차감해야 합니다. **월 20회에는 재생성도 포함**되며(확정), 하루 한도와 월 한도 중 하나라도 넘으면 AI를 호출하지 않습니다.

### E. 만화 수정

| 화면 (Figma 노드) | 동작 |
|---|---|
| 진입 | **웹툰 상세의 `재생성` 버튼**(`808:8404`) 또는 만화 생성 중 W-03의 `수정` 버튼. 상세는 캘린더·리스트의 어느 날짜 만화에서든 열 수 있어서 **과거에 만든 만화도 수정할 수 있음**(날짜 제한 없음) |
| 작업 선택 (`808:8404`) | 바닥 시트: `원본 이미지 변경 후 수정`, `완성된 결과에서 수정`, 안내 `*수정은 1번만 가능해요`, `다음` |
| 이미지 선택 (`808:8207`) | `수정하고 싶은 이미지를 선택해주세요`(1개만 선택), 이미지 3개, `다음`. `원본 이미지 변경 후 수정`이면 **만화를 생성할 당시의 원본 이미지** 중에서 고름(2026-10-27 답변). `완성된 결과에서 수정`이면 생성된 컷에서 고르는 것으로 가정 |
| 내용 입력 (`808:8239`, `808:8249`) | `수정하고 싶은 부분에 대해 설명해주세요`, 선택한 컷, 수정 내용 0/100(`간략하게 수정사항을 적어주세요`), `다음`(입력 전에는 비활성으로 보임) |
| 생성 중 (`808:8259`) | 처음 생성과 같은 화면 (생성 상태 폴링, 생성 중단) |
| 결과 확인 (`808:8290`, `808:8321`) | `사용할 이미지를 선택해주세요`: `수정 전` / `수정 후` 중 1개 선택, `저장`(선택 전 비활성). Draft의 `수정 전/후 비교, 완료`에서 **선택·저장 단계가 추가됨** |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| E-1 | `POST /webtoon-generations/{id}/revisions` | 만화 수정 요청 | `revisionType`(`원본 이미지 변경 후 수정`, `완성된 결과에서 수정`), `cutIndex`(1~3. `원본 이미지 변경 후 수정`이면 고른 원본 이미지에 해당하는 컷), `prompt`(최대 100자. 최종 UI는 입력 전 `다음`이 비활성으로 보여 필수로 가정) | 새 `generationId`, `status`, `remainingToday` | webtoon_generations | DB 반영됨(`kind`, `parent_id`, `target_cut`, 생성 건당 1회 유니크). **생성 건당 1회**(초과 시 `409`), 하루 2회·월 20회 한도에 포함(AI 호출 시 차감). 선택한 컷만 교체(`원본 이미지 변경 후 수정`도 해당 컷만). `원본 이미지 변경 후 수정`은 새 사진을 올리지 않고 만화를 생성할 때 올린 원본 이미지 중 하나를 골라 그 컷을 다시 만들며(2026-10-27 답변), 서버는 부모 생성 건의 `source_image_urls`를 씀. 합성 이미지는 사용자가 `수정 후`를 골라 저장(E-2)한 뒤에 다시 만듦. 수정 유형(`revisionType`)은 저장하지 않고 요청 값으로만 씀. `수정 전`을 골라도 AI를 호출했으므로 한도와 1회 제한은 그대로 차감함(2026-10-27 답변: 현재대로) |
| E-2 | `POST /webtoon-generations/{revisionId}/select` | 수정 결과 선택·저장 (`사용할 이미지를 선택해주세요` → `저장`) | `use`(`BEFORE`=수정 전, `AFTER`=수정 후) | `webtoon`(상세와 같은 형식) | webtoon_generations, webtoons | **보완(제안)**. `AFTER`면 해당 컷만 교체하고 3컷 합성 이미지를 다시 만들어 `webtoons.image_url`(이미 저장된 만화일 때)과 `result_cut_image_urls`를 갱신, `BEFORE`면 변경 없음. 선택을 저장할 곳이 없음(4장 15번). 만화 생성 중(W-03의 `수정`)의 수정이면 만화가 저장 전이라 생성 건만 갱신하고 W-04로 이어짐 |

폴링과 중단은 `D-2`, `D-3`을 그대로 씁니다. `수정 전` 컷을 함께 내려주려면 `D-2` 응답에 `previousCutImageUrl`이 필요합니다. 최종 UI의 `사용할 이미지를 선택해주세요`가 수정 전·후 이미지를 둘 다 보여 주므로 필요합니다.

**수정 가능 범위 (최종 UI 기준)**: 웹툰 상세의 `재생성`에서 시작하므로 날짜와 상관없이 이미 저장된 만화를 수정할 수 있고, 생성 건당 1회입니다(`*수정은 1번만 가능해요`). 수정해도 `record_date`는 바뀌지 않습니다. 하루 한도는 수정을 요청한 날 기준이라, 전날 만화를 수정하면 오늘 한도를 씁니다.

### F. 만화 상세

| 화면 (Figma 노드) | 내용 |
|---|---|
| 웹툰 상세 (`808:8352`) | 3컷 이미지, `내용`(일기 문구), 해시태그 chips(`#산책` `#한강` `#행복`), `원본 이미지`(3장), 날짜(`2026년 10월 21일`)와 그 오른쪽 **편집 아이콘**, `재생성` 버튼. `재생성`은 E장의 수정 시트(`808:8404`)를 열어 **컷 선택 후 해당 컷만 다시 만드는 E-1로 연결**됨(최종 UI에서 확인). 상세에는 삭제·즐겨찾기 버튼이 보이지 않음 |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| F-1 | `GET /webtoons/{id}` | 상세 조회 | - | `cuts[]`(컷 1~3), `content`, `tags`, `recordDate`, `sourceImageUrls`, `isFavorite`, `albumIds`, `linkedStoryCount`(이 만화로 올린 스토리 수) | webtoons, webtoon_generations | DB 반영됨. 태그, 앨범 다대다(`album_webtoons`). `linkedStoryCount`는 만화 삭제(F-4) 전에 `스토리도 함께 삭제돼요` 알럿을 띄우기 위한 값(2026-10-27 확정). **구현됨(2026-10-28)**: `GET /api/webtoons/{id}`, 내 만화만 조회하고 남의 만화·없는 만화는 똑같이 `404`(`WEBTOON_NOT_FOUND`, 4001) |
| F-2 | `PUT /webtoons/{id}/favorite`, `DELETE /webtoons/{id}/favorite` | 즐겨찾기 | - | `isFavorite` | webtoons | 추정. 갤러리에 `즐겨찾기 12`가 있으나 버튼 위치는 화면에 없음. **구현됨(2026-10-28)**: `PUT`·`DELETE /api/webtoons/{id}/favorite`, 이미 그 상태여도 같은 결과, 내 만화가 아니면 `404` |
| F-3 | `PATCH /webtoons/{id}` | 일기·태그 수정 | `content`, `tags[]` | `webtoon` | webtoons | 추정. 날짜 옆 편집 아이콘은 기록 날짜 수정이 아님(2026-10-27 답변). 수정 대상은 일기 문구로 보고, 기록 날짜는 바꾸지 않음. `tags[]` 검증은 D-4와 같음. **구현됨(2026-10-28, 일기 문구만)**: `PATCH /api/webtoons/{id}`, 요청 `content`(필수, 최대 100자), 응답은 F-1과 같은 상세. `tags[]`는 만화에 태그를 붙이는 방법(5장 최종 UI 확인 사항 1번)이 정해지면 추가 |
| F-4 | `DELETE /webtoons/{id}` | 만화 삭제 | - | - | webtoons | 추정(상세에 삭제 버튼이 없어 화면은 아직 없음). **D-4 교체와 같은 규칙으로 처리(2026-10-27 결정)**: 연결된 스토리를 좋아요·댓글과 함께 삭제하고(알럿으로 안내), 한 트랜잭션으로 지우며, 커밋 뒤 S3 파일을 정리하고, 생성 건 행은 남김. 삭제 전 알럿에 쓰는 스토리 수는 F-1의 `linkedStoryCount`로 받음(2026-10-27 확정) |

### G. 갤러리 · 앨범

> 최종 UI(`1P_Final Version`)에는 이 영역의 화면이 없습니다. (하단 탭에는 `갤러리`가 있음) 아래는 Draft 기준이고, 최종 디자인이 나오면 다시 확인합니다.

| 화면 (Figma 노드) | 내용 |
|---|---|
| 갤러리 전체 (`465:9848`) | 전체 탭, 이미지 그리드 |
| 갤러리 모음 (`465:9918`) | 모음 탭: 앨범 목록 (`즐겨찾기 12`, `집안세컷 25`), 날짜와 태그(`기쁨` `행복함`) |
| 앨범 생성 (`465:9971`, `9502`, `9608`, `9737`, `10051`) | `새로운 앨범`, 사진 추가(전체 124 / 즐겨찾기 12 / 앨범별), 선택 완료, 앨범 이름 입력, 생성하기 |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| G-1 | `GET /webtoons` | 갤러리 전체, 즐겨찾기, 앨범별 목록. 스토리 작성의 `만화 추가` 선택에도 사용 | `scope`(전체, 즐겨찾기), `albumId?`, `cursor`, `size` | `items[]`(id, thumbnailUrl(3컷 합성), recordDate, tags, isFavorite), `nextCursor`, `totalCount` | webtoons, album_webtoons | DB 반영됨. 태그, 앨범 다대다(`album_webtoons`). **구현됨(2026-10-28)**: `GET /api/webtoons`, `scope`는 `ALL`(기본)·`FAVORITES`, `size`는 1~50(기본 20, 벗어나면 `400`), 최신 날짜 순. 기록 날짜가 사용자당 하나뿐이라 `cursor`는 이전 응답의 `nextCursor`(마지막 항목의 날짜)이고 더 없으면 `nextCursor`는 null. `totalCount`는 범위·앨범 조건에 맞는 전체 수. 내 앨범이 아닌 `albumId`는 `404`(`ALBUM_NOT_FOUND`, 5001) |
| G-2 | `GET /albums` | 모음 탭 앨범 목록 | - | `totalCount`(전체), `favoriteCount`, `albums[]`(id, name, coverImageUrl, count) | albums, album_webtoons, webtoons | DB 반영됨. `즐겨찾기`는 앨범이 아니라 `is_favorite` 집계. **구현됨(2026-10-28)**: `GET /api/albums`, 최근에 만든 앨범부터. `coverImageUrl`은 앨범에 설정한 커버가 없으면 담긴 만화 중 가장 최근 만화의 이미지(담긴 만화도 없으면 null) |
| G-3 | `POST /albums` | 앨범 만들기 | `name`(최대 100자), `webtoonIds[]` | `album` | albums, album_webtoons | DB 반영됨. **만화 1개를 여러 앨범에 넣을 수 있어서** 연결 테이블(`album_webtoons`) 사용. **구현됨(2026-10-28)**: `POST /api/albums`, 이름은 앞뒤 공백을 지우고, `webtoonIds`는 생략·빈 목록 가능, 중복은 한 번만 담음. 내 만화가 아닌 ID가 하나라도 있으면 앨범을 만들지 않고 `404`(`WEBTOON_NOT_FOUND`) |
| G-4 | `PATCH /albums/{id}` | 앨범 이름·커버 수정 | `name`, `coverImageUrl` | `album` | albums | 추정. **구현됨(2026-10-28, 이름만)**: `PATCH /api/albums/{id}`. 앨범 만들기 화면에 커버를 고르는 곳이 없고 커버는 담긴 만화에서 정해지므로 `coverImageUrl`은 받지 않음. 직접 커버를 올릴 필요가 생기면 업로드(B-2)와 `fileKey` 검증 규칙을 정한 뒤 추가 |
| G-5 | `DELETE /albums/{id}` | 앨범 삭제 | - | - | albums, album_webtoons | 추정. 만화는 남기고 앨범 연결만 삭제. **구현됨(2026-10-28)**: `DELETE /api/albums/{id}`, 연결을 먼저 지운 뒤 앨범을 지움 |
| G-6 | `PUT /albums/{id}/webtoons` | 앨범에 만화 추가·제거 | `webtoonIds[]` | `count` | album_webtoons | 추정. **구현됨(2026-10-28)**: `PUT /api/albums/{id}/webtoons`, `webtoonIds`로 앨범의 만화를 **통째로 바꿈**(목록에 없으면 빠지고 새로 있으면 담김, 빈 목록이면 모두 빠짐, 목록이 없으면 `400`). 내 만화가 아닌 ID가 있으면 `404` |

### H. 커뮤니티

> 최종 UI에는 이 영역의 화면이 없습니다. (하단 탭에는 `커뮤니티`가 있고, 알림 센터에는 `내 게시글 좋아요·댓글`, `팔로잉` 알림이 있어서 기능 자체는 전제되어 있음) 아래는 Draft 기준입니다.

| 화면 (Figma 노드) | 내용 |
|---|---|
| 친구 탭 (`465:10153`) | 피드: 이름, `1시간 전`, 숫자 2개(`23`, `10`. 좋아요·댓글 수로 추정), 본문 |
| 탐색 탭 (`465:10219`) | `닉네임으로 친구 찾기`, 추천 / 인기 / 신규, 사용자별 반려동물(이름, 성별, 나이, 품종), `팔로우` |
| 디자이너 메모 | `(추가 작업) 댓글창 자세히 보기`, `(추가 작업) 프로필 상세 페이지` |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| H-1 | `GET /stories/feed` | 커뮤니티 피드 (**전체 탭**, 친구 탭) | `scope`(`ALL`=전체 공개 스토리, `FRIENDS`=친구), `cursor`, `size` | `items[]`(id, author, imageUrl, content, createdAt, likeCount, commentCount, likedByMe, `originalImageUrls`(원본 비공개가 아닐 때만)) | stories, users, story_likes, story_comments | 보완. **비회원은 전체 공개만 조회 가능**(토큰 없이 호출). 친구 피드는 follows 필요 |
| H-2 | `GET /users/discover` | 탐색 탭 목록 | `sort`(추천, 인기, 신규), `cursor` | `users[]`(id, nickname, pet 요약, isFollowing) | users, pets, follows | 보완. **추천=팔로워 10명 이상, 신규=가입 7일 이내**(확정). 인기도 `팔로워 10명`으로 답변받았는데 추천과 같은 조건이라 구분 확인 필요(남은 질문 3) |
| H-3 | `GET /users/search` | 닉네임으로 친구 찾기 | `nickname`, `cursor` | `users[]` | users, pets | 가능. 닉네임 중복 허용이라 동명 사용자가 여러 명 나올 수 있음 |
| H-4 | `POST /users/{userId}/follow`, `DELETE /users/{userId}/follow` | 팔로우, 팔로잉 취소 | - | `isFollowing` | **follows (없음)** | 보완. 테이블 신설. 일단 단방향 팔로우로 구현(변경될 수 있음) |
| H-5 | `POST /stories/{id}/likes`, `DELETE /stories/{id}/likes` | 좋아요, 취소 | - | `liked`, `likeCount` | story_likes | 가능. `(story_id, user_id)` 유니크 있음 |
| H-6 | `GET /stories/{id}/comments` | 댓글 목록 | `cursor` | `comments[]`(id, author, content, createdAt) | story_comments | 보류. 댓글 상세 화면이 추가 작업이라 추후 개발 |
| H-7 | `POST /stories/{id}/comments` | 댓글 작성 | `content` | `comment` | story_comments | 보류. 댓글 화면과 함께 추후 개발 |
| H-8 | `DELETE /stories/{id}/comments/{commentId}` | 댓글 삭제 | - | - | story_comments | 보류 |
| H-9 | `GET /users/{userId}/profile` | 프로필 상세 | - | 사용자, 반려동물, 스토리 목록, 팔로우 여부 | users, pets, stories | 보류. 프로필 상세가 추가 작업이라 추후 개발 |
| H-10 | `GET /stories/{id}` | 스토리 상세 | - | 스토리 전체, 작성자, 좋아요·댓글 수 | stories 외 | 보류. 화면 없음 |

피드 응답의 `commentCount`는 댓글 테이블 집계라서, 댓글 API가 보류여도 값은 내려줄 수 있습니다.

### I. 스토리 작성

> 최종 UI에는 이 영역의 화면이 없습니다. 아래는 Draft 기준입니다.

| 화면 (Figma 노드) | 내용 |
|---|---|
| 스토리 올리기 (`465:10339`, `466:6076`, `466:6134`) | `만화 추가`, `원본 사진(선택) 0/3`, 내용 0/500, 공개범위(기본 전체 공개), 작성 완료 |
| 만화 선택 (`465:10501`, `10607`, `10736`) | 전체 / 즐겨찾기 / 앨범에서 선택, `1장 첨부하기` |
| 공개 범위 선택 (`465:10383`, `10456`) | 전체 공개(모든 사용자), 친구 공개(나를 팔로우하는 친구만) |
| 디자이너 메모 | `전체공개가 디폴트값`, `원본 사진 비공개 (V)` |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| I-1 | `POST /stories` | 스토리 작성 | `webtoonId`, `originalImageUrls[]`(최대 3, 선택), `hideOriginal`(기본 `true`), `content`(최대 500자), `visibility`(기본 `PUBLIC`) | `story` | stories | 보완. **원본 사진·원본 비공개는 개발 대상으로 확정, 기본값은 비공개.** `webtoon_id`, 원본 사진 목록, 원본 비공개 컬럼 필요. 원본 업로드는 `B-2`(`STORY_ORIGINAL`). 비회원은 작성 불가(로그인 유도) |
| I-2 | `PATCH /stories/{id}`, `DELETE /stories/{id}` | 수정, 삭제 | `content`, `visibility` | - | stories | 추정 |

만화 선택 화면은 `G-1`을 그대로 씁니다.

### J. 마이페이지

| 화면 (Figma 노드) | 내용 |
|---|---|
| 마이페이지 (`921:5460`) | 반려동물 프로필 사진, 이름(`코코`), 요약(`남 · 2살 · 웰시코기`), `정보 수정`, 메뉴(`알림 설정`, `약관 및 정책`), 앱 버전. **최종 UI에는 통계(웹툰·스토리·친구 수)가 없음** |
| 반려동물 정보 수정 (`921:5290`, `921:5489`, `921:5342`) | `반려동물 정보 수정`: 프로필 사진(편집), 이름, 성별(남자/여자), 생년월일(`생년월일 선택` 시트), 종류(강아지/고양이와 `기타`), 품종(`품종 선택` 시트: 말티즈, 푸들, 포메라니안, 비숑 프리제, 시츄, 믹스, 기타), `저장하기` |
| 웹툰 (Draft `465:10913`) | 월 캘린더, `캘린더 전체 보기`. 최종 UI 마이페이지에는 없음 |
| 스토리 (Draft `465:11025`) | 내 스토리 목록 (화면 미완성). 최종 UI 마이페이지에는 없음 |
| 친구 (Draft `465:11077`, `11163`) | 팔로워 / 팔로잉 탭, 닉네임으로 친구 찾기, 팔로우 / 팔로잉 버튼. 최종 UI 마이페이지에는 없음 |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| J-1 | `GET /users/me/summary` | 마이페이지 상단 | - | `pet`, `webtoonCount`, `storyCount`, `friendCount` | pets, webtoons, stories, follows | 보완. 친구 수는 follows 필요. 최종 UI의 마이페이지 상단은 반려동물 프로필뿐이라 통계 필드는 쓰지 않고 `GET /pets/me`(B-4)로 충분함 |
| J-2 | `GET /users/me/stories` | 내 스토리 목록 | `cursor`, `size` | `items[]` | stories | 가능 |
| J-3 | `GET /users/me/followers` | 팔로워 목록 | `q?`, `cursor` | `users[]` | follows | 보완. follows 필요 |
| J-4 | `GET /users/me/followings` | 팔로잉 목록 | `q?`, `cursor` | `users[]` | follows | 보완. follows 필요 |

내 웹툰 캘린더는 `C-1`, 반려동물 수정은 `B-5`를 씁니다.

최종 UI의 마이페이지에는 통계, 내 스토리, 친구(팔로워·팔로잉) 화면이 없습니다. J-1~J-4는 이 화면들이 다른 곳에 있는지 확인되기 전까지 Draft 기준으로 남겨 둡니다.

### K. 설정 · 고객지원

| 화면 (Figma 노드) | 내용 |
|---|---|
| 마이페이지 설정 메뉴 (`921:5460`) | 알림 설정, 약관 및 정책, 앱 버전. **계정 관리·고객지원은 최종 UI에 없음** (Draft에는 있었음) |
| 알림 설정 (`921:5434`) | `알림 설정`: **좋아요 알림**(`내게 보낸 좋아요 알림을 받을 수 있어요`), **댓글 알림**, **팔로잉 알림** 3개 토글 |
| 약관 및 정책 (`921:5424`) | 제목만 있는 빈 화면. 서비스 이용약관·개인정보 처리방침 2개 항목을 누르면 약관 뷰어(웹 URL)로 연결하는 구성으로 가정함 (디자인 확인 필요) |
| 디자이너 메모 | `알림 설정 세부 UI는 노션에 정리 후 전달`(Draft), `푸시알림 문서_1025`(최종 UI 알림 화면 아래, Notion 링크) |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| K-1 | `GET /users/me/notification-settings`, `PATCH /users/me/notification-settings` | 알림 설정 (좋아요·댓글·팔로잉 각각) | `likeEnabled`, `commentEnabled`, `followEnabled` | 동일 | users | **보완**. `users.notification_enabled`는 1개뿐이라 3종을 저장할 컬럼이 필요(4장 14번). 최종 UI 샘플은 좋아요만 켜짐이라, 기본값은 확인 필요 |
| K-2 | `DELETE /users/me` | 회원 탈퇴 (계정 관리) | - | - | users 외 전체 | 보류. 계정 관리는 추후 결정. 최종 UI 설정 메뉴에 계정 관리가 없음 |
| K-3 | `GET /policies/{type}` | 약관 및 정책 | - | - | 없음 | **폐기 (2026-10-28)**. 약관 본문은 웹 URL로 제공하고 앱이 뷰어로 표시하므로 서버 API가 없음 (A장 "약관 처리 방식") |
| K-4 | `GET /app/version` | 앱 버전, 강제 업데이트 확인 | - | `latestVersion`, `minVersion` | 없음 | 추정 |

고객지원은 추후 결정이라 API를 정하지 않았습니다.

### L. 공통 (선택 목록)

| 화면 (Figma 노드) | 선택 목록 |
|---|---|
| 기본 정보 (Draft `465:8439`), 내 정보 수정 (`921:5290`) | 성별 |
| 세부 정보 (Draft `465:8637`), 품종 선택 시트 (Draft `465:8694`, `8868` 외 / 최종 UI `921:5342`) | 종류, 품종 |
| W-02 그림체 선택 (`876:5454`) | 그림체 |
| W-04 일기 저장 (Draft `466:2078`) | 태그. 최종 UI의 W-04에는 태그 선택이 없음 |
| 공개 범위 선택 (`465:10383`) | 공개 범위 |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| L-1 | `GET /common-codes` | 선택 목록 조회 | `groups`(선택. 그룹 코드 쉼표 목록, 생략하면 전체) | `groups[]`: `groupCode`, `codes[]`(`code`, `name`, `description`, `sortOrder`). 사용 중인 코드만 정렬 순서대로 | common_code_groups, common_codes | **구현됨(2026-10-28)**: `GET /api/common-codes`, 로그인 필요. 응답의 그룹에 `groupName`도 포함하고, 없거나 사용 중이 아닌 그룹 코드는 결과에서 뺌. 신규 제안. 009, 010 모두 DB에 반영됨(7개 그룹, 33개 코드). 로그인 후 호출. B-1을 대체할 수 있음 |

관리하는 항목과 규칙은 `docs/공통코드_정리.md`에 있습니다. 서버는 B-3, B-5, D-1, D-4, I-1에서 받은 값을 이 코드로 검증합니다.

### M. 알림 (최종 UI에서 추가)

| 화면 (Figma 노드) | 내용 |
|---|---|
| 알림 센터 (`876:5390`) | 홈 상단 알림(종) 아이콘으로 이동. 프로필 사진, 문구, 상대 시각(`오늘`, `4일전`, `10일전`)의 목록. 종류는 3가지: 좋아요(`...님이 내 게시글에 좋아요를 눌렀어요.`), 댓글(`...님이 내 게시글에 댓글을 남겼어요:` + 댓글 내용), 팔로잉(`...님이 날 팔로잉했어요`). 읽음 표시는 만들지 않음(2026-10-27 답변: 현재는 읽음 표시 없이). 항목을 눌렀을 때의 이동은 스크린샷에서 확인되지 않음 |
| 디자이너 메모 | `푸시알림 문서_1025` (Notion 링크가 화면 아래에 적혀 있음). 문서 내용은 읽지 못함 |

| # | API | 용도 | 요청 (주요) | 응답 (주요) | 테이블 | 상태 |
|---|---|---|---|---|---|---|
| M-1 | `GET /notifications` | 알림 센터 목록 | `cursor`, `size` | `items[]`(id, `type`(`LIKE`, `COMMENT`, `FOLLOW`), `actor`(id, nickname, profileImageUrl), `storyId?`, `commentPreview?`, `createdAt`), `nextCursor` | **notifications (없음)** | 보완(제안). 알림을 저장할 테이블이 없음(4장 14번). 좋아요·댓글 알림은 스토리가 있어야 생기므로 H·I 영역(스토리, 좋아요, 댓글)과 함께 개발 |
| M-2 | `POST /users/me/push-tokens` | 푸시 알림용 기기 토큰 등록 | `token`, `platform` | - | **device_tokens (없음)** | 추정. 푸시 알림을 보내려면 기기 토큰이 필요함. `푸시알림 문서_1025`를 읽은 뒤 확정 |

어떤 종류의 알림을 보낼지는 K-1의 설정(좋아요·댓글·팔로잉 각각 켜기/끄기)을 따릅니다. 알림은 H-4(팔로우), H-5(좋아요), H-7(댓글, 현재 보류)에서 발생합니다.

---

## 3. 테이블별 사용 현황

| 테이블 | 사용하는 API | 디자인 근거 | 메모 |
|---|---|---|---|
| users | A-1, A-4, A-7, K-1, H-2, H-3 | 카카오 로그인, 약관, 알림 설정(3종), 홈 인사말 | `neighborhood`는 어느 화면에서도 쓰지 않음. 신규 사용자 기준은 `created_at`. 알림 설정은 `notification_enabled` 1개뿐이라 좋아요·댓글·팔로잉 3종이 필요(4장 14번). 2026-10-27 DB: `email`, `introduction`, `age_agreed_at`, `refresh_token_hash`, `refresh_token_expires_at`가 있고 `neighborhood`는 이미 삭제됨. `created_at` 인덱스는 없음 |
| pets | B-3~B-5, D-1, J-1, H-2 | 반려동물 등록·수정, 마이페이지, 탐색 탭 | `species`가 NOT NULL. 사용자당 1마리(DB 유니크 `pets_user_id_key`로 반영됨, 2026-10-27 확인) |
| webtoon_generations | D-1~D-3, D-6, E-1, E-2 | 생성, 생성 중, 컷 수정, 하루 한도 | `source_image_urls`가 jsonb. 컷별 3장은 `result_cut_image_urls`, 생성 유형 `kind`, 기록 날짜 `record_date`, AI 호출 시각 `ai_requested_at`(DB 반영됨). 2026-10-27 확인: 004의 컬럼 6개, 제약 5개, 인덱스 3개가 모두 있음(`record_date`는 NULL 허용) |
| webtoons | C-1, C-2, D-4, E-2, F-1~F-4, G-1 | 홈 캘린더, 일기 저장, 갤러리 | `generation_id` 유니크(생성 건과 1:1). `album_id`는 삭제되어 DB에 없음. `(user_id, record_date)` 유니크. `title`은 최종 UI 어느 화면에서도 쓰지 않음. 해시태그 목록은 공통코드에 수기 입력(2026-10-27 답변), 만화에 붙이는 방법은 확인 필요. 2026-10-27 DB: `hashtags`는 NOT NULL(기본 `[]`)이고 `tags` 컬럼은 없음. 엔티티 필드도 `= new ArrayList<>()`로 초기화해서 태그가 없으면 빈 배열로 저장·응답함 |
| albums | G-2~G-5 | 갤러리 모음 | 커버 이미지, 이름 |
| stories (DB 반영됨) | I-1, I-2, H-1, J-2 | 스토리 작성, 피드 | 2026-10-27 DB: `webtoon_id`(NOT NULL, 삭제 규칙 없음. 같은 날 만화를 교체할 때는 서비스 코드가 스토리를 먼저 지우기로 결정, 2026-10-27), `source_image_urls`(jsonb, 기본 `[]`), `content`, `visibility`. `image_url`은 없고, 원본 비공개 `hide_original`과 Draft의 `original_image_urls`도 **없음**(원본 비공개가 개발 대상이면 컬럼 추가 필요). 공개 범위·원본 3장 CHECK와 조회 인덱스 없음 |
| story_likes | H-5 | 좋아요 | `(story_id, user_id)` 유니크 |
| story_comments | 피드의 댓글 수 집계 | 댓글 (API는 보류) | 2026-10-27 DB에 `parent_comment_id`(답글)가 있음. 조회 인덱스 없음 |
| story_comment_likes (신설, DB 반영됨) | (이 문서의 API 없음) | 댓글 좋아요 (댓글 화면이 보류) | `(comment_id, user_id)` 유니크. 2026-10-27 확인 0건 |
| photos (신설, DB 반영됨) | (이 문서의 API 없음) | 최종 UI에 대응하는 화면 없음 | 소스에 `Photo` 엔티티와 사용자 사진 목록 응답(`UserPhotoListResponse`)이 있음. 2026-10-27 확인 0건, `(user_id, created_at)` 인덱스 없음 |
| notifications (신설 필요, **DB에 없음**) | M-1 | 알림 센터 | 4장 14번 |
| device_tokens (신설 필요, **DB에 없음**) | M-2 | 푸시 알림 | 4장 14번. 푸시 문서를 읽은 뒤 확정 |
| follows (신설, DB 반영됨) | H-1, H-2, H-4, J-1, J-3, J-4 | 팔로우, 친구 | 4장 1번. 2026-10-27 확인: 테이블 있음(0건), 유니크 `uk_follows_follower_following`, 자기 팔로우 금지 CHECK `ck_follows_no_self_follow`. `following_id` 인덱스는 없음 |
| album_webtoons (신설, DB 반영됨) | G-1~G-6, F-1 | 앨범에 만화 여러 개, 만화는 여러 앨범 | 4장 6번. 2026-10-27 확인: 처음에는 소유자가 `pettoon_admin`이라 `pettoon_dev`의 SELECT 권한이 없었으나, 012를 적용해 소유자가 `pettoon_dev`로 바뀌고 조회가 됨(0건) |
| webtoons.hashtags (jsonb, DB 반영됨. `tags` 컬럼은 만들지 않음) | C-1, C-2, D-4, F-1, F-3, G-1 | 태그 선택 | 4장 2번. 별도 태그 테이블은 쓰지 않음 |
| common_code_groups (신설, DB 반영됨) | L-1 | 선택 목록의 그룹 (종류, 성별, 품종, 그림체, 태그, 공개 범위) | 009. `docs/공통코드_정리.md`. 소유자 `pettoon_dev`(2026-10-27 확인) |
| common_codes (신설, DB 반영됨) | L-1, B-3, B-5, D-1, D-4, I-1 (B-1은 L-1로 대체 가능) | 선택 값, 표시명, 입력값 검증 | 009, 010. 다른 테이블은 FK 없이 코드 문자열만 저장. 2026-10-27 확인: 7개 그룹, 33개 코드, 소유자 `pettoon_dev` |

---

## 4. 디자인 대비 DB 보완 필요 사항

이 장은 **이 문서의 4장**이고, 디자인 대비 개발 DB에 필요했던 변경을 정리한 목록입니다. 변경 방식은 아래 표 다음의 "적용 방식"을 참고하세요.

**DB 반영 현황 (2026-10-27 개발 DB를 읽기 전용으로 조회한 결과)**

| 4장 번호 | SQL | 반영 | 확인한 근거 (2026-10-27) |
|---|---|---|---|
| 2 (태그) | 002 | **적용 안 함** | `webtoons.tags`는 없고, 태그는 `webtoons.hashtags`(jsonb, NOT NULL, 기본 `[]`)에 저장. 013 참고 |
| 6 (앨범 다대다) | 003, 008 | **반영됨** | `album_webtoons`와 유니크·인덱스·`ON DELETE CASCADE` FK 있음, `webtoons.album_id`는 없음. 소유자 `pettoon_dev`, 조회 가능(0건) |
| 3, 9 (생성 유형·수정·컷 이미지·기록 날짜) | 004 | **반영됨** | 컬럼 6개(`kind`, `parent_id`, `target_cut`, `record_date`, `ai_requested_at`, `result_cut_image_urls`), 제약 5개(`ck_wg_*` 4개, `fk_wg_parent`), 인덱스 3개 모두 있음. `record_date`는 NULL 허용 |
| 4 (같은 날 1개) | 005 | **반영됨** | `uk_webtoons_user_record_date`, `idx_webtoons_user_favorite` |
| 1 (팔로우) | 001 | **반영됨 (이름 다름)** | `follows` 있음(0건). 유니크 `uk_follows_follower_following`, 자기 팔로우 금지 CHECK는 `ck_follows_no_self_follow`(초안은 `ck_follows_not_self`). `idx_follows_following` 없음 |
| 5 (스토리 만화 연결·원본 사진) | 006 | **반영됨 (초안과 다름)** | `stories`: `webtoon_id` NOT NULL(삭제 규칙 없음), `source_image_urls`(jsonb NOT NULL, 기본 `[]`), `image_url` 삭제. `hide_original`·`original_image_urls`는 없음. `story_comments.parent_comment_id`와 `story_comment_likes` 있음. `ck_stories_*`·`idx_stories_*`·`idx_story_comments_*` 없음, 외래키에 `ON DELETE` 규칙 없음 |
| 7 (반려동물 1마리) | 007 | **반영됨 (이름 다름)** | `pets` 유니크 `pets_user_id_key`(초안은 `uk_pets_user`). `users`에 `email`, `introduction`, `age_agreed_at`, `refresh_token_hash`, `refresh_token_expires_at`가 있고 `neighborhood`는 삭제됨. `idx_users_created_at` 없음 |
| 10, 12 (만 14세 확인, 리프레시 토큰) | 007 | **해결됨** | `users.age_agreed_at`, `users.refresh_token_hash`·`refresh_token_expires_at`로 반영(별도 `refresh_tokens` 테이블은 만들지 않음) |
| 웹툰 제목·해시태그 | 013 | **반영됨 (초안과 다름)** | `webtoons.title`(200), `hashtags` 있음. `hashtags`는 NOT NULL(기본 `[]`)이고 `ck_webtoons_hashtags_array`는 없음 |
| 사진 | 014 | **반영됨 (초안과 다름)** | `photos` 있음(0건). `idx_photos_user_created` 없음 |
| 공통코드 | 009, 010 | **반영됨** | 테이블 2개, 7개 그룹, 33개 코드. 소유자 `pettoon_dev` |
| 코멘트 | 011 | **반영됨** | 컬럼 코멘트: `webtoon_generations` 19/19, `webtoons` 13/13 (2026-10-27 적용 확인). `album_webtoons`와 공통코드 2개도 전체 있음. 다른 테이블(`albums`·`users` 등)은 개발 범위 밖이라 코멘트 없음 |
| 소유자 변경 | 012 | **반영됨** | `common_code_groups`, `common_codes`, `album_webtoons` 모두 소유자 `pettoon_dev` (`album_webtoons`는 2026-10-27 적용 확인) |
| 알림 (4장 14번) | (없음) | **없음** | `notifications`, `device_tokens` 테이블 없음. `users`의 알림 설정 컬럼은 `notification_enabled` 1개뿐 |

**주의**
1. **권한 (해결됨)**: 012로 소유자를 바꾸기로 한 테이블 3개가 모두 `pettoon_dev` 소유가 되었고, `album_webtoons`도 조회가 되는 것을 2026-10-27에 확인했습니다. (적용 전에는 `album_webtoons`만 `pettoon_admin` 소유였음)
2. **엔티티 (대부분 일치)**: 2026-10-27 작업 폴더의 엔티티(`User`, `Pet`, `Photo`, `Story`, `StoryComment`, `StoryCommentLike`, `StoryLike`, `Follow`, `Album`, `AlbumWebtoon`, `Webtoon`, `WebtoonGeneration`, `CommonCodeGroup`, `CommonCode`)의 컬럼 이름이 DB 컬럼과 모두 대응합니다. `Webtoon.hashtags`는 DB가 NOT NULL(기본 `[]`)이고 엔티티 필드도 `nullable = false`, `= new ArrayList<>()`로 맞춰서(2026-10-27) 태그가 없으면 빈 배열로 저장됩니다. 이번에는 Hibernate 스키마 검증(`validate`)으로 앱을 기동해 보지 않았습니다.
3. 위 표에서 001, 006, 007은 DB에 반영되어 있어서 H·I·J 영역 API가 DB 때문에 막히던 부분은 풀렸습니다. 다만 2장 API의 `상태` 표기(`보완` 등)는 아직 2026-10-23 기준 그대로이고, 최종 UI 확인 사항(5장)도 남아 있습니다.

| # | 부족한 부분 | 근거 | 제안 |
|---|---|---|---|
| 1 | (DB 반영됨) **팔로우 관계 테이블이 없음** | 탐색 탭 `팔로우`, 마이페이지 팔로워·팔로잉·`친구 5`, `친구 공개`, 추천(팔로워 10명 이상) | `follows(id, follower_id, following_id, created_at)`, `(follower_id, following_id)` 유니크, `following_id` 인덱스. 단방향 구조로 시작 |
| 2 | (DB 반영됨, `hashtags`) **태그 저장 위치가 없음** (다중 선택) | 일기 저장의 태그, 홈·상세·갤러리 태그. 감정과 해시태그는 같은 개념(확정) | **`webtoons.hashtags`(jsonb 컬럼)로 결정**(2026-10-26. 별도 태그 테이블과 `tags` 컬럼은 만들지 않음). 태그 값 검증과 중복 제거는 서버에서 처리. 태그 목록은 6개(최고, 슬픔, 화남, 잘못함, 기쁨, 행복)를 서버 상수 또는 공통코드 `WEBTOON_TAG`(009, 010)로 정의(`행복`·`행복함`은 같은 태그, `산책`·`한강`은 예시 문구라 제외). 선택 개수 제한 없음. 단, 최종 UI의 일기 작성에는 태그 선택이 없다. 태그 목록은 공통코드에 수기로 입력해 서버가 내려 주기로 했고(2026-10-27 답변), 만화에 태그를 붙이는 방법은 확인 필요(5장 최종 UI 확인 사항 1번) |
| 3 | (DB 반영됨) **생성 유형·수정 제한·하루 한도 집계 기준이 없음** | `생성 건당 1회 수정`, `하루 2회`(AI 호출 기준) | `webtoon_generations`에 `kind`, `parent_id`, `target_cut`, `record_date`(기록 날짜, 만들기를 시작한 날), `ai_requested_at`(AI를 호출한 시각) 추가. 수정 1회는 `parent_id` 기준 `REVISION` 건수, 하루 2회는 `ai_requested_at`이 오늘(한국 시간)인 건수, 월 20회는 이번 달(한국 시간 1일 00:00부터)인 건수 |
| 4 | (DB 반영됨) **같은 날 만화 1개 규칙이 DB에 없음** (기록 날짜는 만들기를 시작한 날, 오늘만) | `기존 만화를 삭제하고 새 만화를 저장하시겠습니까?` | `webtoons`에 `(user_id, record_date)` 유니크. 삭제 방식이 소프트 삭제면 조건부 유니크 인덱스 |
| 5 | (DB 반영됨, 초안과 다름) **스토리와 만화 연결, 원본 사진이 없음** | `만화 추가`, `원본 사진(선택) 0/3`, `원본 사진 비공개` (개발 대상으로 확정) | `stories.webtoon_id`(FK), `original_image_urls`(jsonb, 최대 3), `hide_original`(boolean, 기본 true) 추가. 2026-10-27 DB에는 `webtoon_id`(NOT NULL)와 `source_image_urls`(jsonb)가 반영되었고 `original_image_urls`·`hide_original`은 없음 |
| 6 | (DB 반영됨, 권한 문제 있음) **앨범이 다대다가 아님** | 만화 1개를 여러 앨범에 넣을 수 있음(확정) | `album_webtoons(album_id, webtoon_id)` 유니크 신설, `webtoons.album_id` 제거. `Webtoon` 엔티티의 `album` 필드 수정 필요 |
| 7 | (DB 반영됨) 사용자당 반려동물 1마리가 DB에 없음 | 사용자당 1마리(확정) | `pets.user_id` 유니크 |
| 8 | (해결) 닉네임 출처 | 카카오 닉네임 사용 확정, 중복 허용. `users.nickname`은 NOT NULL, 길이 50 | 컬럼 추가는 필요 없음. 카카오 닉네임이 50자를 넘거나 비어 있을 때의 처리(자르기, 기본값)만 정함 |
| 9 | (DB 반영됨) **컷별 이미지 저장 위치가 없음** | 서버가 AI 결과(3컷 1장)를 3장으로 잘라 앱에 전달하고, 수정 화면은 컷 단위 | `webtoon_generations.result_cut_image_urls`(jsonb, 3개) 추가. 기존 `result_image_url`은 AI가 준 합성 원본 보관용. 컷 하나를 수정하면 해당 항목만 교체. 합성·컷 파일은 서버가 S3에 올림 (S3 가이드 5-2). `webtoons.image_url`에는 3컷 합성 이미지를 저장하고, 컷을 수정하면 서버가 다시 합성해서 교체 |
| 10 | (DB 반영됨) 만 14세 확인을 저장할 컬럼이 없음 | 약관 화면 `만 14세 이상입니다 (필수)` | `users.age_confirmed_at` 추가하거나 `terms_agreed_at`에 포함하는 정책 확정. 2026-10-27 DB에는 `users.age_agreed_at`으로 반영됨 |
| 11 | 삭제 정책 컬럼이 없음 | 만화 삭제, 회원 탈퇴(보류) | `deleted_at` 도입 여부 결정 |
| 12 | (DB 반영됨) 리프레시 토큰 저장소가 없음 | 로그인 유지 | DB 테이블 `refresh_tokens` 또는 토큰 무상태 방식 결정. 2026-10-27 DB에는 `users.refresh_token_hash`·`refresh_token_expires_at`(사용자당 토큰 1개)으로 반영됨 |
| 13 | **조회용 인덱스가 PK·유니크뿐** | 캘린더, 갤러리, 피드 | 아래 인덱스 제안 참고 |
| 14 | **알림 목록·알림 설정 3종·푸시 기기 토큰 저장소가 없음** (2026-10-27 개발 DB 조회 기준 알림 관련 테이블 없음) | 최종 UI의 알림 센터(좋아요·댓글·팔로잉), 알림 설정 3개 토글, `푸시알림 문서_1025` | `notifications(id, user_id, type, actor_id, story_id?, comment_id?, created_at)` 신설. 알림 설정은 `users`에 `like_notification_enabled`, `comment_notification_enabled`, `follow_notification_enabled`를 추가하거나 설정 테이블로 분리(기본값은 확인 필요). 푸시 기기 토큰 테이블(`device_tokens`). 푸시 문서를 읽은 뒤 확정 |
| 15 | 수정 결과(`수정 전`/`수정 후`) 선택을 저장할 곳이 없음 | 최종 UI의 `사용할 이미지를 선택해주세요` → `저장` | 수정 건(`kind = REVISION`)에 선택 결과를 저장하거나(예: `selected_choice`), `수정 후`를 골랐을 때만 원본 생성 건의 `result_cut_image_urls`와 `webtoons.image_url`을 갱신. 선택 전 상태(`SUCCEEDED`이지만 미적용)를 구분해야 함 |

**인덱스 제안 (조회 패턴 기준)**

| 테이블 | 인덱스 | 쓰이는 API | 반영 (2026-10-27) |
|---|---|---|---|
| webtoons | `(user_id, record_date)` 유니크, `(user_id, is_favorite)` | C-1, C-2, G-1, G-2 | 둘 다 있음 |
| album_webtoons (신설) | `(album_id, webtoon_id)` 유니크, `(webtoon_id)` | G-1~G-6 | 둘 다 있음 |
| stories | `(user_id, created_at)`, `(visibility, created_at)` | H-1, J-2 | **없음** |
| story_comments | `(story_id, created_at)` | 피드 댓글 수 집계 | **없음** (`parent_comment_id`도 인덱스 없음) |
| story_likes | `(story_id)` (유니크 인덱스로 일부 커버) | H-1, H-5 | 유니크 `(story_id, user_id)` 있음 |
| pets | `(user_id)` 유니크 | B-4, J-1 | 있음(`pets_user_id_key`) |
| webtoon_generations | `(user_id, created_at)`, `(parent_id)` | D-1, D-6, E-1 | `(user_id, created_at)`와 `idx_wg_user_ai_requested` 있음. `(parent_id)`는 수정 건만 대상인 부분 유니크 `uk_wg_one_revision_per_parent` |
| follows (신설) | `(following_id)` | H-2, J-3 | **없음** (`(follower_id, following_id)` 유니크만 있음) |
| users | `(created_at)` | H-2 (신규 사용자) | **없음** |
| notifications (신설) | `(user_id, created_at)` | M-1 | 테이블 없음 |

**SQL·엔티티 초안**: 위 변경은 `docs/sql/`에 번호별 SQL(001~014)과 엔티티 수정안(`ENTITY_수정안.md`)으로 정리했습니다. 공통코드 테이블은 4장 항목이 아니라 별도로 `009`, `010` SQL로 만들었습니다 (`docs/공통코드_정리.md`). 001~010 중 반영 여부는 위 "DB 반영 현황" 표를 보세요. `011_comment_existing_columns.sql`(기존 컬럼 코멘트), `012`(소유자 변경), `013`, `014`도 있습니다. 001~007, 013, 014는 DB에 이미 반영되어 있지만 제약·인덱스 이름이나 일부 컬럼이 초안과 다르므로(2026-10-27 조회), 이 SQL을 그대로 다시 실행하면 이미 있는 테이블·컬럼 때문에 실패합니다. 실행 전에 위 표와 대조하세요. 생성 유형 컬럼은 `type` 대신 `kind`로 정했습니다.

**DB 변경 적용 방식 (마이그레이션 도구를 도입하지 않는 경우)**

개발 DB 설정은 `ddl-auto: none`이라서 **엔티티만 고쳐서는 개발 DB가 바뀌지 않습니다.** 아래 순서를 권장합니다.

1. 엔티티를 수정합니다.
2. 같은 내용의 SQL을 `docs/sql/NNN_설명.sql` 형태로 저장소에 번호순으로 남깁니다. (예: `001_create_follows.sql`)
3. 담당자 한 명이 개발 DB에 순서대로 실행하고, 실행한 파일 번호를 공유합니다.
4. 로컬 H2는 엔티티대로 자동 생성되므로, 개발 DB와 구조가 어긋나지 않게 확인합니다.

`ddl-auto: update`는 컬럼 삭제나 제약 변경을 하지 못하고 공유 DB에서 위험해서 권장하지 않습니다. 팀이 커지거나 변경이 잦아지면 Flyway 도입을 다시 검토하세요.

---

## 5. 팀 답변과 남은 질문

### 답변 (2026-10-22)

| # | 질문 | 답변 | 반영 |
|---|---|---|---|
| 1 | 만화는 3컷인지 4컷인지 | **3컷** | `sourceImageUrls`는 3장. 온보딩 문구의 `4컷 만화`는 디자인 수정이 필요 |
| 2 | 비회원 둘러보기 동작 | 샘플 이미지 표시. 만화 생성하기는 로그인 유도. 스토리 피드만 비회원 공개, 쓰기·생성은 로그인 유도 | 1장 비회원 규칙, A장, H-1 |
| 3 | 닉네임 | 55번 레이아웃(이름 입력)의 이름, 닉네임 중복 허용, 카카오 닉네임은 사용하지 않음 | 중복 허용 반영. 55번 이름의 의미는 4차 답변으로 해결 |
| 4 | 감정과 상세 해시태그 | 같은 개념(태그). 나열된 태그만큼 선택 가능 | 다중 선택 태그 (4장 2번) |
| 5 | 수정 1회 제한 기준 | **생성 건당** | E-1, 4장 3번 |
| 6 | 반려동물 수 | **1마리** | B-3~B-5, 4장 7번 |
| 7 | 전체 공개 스토리 노출 위치, 추천·인기 기준 | 하단의 커뮤니티. 추천은 팔로워 10명 이상, 신규는 가입 7일 이내 | H-1, H-2. 인기 기준은 남은 질문 3 |
| 8 | 친구 관계 | 일단 팔로워(단방향). 변경될 수 있음 | H-4, 4장 1번 |
| 9 | 과거·미래 날짜로 생성 | **불가능** (오늘만 생성) | 기록 날짜는 만들기를 시작한 날(한국 시간). 화면은 오늘 외 날짜에서 생성 버튼을 숨기고, 서버는 D-1에서 날짜를 받지 않음 |
| 10 | 업로드 이미지 비율·크기 | 미정 | 남은 질문 4 |
| 11 | 만화 1개를 여러 앨범에 | **가능** | G-3, 4장 6번 (연결 테이블) |
| 12 | 원본 사진 비공개 | ~~개발 미대상~~ → 2차 답변에서 **개발 대상**으로 변경 | 아래 2차 답변 참고 |
| 13 | 알림 세부, 고객지원, 계정 관리 | 추후 결정 | A-3, K-2 보류, K-1은 단순 on/off |
| 14 | 추가 작업 화면(댓글 상세, 프로필 상세) | 디자인이 나오면 추후 개발 | H-6~H-10 보류 |
| 15 | 생성 한도 | 1계정당 하루 2회 (생성 후 1회 수정 가능, 생성 후 삭제하고 1회 생성 가능) | 1장 생성 한도, D장 |
| 16 | S3 구성 | 가이드 요청 | `docs/S3_이미지_업로드_가이드.md` |
| 17 | 마이그레이션 도구 | 도입하지 않음. 앞의 4장이 어디인지 문의 | 이 문서의 4장. 적용 방식은 4장 마지막 |

### 2차 답변 (2026-10-22)

| # | 1차 남은 질문 | 답변 | 반영 |
|---|---|---|---|
| 1 | 닉네임의 출처 | 추후 확인 → 4차 답변으로 해결 | 아래 4차 답변 참고 |
| 2 | 원본 사진 | 원본 사진 비공개 설정과 스토리의 `원본 사진(선택)` 모두 **개발 대상** | I-1, H-1, 4장 5번 복구 |
| 3 | 인기 기준 | 팔로워 10명 | H-2. 추천과 같은 조건이라 구분 확인 필요 (남은 질문 3) |
| 5 | 전체 공개 스토리 위치 | 하단 내비게이션의 커뮤니티 | H-1 |
| 6 | 하루 2회 차감 기준 | **이미지 생성 API를 호출한 건** 기준. 초기화는 한국 시간 00:00 | 1장, D장, 4장 3번 |
| 7 | AI 결과 형태 | 사진 3장을 받아 서버가 하나로 합쳐 한 번에 AI에 전달. 결과는 3컷 만화로 나오고, 서버가 한 컷씩 잘라 앱에 전달 | 1장, D-2, E-1, F-1, 4장 9번 |
| 8 | 태그 목록 | 디자인에 나온 목록 전체를 사용 | 1장 열거값, 4장 2번 |
| 9 | 비회원 샘플 이미지 | 앱에 내장. 서버 API가 효율적인지 조언 요청 | 서버 API 불필요 (아래 조언) |

**샘플 이미지: 앱 내장을 권장합니다.**

| 기준 | 앱 내장 | 서버 API |
|---|---|---|
| 첫 실행·오프라인 | 네트워크 없이 바로 표시 | 로딩 대기, 실패 시 빈 화면 처리 필요 |
| 서버 작업 | 없음 | API, 이미지 저장, 캐시 정책 필요 |
| 변경 | 앱 업데이트가 필요 | 앱 업데이트 없이 교체 가능 |
| 앱 용량 | 이미지만큼 증가(샘플 몇 장은 미미함) | 증가 없음 |

샘플은 거의 바뀌지 않는 정적 콘텐츠라서 내장이 더 단순하고 빠릅니다. 나중에 계절별 교체 같은 요구가 생기면 `GET /samples`를 그때 추가해도 앱과 서버 모두 변경이 작습니다.

### 3차 답변 (2026-10-22)

| # | 질문 | 답변 | 반영 |
|---|---|---|---|
| 2 | 비공개가 아닐 때 원본 사진은 누구에게 보이는지 | 스토리를 보는 사람에게 | H-1. 원본 비공개가 아니면 스토리를 보는 모든 사람에게 `originalImageUrls`를 내려줌 |
| 3 | 추천과 인기의 구분 | 문의 중 | H-2. 확정 전까지 추천 조건(팔로워 10명 이상)을 그대로 사용 |
| 4 | 이미지 비율·크기 제한 | 개발하면서 확정 예정 | 값을 설정으로 빼 두고 검증 |
| 5 | 커뮤니티의 전체 공개·친구 스토리 구분 | **친구 탭 왼쪽에 전체 탭 신설** | H-1 `scope`(`ALL`, `FRIENDS`). 디자인에는 아직 없음 |
| 6 | 홈·갤러리 썸네일 | **3컷 합성 이미지** | C-1, G-1 |
| 7 | `원본 이미지 변경 후 수정` | **해당 컷만** 다시 만듦 | E-1 |
| 8 | 태그 | `행복`과 `행복함`은 같은 태그, `산책`·`한강`은 예시 문구 | 태그 6개로 확정 (1장, 4장 2번) |
| 9 | 합성·자르기 | 합성은 세로로 3장. 3등분은 만화의 컷 프레임 기준. AI가 항상 같은 배치로 주는지는 테스트 예정 | 1장, S3 가이드 5-2 |

### 4차 답변 (2026-10-22)

| # | 질문 | 답변 | 반영 |
|---|---|---|---|
| 1 | 사용자 닉네임의 출처 | **사용자 이름을 입력받는 폼을 새로 만들 예정** | A-1 `nicknameSet`, 신규 `A-6`, 4장 8번 |
| 2 | 원본 사진 비공개 기본값 | **비공개가 기본값** | I-1 `hideOriginal` 기본 `true`, 4장 5번 |

### 5차 답변 (2026-10-22)

| # | 질문 | 답변 | 반영 |
|---|---|---|---|
| 10 | AI 모델과 사용자별 월 상한 | 모델은 `ChatGPT Image 2.5 Flare`, 호출 1회 약 25원(테스트 완료). **재생성 포함 월 20회** | 1장 생성 한도, D-1, D-6, E-1, 4장 3번, 비용 계산 |

### 6차 답변 (2026-10-23)

| # | 질문 | 답변 | 반영 |
|---|---|---|---|
| 1 | 사용자 닉네임의 출처 | **카카오 닉네임 사용으로 결정** (4차 답변의 이름 입력 폼은 만들지 않음) | A-1, A-4, A-6(보류), 4장 8번 |

### 최종 UI 확인 사항 (2026-10-27)

최종 UI(`1P_Final Version`)를 받은 스크린샷과 Figma 일부 화면으로 읽으며 새로 생긴 확인 사항입니다. 2026-10-27에 기획·디자인 쪽 답변을 받아 `답변`과 `상태` 열을 추가했습니다.

| # | 확인할 내용 | 근거 (최종 UI) | 답변 (2026-10-27) | 상태 | 영향 |
|---|---|---|---|---|---|
| 1 | 해시태그는 어디서 만드는가 (사용자 입력, 일기 문장에서 추출, AI 생성)? 감정 태그 6개(`WEBTOON_TAG`)는 계속 쓰는가? | W-04(`876:5377`)에 태그 선택이 없고, 홈·캘린더·상세에는 해시태그가 표시됨 | 지금은 해시태그 목록을 **공통코드에 사람이 직접 입력해 두고**, 서버가 그 목록을 앱에 내려 주는 방식으로 진행 | **일부 해결.** 태그 목록의 출처는 정해짐. 선택 화면이 없는 W-04에서 만화에 어떤 태그를 붙이는지는 답변에 없어 열림. `WEBTOON_TAG`의 값(현재 6개)을 디자인의 해시태그에 맞출지도 입력할 때 정해야 함 | D-4 `tags[]`, 4장 2번, 공통코드 `WEBTOON_TAG`, `webtoons.hashtags` |
| 2 | 홈 인사말 `코코님`은 반려동물 이름인가, 사용자 닉네임인가? | 마이페이지의 반려동물 이름이 `코코` | 사용자 이름은 카카오 닉네임을 가져와서 사용 | **해결.** 사용자 닉네임(`코코`는 샘플 이름) | A-4 |
| 3 | 웹툰 상세의 날짜 옆 편집 아이콘은 무엇을 수정하는가 (일기 문구, 기록 날짜)? | 웹툰 상세(`808:8352`) | 날짜 수정은 아님 | **해결.** 기록 날짜는 바뀌지 않음. 수정 대상은 일기 문구로 가정 | F-3, 기록 날짜 규칙 |
| 4 | 과거·미래 날짜를 골랐을 때 홈·캘린더의 빈 화면은? (생성 버튼 숨김, 안내 문구 등) | 최종 UI의 빈 화면에는 항상 `만화 생성하기` 버튼이 있음 | 임시 가정대로 진행 (생성 버튼 숨김) | **임시 확정.** 디자인이 나오면 다시 확인 | 기록 날짜 규칙(5장 9번) |
| 5 | `원본 이미지 변경 후 수정`에서 사진을 바꾸는 화면은? | 수정 시트(`808:8404`)에 두 옵션이 있으나 이후 화면(`808:8207`, `808:8239`)에 사진 교체 단계가 없음 | 만화를 생성할 당시의 원본 이미지를 선택한다 | **해결.** 새 사진을 올리지 않고, 생성할 때 올린 원본 이미지 중 하나를 고름. 이미지 선택 화면(`808:8207`)이 그 선택 화면으로 보임. E-1에서 `sourceImageUrl`을 삭제하고 서버가 부모 생성 건의 `source_image_urls`를 씀 | E-1 `cutIndex`, `sourceImageUrl`(삭제) |
| 6 | `수정 전`을 골라도 수정 1회와 하루·월 한도를 차감하는가? | `사용할 이미지를 선택해주세요` 화면(`808:8290`, `808:8321`) | 현재대로 (차감) | **해결** | E-1, E-2, 생성 한도 |
| 7 | W-04 입력란의 라벨이 W-01의 상황 설명과 같은데, 같은 값을 미리 채워 주는가? | W-04(`876:5377`)와 W-01(`876:5241`)의 라벨이 모두 `반려동물이 무엇을 하고 있나요?` | `876:5241`에서 입력한 설명이 `876:5377`에 그대로 나온다 | **해결.** W-01의 상황 설명(`prompt`)이 W-04 입력란에 그대로 채워짐. D-4 `content`를 생략하면 생성 건의 `prompt`를 씀. 입력란이므로 W-04에서 고칠 수 있다고 가정 | D-4 `content`, D-2 |
| 8 | 갤러리·앨범·커뮤니티·스토리·친구 화면이 최종 UI에 없다. 아직 디자인 전인가, 범위에서 빠졌는가? (하단 탭에는 있음) | 최종 UI 페이지 | 가정대로 (Draft 기준 유지) | **해결 (가정 확정)** | G·H·I·J |
| 9 | 알림: 푸시 문서(Notion)의 내용, 읽음 표시, 알림을 눌렀을 때의 이동, 알림 종류가 3가지뿐인가? | `푸시알림 문서_1025` | 현재는 읽음 표시 없이 | **일부 해결.** 읽음 표시는 만들지 않음. 푸시 문서 내용, 알림을 눌렀을 때의 이동, 종류는 열림 | M, K-1, 4장 14번 |
| 10 | 로그인·온보딩(A, B)의 최종 문구, 그림체 카드 이름, Figma 코멘트(`예빈`)의 내용 | 스크린샷 해상도가 낮아 읽지 못함 | 디자인 진행 중 | **열림.** 디자인이 끝난 뒤 다시 확인 | A, B, D |

### 남은 질문

| # | 질문 | 이유 |
|---|---|---|
| 1 | **(답변 완료: 카카오 닉네임 사용으로 결정)** 3번 답변의 **55번 레이아웃(`465:8439`)은 반려동물 이름·성별 입력 화면**입니다. 여기의 `이름`이 **사용자 닉네임**인지 **반려동물 이름**인지? 사용자 닉네임은 어디서 입력하거나 어떻게 정하는지? | 이름 입력 폼은 만들지 않음. 남은 확인: 카카오에서 닉네임을 바꾸면 앱에도 반영할지(로그인할 때마다 갱신할지) |
| 2 | (답변 완료) `원본 사진 비공개`의 기본값은 **비공개** | I-1 `hideOriginal` 기본 `true`. 비공개를 풀면 스토리를 보는 사람에게 보임 |
| 3 | **(문의 중)** `추천`과 `인기`가 모두 팔로워 10명 이상이면 같은 목록입니다. `인기`는 정렬(팔로워 많은 순)만 다른 것인지, 다른 기준이 있는지? | H-2 |
| 4 | 업로드 이미지 비율·크기 제한 | 개발하면서 확정 예정. 설정값으로 두고 업로드·생성 입력 검증에 사용 |
| 5 | (답변 완료) 친구 탭 왼쪽에 **전체 탭**을 신설 | H-1 `scope`. 디자인에는 아직 없음 |
| 6 | (답변 완료) 썸네일은 **3컷 합성 이미지** | C-1, G-1 응답 |
| 7 | (답변 완료) `원본 이미지 변경 후 수정`은 **해당 컷만** 다시 만듦 | E-1 |
| 8 | (답변 완료) `행복`과 `행복함`은 같은 태그, `산책`·`한강`은 예시 문구 | 태그 6개 확정. `행복`/`행복함` 표시 문구만 디자인에서 통일 필요 |
| 9 | AI가 항상 같은 배치로 3컷을 내주는지, 컷을 자르는 방법은? | 5번 시험에서 모두 일정(흰 띠 기준으로 자름). 추가 확인 필요. 자세한 내용은 [이미지_생성_파이프라인.md](이미지_생성_파이프라인.md) |

**개발 쪽에서 정해야 할 것**

| # | 항목 |
|---|---|
| 10 | **(모델 확정)** 이미지 생성 AI는 `ChatGPT Image 2.5 Flare`, 호출 1회 약 25원(팀 테스트 결과). 아래 비용 계산 참고. **사용자별 월 20회(재생성 포함) 확정.** 서비스 전체 월 예산 한도는 미확정 |
| 11 | S3 버킷과 업로드 권한 구성 (가이드 문서 참고) |
| 12 | AI API 키 보관 | 서버 환경변수로만 보관하고 저장소·앱에 넣지 않음. 모델·연동 상세는 [이미지_생성_파이프라인.md](이미지_생성_파이프라인.md) |

**AI 호출 비용 계산 (호출 1회 25원 기준, 팀 테스트 결과)**

| 상한 | 사용자 1명 최대 | 1,000명이 모두 상한까지 쓸 때 |
|---|---|---|
| **월 20회 (확정)** | 500원 | 50만 원 |
| 하루 2회만 (월 약 60회) | 1,500원 | 150만 원 |

입력 이미지 크기나 품질 설정에 따라 호출 1회 비용이 달라질 수 있어서, 실제 운영 설정으로 다시 측정한 값을 쓰는 것이 안전합니다. 서버 비용(EC2, RDS, S3)은 포함하지 않았습니다.

---

## 6. 구현 순서 제안

| 단계 | 범위 | API |
|---|---|---|
| 1 | 로그인·온보딩 | A-1, A-2, A-4, A-7, B-1~B-5, 업로드, (선택) L-1 |
| 2 | 만화 생성과 저장, 홈 | D-1~D-6, E-1, E-2, C-1, C-2, F-1 (4장 2~4, 9, 15번 먼저 결정) |
| 3 | 갤러리·앨범 | G-1~G-6, F-2~F-4 (4장 6번) |
| 4 | 커뮤니티 | 팔로우(H-4), 스토리(I-1), 피드(H-1), 좋아요(H-5), 탐색(H-2, H-3) |
| 5 | 마이페이지·설정·알림 | J-1~J-4, K-1, K-4, M-1, M-2 (M-1은 4단계의 좋아요·댓글·팔로우가 있어야 알림이 생김. 4장 14번) |
| 보류 | 댓글, 프로필 상세, 계정 관리, 고객지원 | H-6~H-10, A-3, K-2 |

1단계는 지금 테이블로 바로 시작할 수 있습니다. (종류·품종을 공통코드로 관리하면 009, 010 적용과 L-1 개발이 추가됩니다.) 2단계와 3단계가 필요로 하는 DB 변경(4장 2, 3, 4, 6, 9번)은 개발 DB에 반영되어 있습니다. 권한 문제(012)는 해결되었고, AI 결과 배치 테스트(남은 질문 9)로 자르기 방식을 확정해야 합니다. 4단계의 팔로우(H-4)와 스토리 작성(I-1)이 쓰는 테이블(`follows`, `stories`)은 개발 DB에 이미 있습니다.

### 6-2. 홈·캘린더, 앨범, 만화 생성 구현 순서 (2026-10-27)

**홈·캘린더 → 앨범 → 만화 생성** 순서를 권장합니다. 앞의 두 영역은 외부 연동 없이 DB 조회·저장만이라 빨리 끝나고, 만화 생성은 AI 키와 이미지 파이프라인이 필요해 가장 크기 때문입니다. 다만 만화 생성의 준비(OpenAI 키, 업로드 주소, 파이프라인 설계)는 앞의 두 단계와 병행해서 시작합니다.

| 순서 | 영역 | API (구현 순서) | 선행·주의 |
|---|---|---|---|
| 0 | 공통 준비 | L-1(구현됨, 2026-10-28), 테스트 데이터 | 테스트 데이터는 `docs/sql/seed_dev_test_data.sql`(사용자·반려동물·생성 건·만화 5개·앨범·스토리). 개발 DB에 실행 대기 중(B-3은 미구현, D-4는 아직 없음). 경로는 코드에 맞춰 `/api`로 정리함 |
| 1 | 홈·캘린더 (**구현됨, 2026-10-28**) | C-2 → C-1 → F-1 → F-3 | C-1은 `content`, `monthCount`, `totalCount` 포함. F-1은 `albumIds`, `linkedStoryCount` 포함. F-3은 일기 문구만 수정 |
| 2 | 앨범 (**구현됨, 2026-10-28**) | F-2 → G-1 → G-3 → G-2 → G-6 → G-4 → G-5 | 최종 UI 화면이 없어 Draft 기준. G-1의 즐겨찾기 조회가 F-2 뒤에 오도록 함. 앨범 삭제는 연결만 지우고 만화는 남김 |
| 3 | 만화 생성 (진행 중: B-2, D-6, D-1, D-2, D-3, D-4 구현됨, 2026-10-28) | B-2 → D-6 → D-1 → D-2 → D-3 → D-4 → F-4 → E-1 → E-2 | 선행: 이미지 파이프라인, `OPENAI_API_KEY`(서버 환경변수로만 설정하고 채팅·파일·커밋에 넣지 않음), 업로드용 주소(B-2 구현 완료. 버킷 `pettoon-dev-images`와 EC2 IAM 역할은 AWS에서 확인 필요, 가이드 9장), 테스트용 `pets` 행. D-4(교체)와 F-4(삭제)는 같은 삭제 서비스(스토리·S3·트랜잭션)를 공유. E-2는 4장 15번 결정 뒤 |
