# DB 변경 SQL 초안

`docs/API_화면별_목록.md` 4장의 DB 변경(001~008)과 [공통코드 정리](../공통코드_정리.md)의 공통코드 테이블(009, 010)을 번호순 SQL로 정리한 초안입니다.

> **이 SQL은 아직 어떤 DB에도 실행하지 않았고, PostgreSQL에서 문법을 검증하지도 않았습니다.** 개발 DB에 실행하기 전에 아래 "실행 전 확인"을 하고, 한 파일씩 결과를 확인하면서 진행하세요.

## 021번부터는 Flyway가 자동으로 적용합니다

개발서버(dev 프로파일)는 시작할 때 `src/main/resources/db/migration`의 새 마이그레이션을 **자동으로 적용**합니다. 아래 001~020번은 Flyway 도입 전에 손으로 적용한 기록이고, 개발 DB는 이미 020번까지 반영되어 있습니다. (Flyway는 처음 시작할 때 `flyway_schema_history` 이력 테이블을 만들고 기존 DB를 20번으로 기록한 뒤 21번부터 적용합니다. 설정은 `application-dev.yaml`의 `spring.flyway`)

- 새 DB 변경은 **`V22__설명.sql`처럼 번호를 이어서** `db/migration`에 파일로 추가합니다. 이 폴더가 SQL의 원본이라 `docs/sql`에 같은 파일을 또 두지 않습니다.
- **이미 적용된 파일은 고치지 마세요.** 내용(체크섬)이 달라지면 서버가 시작되지 않습니다. 고치려면 새 번호로 추가하세요.
- 한 파일이 한 트랜잭션이라 중간에 실패하면 모두 취소되지만, 서버는 시작되지 않습니다. develop에 머지하기 전에 SQL이 맞는지 확인하세요.
- 로컬(H2)과 테스트는 Flyway를 끄고 엔티티대로 테이블을 만듭니다. 그래서 마이그레이션 SQL은 PostgreSQL에서만 실제로 실행됩니다.
- `local` 프로파일은 개발 DB를 가리키지만 Flyway를 켜지 않습니다. 새 마이그레이션이 들어간 코드를 로컬에서 돌리려면 개발서버에 먼저 배포되어 있어야 합니다.

## 파일 목록

| 번호 | 파일 | 내용 | 문서 4장 |
|---|---|---|---|
| 001 | `001_create_follows.sql` | 팔로우 테이블 (단방향, 자기 자신 팔로우 금지) | 1번 |
| 002 | `002_alter_webtoons_add_tags.sql` | **적용하지 않음** (`webtoons.hashtags`를 쓰기로 결정, 013번). 기록용 | 2번 |
| 003 | `003_create_album_webtoons.sql` | 앨범-만화 다대다 연결 테이블, 기존 `album_id` 값 복사 | 6번 |
| 004 | `004_alter_webtoon_generations.sql` | 생성 유형(`kind`), 부모 생성 건, 대상 컷, 기록 날짜(`record_date`), AI 호출 시각, 컷별 이미지, 수정 1회 유니크 | 3번, 4번, 9번 |
| 005 | `005_alter_webtoons_constraints.sql` | `(user_id, record_date)` 유니크, 즐겨찾기 인덱스 | 4번, 13번 |
| 006 | `006_alter_stories.sql` | 만화 연결(필수), 원본 사진(최대 3, `source_image_urls`), `image_url` 삭제, 댓글 답글, 댓글 좋아요 테이블, 공개 범위 검증, 인덱스 | 5번, 13번 |
| 007 | `007_alter_pets_users.sql` | 사용자당 반려동물 1마리, 신규 사용자 인덱스, 사용자 프로필·만 14세 확인·리프레시 토큰 컬럼 | 7번, 10번, 12번, 13번 |
| 008 | `008_drop_webtoons_album_id.sql` | `webtoons.album_id` 삭제. **코드 반영 뒤에, 조건을 확인한 뒤** | 6번 |
| 009 | `009_create_common_codes.sql` | 공통코드 테이블 2개 (그룹, 코드). 선택 | [공통코드 정리](../공통코드_정리.md) |
| 010 | `010_insert_common_codes.sql` | 공통코드 초기 데이터 (7개 그룹, 33개 코드). 009 다음에 | [공통코드 정리](../공통코드_정리.md) |
| 011 | `011_comment_existing_columns.sql` | 기존 컬럼에 코멘트 추가 | - |
| 012 | `012_change_owner_to_pettoon_dev.sql` | `pettoon_admin`이 만든 테이블 3개(`album_webtoons`, `common_code_groups`, `common_codes`)의 소유자를 `pettoon_dev`로 변경 | 권한 문제 |

| 013 | `013_alter_webtoons_title_hashtags.sql` | `webtoons.title`, `webtoons.hashtags` (엔티티 반영. 태그는 `hashtags`에 저장) | - |
| 014 | `014_create_photos.sql` | 사진 테이블 (`Photo` 엔티티) | - |
| 015 | `015_insert_webtoon_tags_walk_hangang.sql` | 만화 태그 `WALK`(산책), `HANGANG`(한강) 추가. 개발 DB 반영(2026-10-28) | [공통코드 정리](../공통코드_정리.md) |
| 016 | `016_create_stories_user_index.sql` | `stories (user_id, created_at DESC)` 인덱스. 개발 DB 반영(2026-10-28, 사용자 승인) | - |
| 017 | `017_reorder_webtoon_styles.sql` | 그림체 카드 순서를 라인아트, 플랫 컬러, 행동 의인화로(`sort_order`). 개발 DB 반영(2026-10-28) | [공통코드 정리](../공통코드_정리.md) |
| 018 | `018_alter_albums_add_cover_webtoon.sql` | `albums.cover_webtoon_id`(앨범 표지로 지정한 만화, 만화 삭제 시 비워짐). **개발 DB 미반영. 이 SQL을 먼저 실행한 뒤 표지 기능이 들어간 JAR를 배포** | G-4 |
| 019 | `019_alter_common_codes_add_option_value.sql` | `common_codes.option_value`(그림체별 이미지 생성 문구) 추가와 그림체 3개의 문구. 개발 DB 반영(2026-11-05, 사용자 승인). **이 컬럼을 읽는 JAR보다 먼저 실행** | D-1, L-1 |
| 020 | `020_alter_common_codes_option_value_text.sql` | `common_codes.option_value`를 varchar(1000)에서 text로 확장(디자인팀 7천자 프롬프트용). 개발 DB 반영 확인(2026-11-14 읽기 전용 조회로 `option_value`가 text임을 확인) | D-1, L-1 |
| 021 | **Flyway** `src/main/resources/db/migration/V21__add_thumbnail_key_to_webtoons_and_pets.sql` | `webtoons.thumbnail_key`, `pets.profile_thumbnail_key`(목록용 축소본 키, NULL 허용). **서버가 시작될 때 자동 적용(수동 실행 불필요)** | [S3 가이드 11장](../S3_이미지_업로드_가이드.md) |
| 022 | **Flyway** `src/main/resources/db/migration/V22__add_source_image_columns_to_stories.sql` | `stories.source_image_urls`(jsonb, 기본 `[]`), `stories.source_images_private`(boolean, 기본 `false`). 006의 `source_image_urls`가 개발 DB에 빠져 있어 스토리 저장·조회가 실패했던 것을 고침(2026-11-17). 이미 직접 만든 DB에서도 실패하지 않음. **서버가 시작될 때 자동 적용** | I-1, J-2 |
| - | `seed_dev_test_data.sql` | 개발 DB 테스트 데이터(홈·캘린더·앨범·만화 생성 시험용). 번호 SQL이 아니라 필요할 때만 실행 | - |

엔티티 코드는 [ENTITY_수정안.md](ENTITY_수정안.md)에 있습니다. SQL과 엔티티는 **같은 변경**이므로 함께 반영해야 합니다.

**이미지 생성·갤러리 범위만 먼저 적용하려면** 003, 004, 005, 007, 013만 골라서 [적용_순서_생성_갤러리.md](적용_순서_생성_갤러리.md)의 순서와 확인 쿼리를 따르세요. 기존 컬럼으로 구현 가능한 범위와, 파일별 필수·권장 구분은 같은 문서 1-2장에 있습니다.

## 실행 순서와 의존 관계

- 001~007은 서로 독립적이라 순서대로 실행하면 됩니다. (003은 `albums`, `webtoons`, 006은 `webtoons`가 이미 있어야 함)
- **008은 001~007 다음, 코드 반영 뒤에** 실행합니다. Webtoon 엔티티에서 `album` 필드를 뺀 코드가 배포된 뒤에 실행하세요.
- 009, 010(공통코드)은 001~008과 **독립**이라 언제 실행해도 됩니다. 010은 반드시 009 뒤에 실행하고, 공통코드를 읽는 코드를 배포하기 전에 둘 다 적용해 두세요.
- 각 파일은 `BEGIN`~`COMMIT`으로 감싸져 있어서, 중간에 오류가 나면 해당 파일의 변경은 모두 취소됩니다. 오류가 나면 `ROLLBACK;`을 실행하고 원인을 고친 뒤 다시 실행하세요.

## 실행 전 확인

1. **실행 계정**: 기존 테이블은 모두 `pettoon_dev`가 소유하고 있습니다. 같은 계정으로 실행해야 새 테이블의 소유자가 일관됩니다. 마스터 계정으로 실행하면 소유자가 달라져서 앱 계정이 접근하지 못할 수 있습니다.
2. **데이터 확인**: 005, 007번 파일에는 사전 확인용 SELECT가 주석으로 들어 있습니다. 현재 개발 DB는 모든 테이블이 0건이지만, 실행 시점에는 데이터가 있을 수 있습니다.
3. **백업**: 데이터가 쌓인 뒤에는 변경 전에 RDS 스냅샷을 만들어 두세요.
4. **다른 개발자 계정 권한**: 새 테이블은 `pettoon_rw` 같은 역할에 자동으로 권한이 부여되지 않습니다. 팀원이 조회해야 하면 새 테이블마다 권한을 따로 줘야 합니다.
   ```sql
   GRANT SELECT, INSERT, UPDATE, DELETE ON follows, album_webtoons TO pettoon_rw;
   ```

## 알아 둘 점

**시간대 (중요)**: 시각 컬럼은 `timestamp without time zone`이라 **앱 서버(JVM)의 시간대 그대로** 저장됩니다. 개발서버(EC2, Ubuntu)의 기본 시간대는 보통 UTC입니다. 하루·월 한도 집계(한국 시간 00:00, 매월 1일 00:00)가 맞으려면 아래 중 하나가 필요합니다.
- 서버 앱의 시간대를 한국 시간으로 고정 (예: 서비스 파일에 `Environment=TZ=Asia/Seoul` 또는 JVM 옵션 `-Duser.timezone=Asia/Seoul`)
- 또는 시각을 UTC로 저장하고, 앱이 한국 시간 경계를 UTC로 바꿔서 조회

한도 집계는 SQL의 `now()`보다 **앱이 경계 시각을 계산해서 파라미터로 넘기는 방식**을 권장합니다.

**로컬 H2와의 차이**: 로컬(`local` 프로파일이 H2일 때)과 테스트는 엔티티대로 테이블이 자동 생성됩니다. 아래는 SQL에만 있고 H2에는 생기지 않습니다.
- CHECK 제약 (`kind`, `target_cut`, 원본 사진 3장 제한, 공개 범위 등)
- 부분 유니크 인덱스 (`uk_wg_one_revision_per_parent`)
- `ON DELETE CASCADE`

그래서 이 규칙들은 **앱 코드에서도 검사**해야 하고, 개발 DB에서만 DB가 한 번 더 막아 줍니다.

**컬럼 이름**: 문서 4장에서 `type`으로 적었던 생성 유형 컬럼은 `kind`로 정했습니다. (예약어 가능성, 자바 `GenerationType`과의 이름 충돌을 피하기 위함)

**가정이 들어간 부분 (확정 필요)**
- 수정 1회 제한은 **실패·중단된 수정을 제외**하고 셉니다. (004번의 부분 유니크 인덱스 조건)
- 스토리의 `webtoon_id`는 엔티티대로 NOT NULL이고 삭제 규칙이 없어서, 스토리가 있는 만화는 삭제할 수 없습니다. 같은 날 만화 교체 때는 스토리를 함께 삭제하기로 결정했습니다(2026-10-27). 서비스 코드가 순서대로 지우고, 만화 삭제(F-4)도 같은 규칙을 씁니다. (006번)
- 태그는 `webtoons.hashtags`에 저장하고 `webtoons.tags`(002번)는 만들지 않습니다. `hashtags`에 태그 코드를 넣는지 자유 입력 해시태그를 넣는지 팀원에게 확인이 필요합니다. (013번)
- 원본 사진 비공개(`hide_original`)는 엔티티에서 빠져서 SQL에서도 뺐습니다. 개발 대상이면 다시 추가해야 합니다. (006번)
- 태그 코드 이름(`BEST` 등)은 제안입니다. (010번, 013번)
- 공통코드 초기 값도 제안입니다. 강아지 품종 3개(웰시코기, 골든 리트리버, 사모예드)와 `OTHER`의 표시명은 디자인 확인이 필요합니다. 태그는 공통코드와 비교해 저장하고 그림체는 서버가 검증하지 않기로 결정했습니다. (010번, [공통코드 정리](../공통코드_정리.md) 9장)

## 이번 초안에 포함하지 않은 것

아직 결정되지 않아서 SQL을 만들지 않았습니다.

| 항목 | 이유 |
|---|---|
| `deleted_at` (소프트 삭제) | 삭제 정책 미결정 (4장 11번). 도입하면 005번 유니크 제약을 부분 인덱스로 바꿔야 함 |
| `users.neighborhood` 삭제 | 엔티티에서는 빠졌지만 컬럼 삭제는 기능 폐기가 확정된 뒤에 함 (007번 헤더) |

만 14세 확인(`users.age_agreed_at`)과 리프레시 토큰(`users.refresh_token_hash`, `refresh_token_expires_at`)은 엔티티가 `users` 컬럼으로 정해서 007번에 넣었습니다.
| 인기·추천 관련 | 추천과 인기의 구분 문의 중 |
| 알림 종류 공통코드 | 알림 세부 화면이 확정되지 않음 ([공통코드 정리](../공통코드_정리.md) 4장). 약관 항목은 공통코드를 만들지 않기로 결정함 (2026-10-28, 같은 문서 5장) |

## 적용 기록

SQL을 실행할 때마다 아래 표에 기록하세요.

| 번호 | 실행일 | 실행자 | 환경 | 결과 |
|---|---|---|---|---|
| 001 | | | | |
| 002 | | | | |
| 003 | | | | |
| 004 | | | | |
| 005 | | | | |
| 006 | | | | |
| 007 | | | | |
| 008 | | | | |
| 009 | | | | |
| 010 | | | | |
| 011 | | | | |
| 012 | | | | |
| 013 | | | | |
| 014 | | | | |
