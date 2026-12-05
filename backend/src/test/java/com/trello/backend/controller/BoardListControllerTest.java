package com.trello.backend.controller;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import com.trello.backend.service.BoardListService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * リスト API のリクエスト検証（Issue #46）に対するテスト。
 *
 * 検証の目的は「不正な入力が Service / DB まで到達しないこと」なので、
 * ステータスとメッセージだけでなく verifyNoInteractions でサービス未到達も確認する。
 */
@WebMvcTest(BoardListController.class)
class BoardListControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BoardListService boardListService;

    private BoardList buildList(Long id, String title) {
        BoardList list = new BoardList();
        list.setId(id);
        list.setTitle(title);
        list.setPosition(0);
        return list;
    }

    @Test
    void createList_titleが無い場合は400でフィールドエラーを返す() throws Exception {
        mockMvc.perform(post("/api/lists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("入力内容に誤りがあります"))
                .andExpect(jsonPath("$.errors.title").value("リスト名は必須です"));

        verifyNoInteractions(boardListService);
    }

    @Test
    void createList_titleが空文字の場合は400を返す() throws Exception {
        mockMvc.perform(post("/api/lists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("リスト名は必須です"));

        verifyNoInteractions(boardListService);
    }

    @Test
    void createList_titleが空白のみの場合は400を返す() throws Exception {
        mockMvc.perform(post("/api/lists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("リスト名は必須です"));

        verifyNoInteractions(boardListService);
    }

    @Test
    void createList_titleが256文字の場合は400を返す() throws Exception {
        String tooLong = "a".repeat(256);

        mockMvc.perform(post("/api/lists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("リスト名は255文字以内で入力してください"));

        verifyNoInteractions(boardListService);
    }

    @Test
    void createList_titleが255文字の場合は受け付ける() throws Exception {
        String maxLength = "a".repeat(255);
        when(boardListService.createList(anyString())).thenReturn(buildList(1L, maxLength));

        mockMvc.perform(post("/api/lists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + maxLength + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value(maxLength));
    }

    @Test
    void createList_正常なtitleはサービスに渡りレスポンスを返す() throws Exception {
        when(boardListService.createList("やること")).thenReturn(buildList(1L, "やること"));

        mockMvc.perform(post("/api/lists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"やること\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("やること"));
    }

    @Test
    void updateList_titleが無い場合は400でフィールドエラーを返す() throws Exception {
        mockMvc.perform(put("/api/lists/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("リスト名は必須です"));

        verifyNoInteractions(boardListService);
    }

    @Test
    void updateList_titleが空白のみの場合は400を返す() throws Exception {
        mockMvc.perform(put("/api/lists/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("リスト名は必須です"));

        verifyNoInteractions(boardListService);
    }

    @Test
    void updateList_正常なtitleはサービスに渡る() throws Exception {
        when(boardListService.updateList(anyLong(), anyString())).thenReturn(buildList(1L, "変更後"));

        mockMvc.perform(put("/api/lists/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"変更後\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("変更後"));
    }

    // ----- Issue #49: GET /api/lists と DELETE /api/lists/{id} -----

    @Test
    void getAllLists_リストとカードを入れ子にして返す() throws Exception {
        BoardList todo = buildList(1L, "ToDo");
        Card card = new Card();
        card.setId(10L);
        card.setTitle("カードA");
        card.setPosition(0);
        card.setList(todo);
        todo.setCards(new java.util.ArrayList<>(List.of(card)));
        BoardList doing = buildList(2L, "Doing");
        when(boardListService.getAllLists()).thenReturn(List.of(todo, doing));

        mockMvc.perform(get("/api/lists"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].title").value("ToDo"))
                .andExpect(jsonPath("$[0].cards.length()").value(1))
                .andExpect(jsonPath("$[0].cards[0].title").value("カードA"))
                .andExpect(jsonPath("$[0].cards[0].listId").value(1))
                .andExpect(jsonPath("$[1].title").value("Doing"))
                .andExpect(jsonPath("$[1].cards").isEmpty());
    }

    @Test
    void getAllLists_リストが無ければ空配列を返す() throws Exception {
        when(boardListService.getAllLists()).thenReturn(List.of());

        mockMvc.perform(get("/api/lists"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void deleteList_指定したIDでサービスを呼び204を返す() throws Exception {
        mockMvc.perform(delete("/api/lists/7"))
                .andExpect(status().isNoContent());

        verify(boardListService).deleteList(7L);
    }
}
