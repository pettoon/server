package com.pettoon.backend.domain.webtoon.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import com.pettoon.backend.domain.webtoon.entity.WebtoonGeneration;
import com.pettoon.backend.global.storage.AfterCommitStorageCleaner;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 만화를 지울 때 어떤 파일을 지우는지 확인한다. 삭제 순서와 범위는 H2를 쓰는 WebtoonDeletionServiceTest가 보고,
 * 이 테스트는 DB 없이 파일 키 모으기만 본다. (EntityManager를 가짜로 대신한다)
 */
@SuppressWarnings("unchecked")
class WebtoonDeletionServiceFilesTest {

    private EntityManager entityManager;
    private AfterCommitStorageCleaner cleaner;
    private WebtoonDeletionService service;
    private List<WebtoonGeneration> revisions;

    @BeforeEach
    void setUp() {
        entityManager = mock(EntityManager.class);
        cleaner = mock(AfterCommitStorageCleaner.class);
        service = new WebtoonDeletionService(entityManager, cleaner);
        revisions = new ArrayList<>();

        TypedQuery<WebtoonGeneration> revisionQuery = mock(TypedQuery.class);
        when(entityManager.createQuery(contains("from WebtoonGeneration"), eq(WebtoonGeneration.class)))
                .thenReturn(revisionQuery);
        when(revisionQuery.setParameter(anyString(), any())).thenReturn(revisionQuery);
        when(revisionQuery.getResultList()).thenAnswer(invocation -> revisions);

        TypedQuery<Story> storyQuery = mock(TypedQuery.class);
        when(entityManager.createQuery(contains("from Story"), eq(Story.class))).thenReturn(storyQuery);
        when(storyQuery.setParameter(anyString(), any())).thenReturn(storyQuery);
        when(storyQuery.getResultList()).thenReturn(List.of());

        Query update = mock(Query.class);
        when(entityManager.createQuery(startsWith("delete"))).thenReturn(update);
        when(update.setParameter(anyString(), any())).thenReturn(update);
    }

    private Webtoon webtoon(String imageKey, String thumbnailKey, WebtoonGeneration generation) {
        Webtoon webtoon = mock(Webtoon.class);
        when(webtoon.getId()).thenReturn(31L);
        when(webtoon.getImageUrl()).thenReturn(imageKey);
        when(webtoon.getThumbnailKey()).thenReturn(thumbnailKey);
        when(webtoon.getGeneration()).thenReturn(generation);
        return webtoon;
    }

    private WebtoonGeneration generation(String resultKey, List<String> cutKeys, List<String> sourceKeys) {
        WebtoonGeneration generation = mock(WebtoonGeneration.class);
        when(generation.getId()).thenReturn(6L);
        when(generation.getResultImageUrl()).thenReturn(resultKey);
        when(generation.getResultCutImageUrls()).thenReturn(cutKeys);
        when(generation.getSourceImageUrls()).thenReturn(sourceKeys);
        return generation;
    }

    private Collection<String> deletedFiles() {
        ArgumentCaptor<Collection<String>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(cleaner).deleteAfterCommit(captor.capture());
        return captor.getValue();
    }

    @Test
    void 만화를_지우면_합성_이미지와_저장된_축소본을_함께_지운다() {
        WebtoonGeneration generation = generation("dev/w/6/merged.png",
                List.of("dev/w/6/cut-1.png", "dev/w/6/cut-2.png", "dev/w/6/cut-3.png"),
                List.of("dev/s/1.jpg", "dev/s/2.jpg", "dev/s/3.jpg"));
        Webtoon webtoon = webtoon("dev/w/6/merged.png", "dev/w/6/merged-thumb.jpg", generation);

        service.deleteWithStories(webtoon);

        assertThat(deletedFiles()).contains(
                "dev/w/6/merged.png", "dev/w/6/merged-thumb.jpg",
                "dev/w/6/cut-1.png", "dev/w/6/cut-2.png", "dev/w/6/cut-3.png",
                "dev/s/1.jpg", "dev/s/2.jpg", "dev/s/3.jpg");
    }

    @Test
    void 축소본_키가_비어_있어도_규칙으로_만든_축소본_키를_지운다() {
        WebtoonGeneration generation = generation("dev/w/6/merged.png", List.of(), List.of());
        Webtoon webtoon = webtoon("dev/w/6/merged.png", null, generation);

        service.deleteWithStories(webtoon);

        assertThat(deletedFiles()).contains("dev/w/6/merged.png", "dev/w/6/merged-thumb.jpg");
    }

    @Test
    void 컷과_원본_사진에는_축소본이_없으므로_축소본_키를_만들지_않는다() {
        WebtoonGeneration generation = generation("dev/w/6/merged.png",
                List.of("dev/w/6/cut-1.png"), List.of("dev/s/1.jpg"));
        Webtoon webtoon = webtoon("dev/w/6/merged.png", null, generation);

        service.deleteWithStories(webtoon);

        assertThat(deletedFiles())
                .doesNotContain("dev/w/6/cut-1-thumb.jpg", "dev/s/1-thumb.jpg");
    }

    @Test
    void 수정본을_적용해_이미지가_바뀐_만화는_현재_이미지의_축소본을_지운다() {
        // 컷 수정에서 수정 후를 골라 부모의 결과가 수정본(55번)의 파일로 바뀐 상태: 수정본 행도 같은 파일을 가리킨다
        WebtoonGeneration revision = generation("dev/w/55/merged.png", List.of("dev/w/55/cut-1.png"), List.of());
        revisions.add(revision);
        WebtoonGeneration generation = generation("dev/w/55/merged.png", List.of("dev/w/55/cut-1.png"), List.of());
        Webtoon webtoon = webtoon("dev/w/55/merged.png", "dev/w/55/merged-thumb.jpg", generation);

        service.deleteWithStories(webtoon);

        Collection<String> files = deletedFiles();
        assertThat(files).contains("dev/w/55/merged.png", "dev/w/55/merged-thumb.jpg");
        // 같은 키가 겹쳐도 한 번만 모인다
        assertThat(files.stream().filter("dev/w/55/merged-thumb.jpg"::equals).count()).isEqualTo(1);
    }

    @Test
    void 생성_건이_없는_만화도_이미지와_축소본을_지운다() {
        Webtoon webtoon = webtoon("dev/w/6/merged.png", "dev/w/6/merged-thumb.jpg", null);

        service.deleteWithStories(webtoon);

        assertThat(deletedFiles()).contains("dev/w/6/merged.png", "dev/w/6/merged-thumb.jpg");
    }
}
