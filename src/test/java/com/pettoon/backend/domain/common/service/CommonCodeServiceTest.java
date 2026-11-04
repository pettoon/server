package com.pettoon.backend.domain.common.service;

import com.pettoon.backend.domain.common.dto.CommonCodeListResponse;
import com.pettoon.backend.domain.common.entity.CommonCode;
import com.pettoon.backend.domain.common.entity.CommonCodeGroup;
import com.pettoon.backend.domain.common.repository.CommonCodeGroupRepository;
import com.pettoon.backend.domain.common.repository.CommonCodeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CommonCodeServiceTest {

    @Mock
    private CommonCodeGroupRepository commonCodeGroupRepository;

    @Mock
    private CommonCodeRepository commonCodeRepository;

    @InjectMocks
    private CommonCodeService commonCodeService;

    @Test
    void groups를_생략하면_사용_중인_모든_그룹을_코드와_함께_돌려준다() {
        when(commonCodeGroupRepository.findByActiveTrueOrderByIdAsc()).thenReturn(List.of(
                group("PET_SPECIES", "반려동물 종류"),
                group("PET_GENDER", "반려동물 성별")
        ));
        when(commonCodeRepository.findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(
                List.of("PET_SPECIES", "PET_GENDER")
        )).thenReturn(List.of(
                code("PET_GENDER", "FEMALE", "여자", 1),
                code("PET_GENDER", "MALE", "남자", 2),
                code("PET_SPECIES", "DOG", "강아지", 1)
        ));

        CommonCodeListResponse response = commonCodeService.getCodes(null);

        assertThat(response.groups()).hasSize(2);
        assertThat(response.groups().get(0).groupCode()).isEqualTo("PET_SPECIES");
        assertThat(response.groups().get(0).groupName()).isEqualTo("반려동물 종류");
        assertThat(response.groups().get(0).codes())
                .extracting("code", "name", "sortOrder")
                .containsExactly(tuple("DOG", "강아지", 1));
        assertThat(response.groups().get(1).codes())
                .extracting("code")
                .containsExactly("FEMALE", "MALE");
    }

    @Test
    void groups를_지정하면_공백과_중복을_정리해서_그_그룹만_조회한다() {
        when(commonCodeGroupRepository.findByActiveTrueAndGroupCodeInOrderByIdAsc(
                List.of("PET_SPECIES", "WEBTOON_STYLE")
        )).thenReturn(List.of(group("PET_SPECIES", "반려동물 종류")));
        when(commonCodeRepository.findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(
                List.of("PET_SPECIES")
        )).thenReturn(List.of(code("PET_SPECIES", "DOG", "강아지", 1)));

        CommonCodeListResponse response = commonCodeService.getCodes(
                List.of(" PET_SPECIES", "WEBTOON_STYLE ", "PET_SPECIES", " ")
        );

        // 사용 중이 아니거나 없는 그룹(WEBTOON_STYLE)은 결과에서 빠진다
        assertThat(response.groups()).extracting("groupCode").containsExactly("PET_SPECIES");
        verify(commonCodeGroupRepository, never()).findByActiveTrueOrderByIdAsc();
    }

    @Test
    void 사용_중인_그룹이_없으면_코드는_조회하지_않고_빈_목록을_돌려준다() {
        when(commonCodeGroupRepository.findByActiveTrueOrderByIdAsc()).thenReturn(List.of());

        CommonCodeListResponse response = commonCodeService.getCodes(List.of());

        assertThat(response.groups()).isEmpty();
        verify(commonCodeRepository, never())
                .findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(anyCollection());
    }

    @Test
    void 코드가_하나도_없는_그룹은_빈_코드_목록으로_돌려준다() {
        when(commonCodeGroupRepository.findByActiveTrueOrderByIdAsc())
                .thenReturn(List.of(group("EMPTY_GROUP", "빈 그룹")));
        when(commonCodeRepository.findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(
                List.of("EMPTY_GROUP")
        )).thenReturn(List.of());

        CommonCodeListResponse response = commonCodeService.getCodes(null);

        assertThat(response.groups()).hasSize(1);
        assertThat(response.groups().get(0).codes()).isEmpty();
    }

    @Test
    void 그림체_코드는_AI_문구를_prompt로_돌려주고_나머지_코드는_null이다() {
        when(commonCodeGroupRepository.findByActiveTrueAndGroupCodeInOrderByIdAsc(List.of("WEBTOON_STYLE", "PET_GENDER")))
                .thenReturn(List.of(group("WEBTOON_STYLE", "만화 그림체"), group("PET_GENDER", "반려동물 성별")));
        CommonCode lineArt = code("WEBTOON_STYLE", "LINE_ART", "라인아트", 1);
        ReflectionTestUtils.setField(lineArt, "optionValue", "Crude scribble doodle style.");
        when(commonCodeRepository.findByActiveTrueAndGroupCodeInOrderByGroupCodeAscSortOrderAscIdAsc(
                List.of("WEBTOON_STYLE", "PET_GENDER")
        )).thenReturn(List.of(code("PET_GENDER", "MALE", "남자", 1), lineArt));

        CommonCodeListResponse response = commonCodeService.getCodes(List.of("WEBTOON_STYLE", "PET_GENDER"));

        assertThat(response.groups().get(0).codes())
                .extracting("code", "optionValue")
                .containsExactly(tuple("LINE_ART", "Crude scribble doodle style."));
        assertThat(response.groups().get(1).codes())
                .extracting("code", "optionValue")
                .containsExactly(tuple("MALE", null));
    }

    private CommonCodeGroup group(String groupCode, String groupName) {
        CommonCodeGroup group = BeanUtils.instantiateClass(CommonCodeGroup.class);
        ReflectionTestUtils.setField(group, "groupCode", groupCode);
        ReflectionTestUtils.setField(group, "groupName", groupName);
        return group;
    }

    private CommonCode code(String groupCode, String code, String codeName, int sortOrder) {
        CommonCode commonCode = BeanUtils.instantiateClass(CommonCode.class);
        ReflectionTestUtils.setField(commonCode, "groupCode", groupCode);
        ReflectionTestUtils.setField(commonCode, "code", code);
        ReflectionTestUtils.setField(commonCode, "codeName", codeName);
        ReflectionTestUtils.setField(commonCode, "sortOrder", sortOrder);
        return commonCode;
    }
}
