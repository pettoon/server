package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.common.entity.CommonCode;
import com.pettoon.backend.domain.common.repository.CommonCodeRepository;
import com.pettoon.backend.global.exception.CustomErrorCode;
import com.pettoon.backend.global.exception.CustomException;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 만화 생성에 쓸 그림체 문구를 정한다.
 *
 * <ol>
 *   <li>디자인 시험용 testPrompt가 있으면 그 값을 그대로 쓴다.</li>
 *   <li>없으면 공통코드 WEBTOON_STYLE에서 그 그림체의 option_value를 쓴다.</li>
 *   <li>모르는 그림체이거나 문구가 비어 있으면 기본 그림체(FLAT_COLOR)의 문구를 쓴다. 요청을 막지는 않는다.</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StylePromptResolver {

    static final String STYLE_GROUP = "WEBTOON_STYLE";
    static final String DEFAULT_STYLE = "FLAT_COLOR";

    private final CommonCodeRepository commonCodeRepository;

    public String resolve(String style, String testPrompt) {
        if (testPrompt != null && !testPrompt.isBlank()) {
            return testPrompt.trim();
        }
        return find(style).orElseGet(() -> {
            log.warn("그림체 문구가 없어 기본 그림체({})로 만듭니다. style={}", DEFAULT_STYLE, style);
            return find(DEFAULT_STYLE).orElseThrow(() -> {
                log.error("기본 그림체({})의 문구가 공통코드에 없습니다. common_codes.option_value를 확인하세요.", DEFAULT_STYLE);
                return new CustomException(CustomErrorCode.INTERNAL_SERVER_ERROR);
            });
        });
    }

    private Optional<String> find(String style) {
        return commonCodeRepository.findByGroupCodeAndCodeAndActiveTrue(STYLE_GROUP, style)
                .map(CommonCode::getOptionValue)
                .filter(prompt -> !prompt.isBlank())
                .map(String::trim);
    }
}
