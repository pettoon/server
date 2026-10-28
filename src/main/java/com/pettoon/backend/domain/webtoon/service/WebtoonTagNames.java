package com.pettoon.backend.domain.webtoon.service;

import com.pettoon.backend.domain.common.entity.CommonCode;
import com.pettoon.backend.domain.common.repository.CommonCodeRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 만화에 저장한 해시태그 코드(WEBTOON_TAG)를 화면에 보여 줄 이름으로 바꾼다.
 * 앱은 만화 생성 화면에 들어갈 때 사용 중인 태그만 받으므로(2026-10-28 결정), 나중에 사용을 멈춘 태그도
 * 이름이 나오도록 서버가 바꿔 내려준다. 공통코드에 없는 값(예: 시험 데이터의 자유 문구)은 그대로 둔다.
 */
@Component
@RequiredArgsConstructor
public class WebtoonTagNames {

    static final String TAG_GROUP = "WEBTOON_TAG";

    private final CommonCodeRepository commonCodeRepository;

    /** 코드 → 이름 표. 목록 응답에서는 한 번만 읽어 여러 만화에 쓴다. */
    public Map<String, String> load() {
        return commonCodeRepository.findByGroupCode(TAG_GROUP).stream()
                .collect(Collectors.toMap(CommonCode::getCode, CommonCode::getCodeName, (first, second) -> first));
    }

    public static List<String> namesOf(List<String> codes, Map<String, String> names) {
        return codes.stream().map(code -> names.getOrDefault(code, code)).toList();
    }
}
