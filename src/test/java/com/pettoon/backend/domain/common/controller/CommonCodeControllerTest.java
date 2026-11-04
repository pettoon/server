package com.pettoon.backend.domain.common.controller;

import com.pettoon.backend.domain.common.dto.CommonCodeGroupResponse;
import com.pettoon.backend.domain.common.dto.CommonCodeItemResponse;
import com.pettoon.backend.domain.common.dto.CommonCodeListResponse;
import com.pettoon.backend.domain.common.service.CommonCodeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class CommonCodeControllerTest {

    @Mock
    private CommonCodeService commonCodeService;

    @InjectMocks
    private CommonCodeController commonCodeController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(commonCodeController).build();
    }

    @Test
    void groups_쉼표_목록을_나눠서_서비스에_전달하고_BaseResponse로_감싼다() throws Exception {
        when(commonCodeService.getCodes(List.of("PET_SPECIES", "PET_GENDER")))
                .thenReturn(new CommonCodeListResponse(List.of(
                        new CommonCodeGroupResponse("PET_SPECIES", "반려동물 종류", List.of(
                                new CommonCodeItemResponse("DOG", "강아지", null, 1, null)
                        ))
                )));

        mockMvc.perform(get("/api/common-codes").param("groups", "PET_SPECIES,PET_GENDER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.groups[0].groupCode").value("PET_SPECIES"))
                .andExpect(jsonPath("$.data.groups[0].codes[0].code").value("DOG"))
                .andExpect(jsonPath("$.data.groups[0].codes[0].name").value("강아지"))
                .andExpect(jsonPath("$.data.groups[0].codes[0].sortOrder").value(1));

        verify(commonCodeService).getCodes(List.of("PET_SPECIES", "PET_GENDER"));
    }

    @Test
    void groups를_생략하면_null을_전달한다() throws Exception {
        when(commonCodeService.getCodes(null)).thenReturn(new CommonCodeListResponse(List.of()));

        mockMvc.perform(get("/api/common-codes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.groups").isEmpty());

        verify(commonCodeService).getCodes(null);
    }
}
