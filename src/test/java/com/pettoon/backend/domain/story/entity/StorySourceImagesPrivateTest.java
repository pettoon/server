
package com.pettoon.backend.domain.story.entity;

import com.pettoon.backend.domain.user.entity.User;
import com.pettoon.backend.domain.webtoon.entity.Webtoon;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class StorySourceImagesPrivateTest {

    private final User user = mock(User.class);
    private final Webtoon webtoon = mock(Webtoon.class);

    @Test
    void 원본_사진은_기본적으로_공개된다() {
        Story story = Story.create(
                user,
                webtoon,
                "산책 일기",
                StoryVisibility.PUBLIC,
                false
        );

        assertThat(story.isSourceImagesPrivate()).isFalse();
    }

    @Test
    void 원본_사진을_비공개로_등록할_수_있다() {
        Story story = Story.create(
                user,
                webtoon,
                "산책 일기",
                StoryVisibility.PUBLIC,
                true
        );

        assertThat(story.isSourceImagesPrivate()).isTrue();
    }

    @Test
    void 원본_사진을_공개에서_비공개로_변경할_수_있다() {
        Story story = Story.create(
                user,
                webtoon,
                "산책 일기",
                StoryVisibility.PUBLIC,
                false
        );

        story.update(null, null, true);

        assertThat(story.isSourceImagesPrivate()).isTrue();
    }

    @Test
    void 원본_사진을_비공개에서_공개로_변경할_수_있다() {
        Story story = Story.create(
                user,
                webtoon,
                "산책 일기",
                StoryVisibility.PUBLIC,
                true
        );

        story.update(null, null, false);

        assertThat(story.isSourceImagesPrivate()).isFalse();
    }

    @Test
    void 원본_사진_설정이_null이면_기존_값을_유지한다() {
        Story story = Story.create(
                user,
                webtoon,
                "산책 일기",
                StoryVisibility.PUBLIC,
                true
        );

        story.update("수정된 일기", null, null);

        assertThat(story.isSourceImagesPrivate()).isTrue();
        assertThat(story.getContent()).isEqualTo("수정된 일기");
    }
}
