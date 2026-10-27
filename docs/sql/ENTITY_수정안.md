# 엔티티 수정안

`docs/sql/` 의 SQL 001~009, 013, 014와 **같은 변경**을 JPA 엔티티로 옮긴 수정안입니다. (010은 초기 데이터, 011은 코멘트, 012는 소유자 변경이라 엔티티가 없습니다)

> **2026-10-26 현재 소스의 엔티티를 기준으로 이 문서를 갱신했습니다.** 이 문서의 엔티티는 모두 소스에 있습니다. 다만 SQL 001, 006, 007, 013, 014는 아직 DB에 실행하지 않았고 개발 DB는 `ddl-auto: none`이라서, 해당 엔티티(`Follow`, `Story`, `StoryComment`, `StoryCommentLike`, `Pet`, `User`, `Photo`, `Webtoon`의 `title`·`hashtags`)를 쓰는 쿼리는 SQL을 적용하기 전까지 실패합니다. 태그는 `TagCode` 열거형 없이 `List<String>`으로 두고 공통코드로 검증합니다.

기존 엔티티의 스타일을 따랐습니다: `BaseEntity` 상속, Lombok `@Getter`, `@NoArgsConstructor(access = PROTECTED)`, `IDENTITY` 키, JSON은 `@JdbcTypeCode(SqlTypes.JSON)`. 생성자·변경 메서드는 아직 없는 현재 구조에 맞춰 필드만 정의했습니다.

## 변경 요약

| 구분 | 대상 | 변경 | SQL |
|---|---|---|---|
| 신규 | `Follow` | 팔로우 관계 | 001 |
| (만들지 않음) | `TagCode`(열거) | 태그는 공통코드 `WEBTOON_TAG`와 비교해 저장하기로 결정(2026-10-23). 태그는 `webtoons.hashtags` jsonb 컬럼에 저장 (`tags` 컬럼은 만들지 않음, 2026-10-26) | 013 |
| 신규 | `AlbumWebtoon` | 앨범-만화 연결 | 003 |
| 수정 | `WebtoonGeneration` | `kind`(String), `parent`, `targetCut`, `recordDate`, `aiRequestedAt`, `resultCutImageUrls` | 004 |
| 수정 | `Webtoon` | `album` 제거, `title`·`hashtags`(태그 저장) 추가, 유니크 제약. 소스의 `tags` 필드는 제거 필요 | 003, 005, 008, 013 |
| 수정 | `Story` | `image_url` 제거, `webtoon`(필수)·`sourceImageUrls` 추가 | 006 |
| 수정 | `StoryComment` | `parentComment` 추가 (답글) | 006 |
| 신규 | `StoryCommentLike` | 댓글 좋아요 | 006 |
| 수정 | `Pet` | `user_id` 유니크 (`@OneToOne`) | 007 |
| 수정 | `User` | `email`, `introduction`, `ageAgreedAt`, `refreshTokenHash`, `refreshTokenExpiresAt` 추가, `neighborhood` 제거 | 007 |
| 신규 | `Photo` | 사용자의 반려동물 사진 | 014 |
| (만들지 않음) | `GenerationKind`(열거) | 생성 유형은 열거 없이 `String`(`kind`)으로 저장 | 004 |
| 신규 | `CommonCodeGroup`, `CommonCode` | 공통코드 그룹, 공통코드 | 009 |

## 1. 신규 엔티티

**`domain/follow/entity/Follow.java`**

```java
@Entity
@Table(
        name = "follows",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_follows_follower_following",
                columnNames = {"follower_id", "following_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Follow extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "follower_id", nullable = false)
    private User follower;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "following_id", nullable = false)
    private User following;
}
```

자기 자신을 팔로우하지 못하게 하는 규칙(`follower_id <> following_id`)은 DB CHECK에만 있으므로 서비스에서도 검사해야 합니다.

**`TagCode` 열거형은 만들지 않습니다.** (2026-10-23 결정) 앱이 보낸 태그 값을 공통코드 `WEBTOON_TAG`(010)의 사용 중인 코드와 비교해서 저장합니다. 태그는 별도 테이블이 아니라 `Webtoon`의 jsonb 컬럼 `hashtags`(`List<String>`)에 저장하므로 `WebtoonTag` 엔티티도 만들지 않습니다. ([공통코드_정리.md](../공통코드_정리.md) 6장)

**`domain/album/entity/AlbumWebtoon.java`**

```java
@Entity
@Table(
        name = "album_webtoons",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_album_webtoons_album_webtoon",
                columnNames = {"album_id", "webtoon_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlbumWebtoon extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "album_id", nullable = false)
    private Album album;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "webtoon_id", nullable = false)
    private Webtoon webtoon;
}
```

**`domain/common/entity/CommonCodeGroup.java`, `CommonCode.java`** (009)

```java
@Entity
@Table(
        name = "common_code_groups",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_common_code_groups_group_code",
                columnNames = "group_code"
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommonCodeGroup extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_code", nullable = false, length = 30)
    private String groupCode;      // 예: PET_SPECIES

    @Column(name = "group_name", nullable = false, length = 50)
    private String groupName;      // 예: 반려동물 종류

    @Column(name = "description", length = 200)
    private String description;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
```

```java
@Entity
@Table(
        name = "common_codes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_common_codes_group_code",
                columnNames = {"group_code", "code"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommonCode extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_code", nullable = false, length = 30)
    private String groupCode;      // common_code_groups.group_code (연관관계 없이 값만 보관)

    @Column(name = "code", nullable = false, length = 30)
    private String code;           // 다른 테이블에 저장되는 값. 예: DOG

    @Column(name = "code_name", nullable = false, length = 50)
    private String codeName;       // 표시명. 예: 강아지

    @Column(name = "description", length = 200)
    private String description;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}
```

필드 이름은 `active`로 두고 컬럼은 `is_active`로 매핑했습니다. (조회 메서드 이름이 `findByActiveTrue...`가 되도록) 그룹과 코드를 연관관계로 잇지 않고 `groupCode` 문자열만 둔 이유는, 사용 중인 코드를 한 번에 읽어 그룹별로 메모리에 두고 `isValid(groupCode, code)`처럼 값을 검증하는 데 쓰는 읽기 위주 데이터라서 연관 로딩이 필요 없기 때문입니다. 코드를 바꾼 뒤에는 이 캐시를 갱신해야 합니다. ([공통코드_정리.md](../공통코드_정리.md) 6장)

**`domain/story/entity/StoryCommentLike.java`** (006)

```java
@Entity
@Table(
        name = "story_comment_likes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_story_comment_likes_comment_user",
                columnNames = {"comment_id", "user_id"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StoryCommentLike extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id", nullable = false)
    private StoryComment comment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
}
```

**`domain/photo/entity/Photo.java`** (014)

```java
@Entity
@Table(name = "photos")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Photo extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @Column(name = "image_url", nullable = false, columnDefinition = "TEXT")
    private String imageUrl;
}
```

## 2. 기존 엔티티 수정

**`WebtoonGeneration`** — 필드 추가 (`kind`는 열거가 아니라 `String`)

`GenerationKind` 열거는 만들지 않았고, 값(`CREATE`, `REGENERATE`, `REVISION`)은 서비스에서 검증합니다. `REGENERATE`는 전체 재생성을 없애서 현재 API는 사용하지 않지만 DB 제약에는 남아 있습니다.

```java
// WebtoonGeneration 에 추가
// CREATE(처음 생성), REGENERATE(재생성), REVISION(컷 수정)
@Column(name = "kind", nullable = false, length = 20)
private String kind = "CREATE";

@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "parent_id")
private WebtoonGeneration parent;

@Column(name = "target_cut")
private Integer targetCut;                 // 수정한 컷(1~3), REVISION 일 때만

@Column(name = "record_date")
private LocalDate recordDate;              // 만들기를 시작한 날(한국 시간). D-4 저장 시 웹툰의 기록 날짜로 씀

@Column(name = "ai_requested_at")
private LocalDateTime aiRequestedAt;       // AI를 실제로 호출한 시각 (한도 집계 기준)

@JdbcTypeCode(SqlTypes.JSON)
@Column(name = "result_cut_image_urls")
private List<String> resultCutImageUrls;   // 서버가 컷 프레임 기준으로 자른 3장
```

필요한 import: `java.time.LocalDate`, `java.time.LocalDateTime`. 기존 `resultImageUrl`은 **3컷 합성 이미지**를 보관하는 용도로 의미를 유지합니다.

**`Webtoon`** — `album`·`tags` 제거, `title`·`hashtags` 추가, 유니크 제약

```java
@Table(
        name = "webtoons",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_webtoons_user_record_date",
                columnNames = {"user_id", "record_date"}
        )
)
```

```java
// 제거 (import Album 도 함께 제거)
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "album_id")
private Album album;

// 제거: tags (소스에 있으나 DB에 만들지 않기로 함. hashtags를 씀)
// @JdbcTypeCode(SqlTypes.JSON)
// @Column(name = "tags", nullable = false)
// private List<String> tags = new ArrayList<>();

// 추가 (013)
@Column(name = "title", length = 200)
private String title;

@JdbcTypeCode(SqlTypes.JSON)
@Column(name = "hashtags")
private List<String> hashtags;                                   // 태그 저장. 공통코드 WEBTOON_TAG 코드 (013 헤더 참고)
```

필요한 import: `org.hibernate.annotations.JdbcTypeCode`, `org.hibernate.type.SqlTypes`, `java.util.ArrayList`, `java.util.List`. 필요한 import는 위와 같고, 태그 값은 서비스에서 공통코드 `WEBTOON_TAG`의 사용 중인 코드와 비교하고 중복을 제거해서 저장하며, 수정할 때는 목록 전체를 교체합니다. `imageUrl`은 **3컷 합성 이미지**(목록·썸네일용)이고, 컷별 이미지는 연결된 `WebtoonGeneration.resultCutImageUrls`에서 읽습니다. 컷 수정 시 서버가 합성 이미지를 다시 만들어 `imageUrl`을 교체해야 합니다.

**`Story`** — `image_url` 제거, 필드 추가

```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "webtoon_id", nullable = false)   // 필수. 삭제 규칙 없음(NO ACTION)
private Webtoon webtoon;

@JdbcTypeCode(SqlTypes.JSON)
@Column(name = "source_image_urls", nullable = false)
private List<String> sourceImageUrls = new ArrayList<>();   // 원본 사진, 최대 3장
```

필요한 import: `org.hibernate.annotations.JdbcTypeCode`, `org.hibernate.type.SqlTypes`, `java.util.ArrayList`, `java.util.List`. 이전 안의 `originalImageUrls`, `hideOriginal`은 소스에 없습니다. 원본 사진 비공개(`hide_original`) 처리 방식은 확인이 필요합니다. (006 헤더)

**`StoryComment`** — 답글

```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "parent_comment_id")      // 답글일 때만. 부모가 삭제되면 답글도 삭제 (ON DELETE CASCADE)
private StoryComment parentComment;
```

**`User`** — 프로필·동의·리프레시 토큰 (007)

```java
@Column(name = "email", length = 255)
private String email;

@Column(name = "introduction", length = 100)
private String introduction;                 // 한 줄 소개

@Column(name = "age_agreed_at")
private LocalDateTime ageAgreedAt;           // 만 14세 이상 확인

@Column(name = "refresh_token_hash", length = 255)
private String refreshTokenHash;

@Column(name = "refresh_token_expires_at")
private LocalDateTime refreshTokenExpiresAt;
```

`neighborhood` 필드는 소스에서 빠졌습니다. DB 컬럼은 지우지 않고 남겨 둡니다. (007 헤더)

**`Pet`** — `user_id` 유니크 (사용자당 1마리). 소스는 `@ManyToOne` 대신 `@OneToOne`과 `unique = true`를 씁니다.

```java
@OneToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "user_id", nullable = false, unique = true)
private User user;
```

## 3. 엔티티만으로는 표현되지 않는 것

아래는 SQL에만 있습니다. 로컬 H2와 테스트 DB에는 생기지 않으므로 **서비스 코드에서도 검사**하세요.

| 규칙 | SQL | 코드에서 할 일 |
|---|---|---|
| 자기 자신 팔로우 금지 | `ck_follows_not_self` | 팔로우 요청 시 `follower == following` 검사 |
| 생성 유형 값 | `ck_wg_kind` | `kind`가 `String`이라 서비스에서 `CREATE`, `REGENERATE`, `REVISION`만 허용 |
| 수정은 부모와 대상 컷 필요 | `ck_wg_revision_fields` | `REVISION` 생성 시 `parent`, `targetCut` 필수 |
| 대상 컷 1~3, 컷 이미지 3개 | `ck_wg_target_cut`, `ck_wg_cut_urls` | 값 범위 검증 |
| **생성 건당 수정 1회** | `uk_wg_one_revision_per_parent` (부분 유니크) | 수정 요청 전에 같은 `parent`의 성공·진행 중 `REVISION` 존재 여부 확인 |
| 원본 사진 최대 3장 | `ck_stories_source_max3` | 요청 검증 |
| 공개 범위 값 | `ck_stories_visibility` | 열거값 검증 |
| 태그 값 검증·중복 방지 | `ck_webtoons_hashtags_array` (배열인지만 검사) | 공통코드 `WEBTOON_TAG`의 사용 중인 코드와 비교, 중복 제거 |
| 스토리가 있는 만화 삭제 | `fk_stories_webtoon` (삭제 규칙 없음) | 같은 날 만화 교체(`replaceExisting`)에서는 스토리를 함께 삭제하기로 결정(2026-10-27). DB가 지워 주지 않으므로 서비스가 `story_comment_likes` → `story_comments`(답글 먼저) → `story_likes` → `stories` → `webtoons` 순서로 한 트랜잭션에서 지움 |
| 부모 댓글 삭제 시 답글 삭제 | `ON DELETE CASCADE` (`fk_story_comments_parent`) | 댓글 삭제 시 답글도 함께 삭제됨을 가정하고 조회 |
| 공통코드의 그룹 존재 | `fk_common_codes_group` | 코드 등록 시 그룹이 있는지 확인. 엔티티는 연관관계 없이 `groupCode` 문자열만 가짐 |
| 그룹·코드 형식 | `ck_common_code_groups_format`, `ck_common_codes_format` | 등록 시 영문 대문자로 시작하고 대문자·숫자·밑줄만 허용 |

공통코드 초기 데이터(010)도 H2에는 들어가지 않습니다. 코드 검증을 쓰는 테스트는 테스트 안에서 코드를 직접 넣으세요.

## 4. 적용할 때 순서

1. SQL 001~007, 013, 014를 개발 DB에 실행한다. (README 참고)
2. 위 엔티티를 소스에 반영하고, 로컬 H2 테스트와 빌드를 확인한다.
3. 반영한 코드를 배포한다.
4. 마지막으로 SQL 008(`album_id` 삭제)을 실행한다.

개발 DB는 `ddl-auto: none`이라서, 1번을 하지 않고 엔티티만 배포하면 컬럼이 없어서 조회가 실패합니다. 반대로 1번 후 2~3번 전에는 기존 코드가 새 컬럼을 모르지만 그대로 동작합니다. (새 컬럼은 NULL 허용이거나 기본값이 있고, 새 테이블은 기존 코드가 쓰지 않음)

공통코드(009, 010)는 위 순서와 독립입니다. `CommonCode`를 조회하는 코드를 배포하기 전에 009 → 010을 먼저 적용하세요.
