
package com.pettoon.backend.domain.story.dto;

import com.pettoon.backend.domain.story.entity.StoryVisibility;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.ConstraintViolation;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class StoryCreateRequestTest {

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
        StoryCreateRequest request = new StoryCreateRequest(
                12L,
                "가".repeat(101),
                StoryVisibility.PUBLIC,
                false
        );

        // when
        Set<ConstraintViolation<StoryCreateRequest>> violations =
                validator.validate(request);

        // then
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("content");
    }

    @Test
    void 공개_범위가_없으면_검증에_실패한다() {
        // given
        StoryCreateRequest request = new StoryCreateRequest(
                12L,
                "오늘은 초코랑 산책했어요!",
                null,
                false
        );

        // when
        Set<ConstraintViolation<StoryCreateRequest>> violations =
                validator.validate(request);

        // then
        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .contains("visibility");
    }
}
