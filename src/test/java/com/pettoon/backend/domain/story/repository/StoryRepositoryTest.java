package com.pettoon.backend.domain.story.repository;

import com.pettoon.backend.domain.story.entity.Story;
import com.pettoon.backend.support.JdbcTestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// local 프로파일(application-local.yaml)은 ddl-auto가 none이라, 인메모리 H2에 테이블이 생기도록 지정한다.
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class StoryRepositoryTest {

    @Autowired
    private StoryRepository storyRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long userId;
    private long otherUserId;
    private long webtoonId;
    private List<Long> myStoryIds;
    private long othersStoryId;

    @BeforeEach
    void setUp() {
        JdbcTestData data = new JdbcTestData(jdbcTemplate);
        data.ensureGenerationTable();
        userId = data.insertUser(900000001L);
        otherUserId = data.insertUser(900000002L);
        long petId = data.insertPet(userId);
        long otherPetId = data.insertPet(otherUserId);
        webtoonId = data.insertWebtoon(userId, petId, LocalDate.of(2026, 10, 28), "dev/w/m.png", false);
        long otherWebtoonId = data.insertWebtoon(otherUserId, otherPetId, LocalDate.of(2026, 10, 28), "dev/w/o.png", false);

        // 같은 웹툰으로 스토리 3개 (오래된 것부터)
        long s1 = data.insertStory(userId, webtoonId);
        long s2 = data.insertStory(userId, webtoonId);
        long s3 = data.insertStory(userId, webtoonId);
        myStoryIds = List.of(s1, s2, s3);
        othersStoryId = data.insertStory(otherUserId, otherWebtoonId);
    }

    @Test
    void 내_스토리를_최신순으로_읽고_웹툰_이미지를_함께_읽는다() {
        List<Story> stories = storyRepository.findByUser_IdOrderByIdDesc(userId, PageRequest.of(0, 10));

        assertThat(stories).extracting(Story::getId)
                .containsExactly(myStoryIds.get(2), myStoryIds.get(1), myStoryIds.get(0));
        assertThat(stories.get(0).getWebtoon().getImageUrl()).isEqualTo("dev/w/m.png");
    }

    @Test
    void 커서_뒤의_스토리만_읽는다() {
        List<Story> page = storyRepository.findByUser_IdAndIdLessThanOrderByIdDesc(
                userId, myStoryIds.get(2), PageRequest.of(0, 1));

        assertThat(page).extracting(Story::getId).containsExactly(myStoryIds.get(1));
    }

    @Test
    void 전체_피드는_전체_공개만_최신순으로_작성자와_만화를_함께_읽는다() {
        JdbcTestData data = new JdbcTestData(jdbcTemplate);
        long friendsOnly = data.insertStory(otherUserId, webtoonId, "FRIENDS");

        List<Story> feed = storyRepository.findPublicFeed(Long.MAX_VALUE, PageRequest.of(0, 10));

        assertThat(feed).extracting(Story::getId)
                .containsExactly(othersStoryId, myStoryIds.get(2), myStoryIds.get(1), myStoryIds.get(0))
                .doesNotContain(friendsOnly);
        assertThat(feed.get(1).getUser().getId()).isEqualTo(userId);
        assertThat(feed.get(1).getWebtoon().getImageUrl()).isEqualTo("dev/w/m.png");
    }

    @Test
    void 전체_피드는_커서_뒤만_읽고_크기만큼만_자른다() {
        List<Story> page = storyRepository.findPublicFeed(myStoryIds.get(2), PageRequest.of(0, 1));

        assertThat(page).extracting(Story::getId).containsExactly(myStoryIds.get(1));
    }

    @Test
    void 친구_피드는_내가_팔로우한_사람의_스토리만_공개_범위와_상관없이_읽는다() {
        JdbcTestData data = new JdbcTestData(jdbcTemplate);
        long thirdUserId = data.insertUser(900000003L);
        long thirdPetId = data.insertPet(thirdUserId);
        long thirdWebtoonId = data.insertWebtoon(thirdUserId, thirdPetId, LocalDate.of(2026, 10, 28), "dev/w/t.png", false);
        long thirdStory = data.insertStory(thirdUserId, thirdWebtoonId);
        long friendsOnly = data.insertStory(otherUserId, webtoonId, "FRIENDS");
        data.insertFollow(userId, otherUserId); // 나는 other만 팔로우한다

        List<Story> feed = storyRepository.findFriendFeed(userId, Long.MAX_VALUE, PageRequest.of(0, 10));

        assertThat(feed).extracting(Story::getId).containsExactly(friendsOnly, othersStoryId);
        assertThat(feed).extracting(Story::getId).doesNotContain(thirdStory)
                .doesNotContainAnyElementsOf(myStoryIds);

        List<Story> afterCursor = storyRepository.findFriendFeed(userId, friendsOnly, PageRequest.of(0, 10));
        assertThat(afterCursor).extracting(Story::getId).containsExactly(othersStoryId);
    }

    @Test
    void 팔로우한_사람이_없으면_친구_피드는_비어_있다() {
        assertThat(storyRepository.findFriendFeed(userId, Long.MAX_VALUE, PageRequest.of(0, 10))).isEmpty();
    }

    @Test
    void 작성자들의_반려동물을_읽는다() {
        assertThat(storyRepository.findPetsByUserIds(List.of(userId, otherUserId)))
                .extracting(pet -> pet.getUser().getId()).containsExactlyInAnyOrder(userId, otherUserId);
        assertThat(storyRepository.findPetsByUserIds(List.of(otherUserId)))
                .extracting(pet -> pet.getUser().getId()).containsExactly(otherUserId);
    }

    @Test
    void 개수와_소유자별_조회는_내_것만_다룬다() {
        assertThat(storyRepository.countByUser_Id(userId)).isEqualTo(3);
        assertThat(storyRepository.countByUser_Id(otherUserId)).isEqualTo(1);

        assertThat(storyRepository.findByIdAndUser_Id(myStoryIds.get(0), userId)).isPresent();
        assertThat(storyRepository.findByIdAndUser_Id(myStoryIds.get(0), otherUserId)).isEmpty();
        assertThat(storyRepository.findByIdAndUser_Id(othersStoryId, userId)).isEmpty();

        assertThat(storyRepository.findByIdInAndUser_Id(List.of(myStoryIds.get(0), othersStoryId), userId))
                .extracting(Story::getId).containsExactly(myStoryIds.get(0));
    }
}
