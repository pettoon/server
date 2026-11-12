
package com.pettoon.backend.domain.story.dto;

import com.pettoon.backend.domain.story.entity.StoryVisibility;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StoryUpdateRequestTest {

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        validatorFactory.close();
    }

    @Test
    void 내용이_100자를_초과하면_검증에_실패한다() {
        // given
        StoryUpdateRequest request = new StoryUpdateRequest(
                "가".repeat(101),
                StoryVisibility.PUBLIC,
                null
        );

        // when
        Set<ConstraintViolation<StoryUpdateRequest>> violations =
                validator.validate(request);

        // then
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("content");
    }

    @Test
    void 내용이_100자면_검증에_성공한다() {
        // given
        StoryUpdateRequest request = new StoryUpdateRequest(
                "가".repeat(100),
                StoryVisibility.PUBLIC,
                null
        );

        // when
        Set<ConstraintViolation<StoryUpdateRequest>> violations =
                validator.validate(request);

        // then
        assertThat(violations).isEmpty();
    }

    @Test
    void 공개범위만_전달해도_검증에_성공한다() {
        // given
        StoryUpdateRequest request = new StoryUpdateRequest(
                "수정된 내용",
                StoryVisibility.FRIENDS,
                null
        );

        // when
        Set<ConstraintViolation<StoryUpdateRequest>> violations =
                validator.validate(request);

        // then
        assertThat(violations).isEmpty();
    }
}
