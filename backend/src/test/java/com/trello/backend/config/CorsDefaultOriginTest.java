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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 何も設定しなければ、従来どおりローカル開発の画面（Vite）を許可する。 */
@WebMvcTest(BoardListController.class)
class CorsDefaultOriginTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BoardListService boardListService;

    @BeforeEach
    void setUp() {
        when(boardListService.createList(anyString())).thenReturn(new BoardList());
    }

    @Test
    void 未設定ならViteの開発サーバーを許可する() throws Exception {
        mockMvc.perform(post("/api/lists")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"todo\"}"))
                .andExpect(status().is2xxSuccessful());
    }
}
