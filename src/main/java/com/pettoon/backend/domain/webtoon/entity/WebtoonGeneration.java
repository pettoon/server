
package com.pettoon.backend.domain.webtoon.entity;

import com.pettoon.backend.domain.pet.entity.Pet;
import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.global.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "webtoon_generations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WebtoonGeneration extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @Column(name = "prompt", length = 100)
    private String prompt;

    @Column(name = "style", nullable = false, length = 30)
    private String style;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "source_image_urls", nullable = false, columnDefinition = "jsonb")
    private List<String> sourceImageUrls;

    @Column(name = "status", nullable = false, length = 20)
    private String status;

    @Column(name = "result_image_url", columnDefinition = "TEXT")
    private String resultImageUrl;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    // CREATE(처음 생성), REGENERATE(재생성), REVISION(컷 수정)
    @Column(name = "kind", nullable = false, length = 20)
    private String kind = "CREATE";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private WebtoonGeneration parent;

    // 수정한 컷 번호(1~3). REVISION 일 때만 사용
    @Column(name = "target_cut")
    private Integer targetCut;

    // 만들기를 시작한 날(한국 시간). 저장(D-4) 때 웹툰의 기록 날짜로 씀
    @Column(name = "record_date")
    private LocalDate recordDate;

    // AI API를 실제로 호출한 시각. NULL이 아닌 건만 하루·월 한도에 포함
    @Column(name = "ai_requested_at")
    private LocalDateTime aiRequestedAt;

    // 서버가 3컷 결과를 프레임 기준으로 자른 이미지 3개
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "result_cut_image_urls")
    private List<String> resultCutImageUrls;

    public static final String PROCESSING = "PROCESSING";
    public static final String SUCCEEDED = "SUCCEEDED";
    public static final String FAILED = "FAILED";
    public static final String CANCELED = "CANCELED";
    public static final String KIND_CREATE = "CREATE";
    public static final String KIND_REVISION = "REVISION";

    /** 처음 생성(CREATE) 건. 이미지 생성 API를 호출하기 직전에 만들며 ai_requested_at이 한도에 포함된다. */
    public static WebtoonGeneration create(User user, Pet pet, String prompt, String style,
                                           List<String> sourceImageKeys, LocalDate recordDate,
                                           LocalDateTime aiRequestedAt) {
        WebtoonGeneration generation = new WebtoonGeneration();
        generation.user = user;
        generation.pet = pet;
        generation.prompt = prompt;
        generation.style = style;
        generation.sourceImageUrls = sourceImageKeys;
        generation.status = PROCESSING;
        generation.kind = "CREATE";
        generation.recordDate = recordDate;
        generation.aiRequestedAt = aiRequestedAt;
        return generation;
    }

    /**
     * 컷 수정(E-1) 건. 부모 생성 건당 1건만 만들 수 있다. 사용자·반려동물·그림체·기록 날짜는 부모를 따르고,
     * 원본 사진은 부모의 것을 쓰므로 source_image_urls는 빈 목록으로 둔다.
     */
    public static WebtoonGeneration createRevision(WebtoonGeneration parent, int targetCut, String prompt,
                                                   LocalDateTime aiRequestedAt) {
        return createRevision(parent, targetCut, prompt, aiRequestedAt, null);
    }

    /**
     * 원본 이미지 변경 수정에서 새 사진을 올린 경우. 새 사진의 키를 source_image_urls에 한 개 담아 두었다가,
     * 수정 후(E-2)를 고르면 부모의 그 컷 원본 사진을 이 사진으로 바꾸고, 수정 전을 고르면 지운다.
     */
    public static WebtoonGeneration createRevision(WebtoonGeneration parent, int targetCut, String prompt,
                                                   LocalDateTime aiRequestedAt, String newSourceImageKey) {
        WebtoonGeneration revision = new WebtoonGeneration();
        revision.user = parent.user;
        revision.pet = parent.pet;
        revision.parent = parent;
        revision.targetCut = targetCut;
        revision.prompt = prompt;
        revision.style = parent.style;
        revision.sourceImageUrls = new java.util.ArrayList<>();
        if (newSourceImageKey != null) {
            revision.sourceImageUrls.add(newSourceImageKey);
        }
        revision.status = PROCESSING;
        revision.kind = KIND_REVISION;
        revision.recordDate = parent.recordDate;
        revision.aiRequestedAt = aiRequestedAt;
        return revision;
    }

    /** 컷 수정(E-2)에서 수정 후를 골랐을 때, 이 생성 건의 결과를 수정본의 합성 이미지와 컷으로 바꾼다. */
    public void replaceResult(String mergedKey, List<String> cutKeys) {
        this.resultImageUrl = mergedKey;
        this.resultCutImageUrls = new java.util.ArrayList<>(cutKeys);
    }

    /** 컷 수정(E-2)에서 수정 후를 골랐을 때, 그 컷(1~3)의 원본 사진을 새 사진으로 바꾼다. 부모(처음 생성 건)에서 쓴다. */
    public void replaceSourceImage(int cutIndex, String newSourceImageKey) {
        List<String> replaced = new java.util.ArrayList<>(sourceImageUrls);
        replaced.set(cutIndex - 1, newSourceImageKey);
        this.sourceImageUrls = replaced;
    }

    /** 수정 건이 새로 올린 사진을 갖고 있는지. 원본 이미지 변경 수정에서 새 사진을 보낸 경우다. */
    public boolean hasNewSourceImage() {
        return isRevision() && sourceImageUrls != null && !sourceImageUrls.isEmpty();
    }

    /** 새 사진의 주인이 부모로 넘어갔을 때 수정 건에서는 비운다. 한 파일을 두 행이 가리키지 않게 한다. */
    public void clearSourceImages() {
        this.sourceImageUrls = new java.util.ArrayList<>();
    }

    public boolean isRevision() {
        return KIND_REVISION.equals(kind);
    }

    public boolean isProcessing() {
        return PROCESSING.equals(status);
    }

    public void markSucceeded(String resultImageKey, List<String> cutImageKeys) {
        this.status = SUCCEEDED;
        this.resultImageUrl = resultImageKey;
        this.resultCutImageUrls = cutImageKeys;
        this.errorMessage = null;
    }

    public void markFailed(String errorMessage) {
        this.status = FAILED;
        this.errorMessage = errorMessage;
    }

    /**
     * 만화를 지울 때 S3에서 파일도 지우므로, 이 행(한도 집계용으로 남김)이 지운 파일을 가리키지 않게 비운다.
     * source_image_urls는 NOT NULL이라 빈 목록으로 둔다.
     */
    public void clearFiles() {
        this.resultImageUrl = null;
        this.resultCutImageUrls = null;
        this.sourceImageUrls = new java.util.ArrayList<>();
    }

    public boolean isCanceled() {
        return CANCELED.equals(status);
    }

    public void markCanceled() {
        this.status = CANCELED;
    }

    /** 이미지 생성 API를 호출하지 못하고 끝난 건은 한도에서 뺀다. */
    public void clearAiRequest() {
        this.aiRequestedAt = null;
    }
}
