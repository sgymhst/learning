package com.trello.backend.config;

import com.trello.backend.controller.BoardListController;
import com.trello.backend.entity.BoardList;
import com.trello.backend.service.BoardListService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 許可オリジンを設定で差し替えられること（Issue #83）。
 * デプロイ先では画面の URL が localhost ではないため、固定値だと書き込みがすべて 403 になる。
 */
@WebMvcTest(controllers = BoardListController.class,
        properties = "app.cors.allowed-origins=https://app.example.com")
class CorsConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BoardListService boardListService;

    @BeforeEach
    void setUp() {
        when(boardListService.createList(anyString())).thenReturn(new BoardList());
    }

    @Test
    void 設定したオリジンからの書き込みは許可する() throws Exception {
        mockMvc.perform(post("/api/lists")
                        .header(HttpHeaders.ORIGIN, "https://app.example.com")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"todo\"}"))
                .andExpect(status().is2xxSuccessful())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://app.example.com"));
    }

    @Test
    void 設定していないオリジンは拒否する() throws Exception {
        mockMvc.perform(post("/api/lists")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"todo\"}"))
                .andExpect(status().isForbidden());
    }
}
