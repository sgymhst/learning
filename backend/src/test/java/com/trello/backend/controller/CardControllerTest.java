package com.trello.backend.controller;

import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import com.trello.backend.service.CardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CardController.class)
class CardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CardService cardService;

    private Card buildCard(Long id, String title, String memo) {
        BoardList list = new BoardList();
        list.setId(1L);

        Card card = new Card();
        card.setId(id);
        card.setTitle(title);
        card.setMemo(memo);
        card.setPosition(0);
        card.setList(list);
        return card;
    }

    @Test
    void completeCard_完了にするとcompletedがtrueで返る() throws Exception {
        Card card = buildCard(1L, "テストカード", "メモ内容");
        card.setCompleted(true);
        when(cardService.setCompleted(1L, true)).thenReturn(card);

        mockMvc.perform(patch("/api/cards/1/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));
    }

    @Test
    void completeCard_未完了に戻すとcompletedがfalseで返る() throws Exception {
        Card card = buildCard(1L, "テストカード", "メモ内容");
        when(cardService.setCompleted(1L, false)).thenReturn(card);

        mockMvc.perform(patch("/api/cards/1/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(false));
    }

    @Test
    void searchCards_キーワードにマッチするカードを返す() throws Exception {
        Card card = buildCard(1L, "テストカード", "メモ内容");
        when(cardService.searchCards("テスト")).thenReturn(List.of(card));

        mockMvc.perform(get("/api/cards/search").param("q", "テスト"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("テストカード"))
                .andExpect(jsonPath("$[0].memo").value("メモ内容"));
    }

    @Test
    void searchCards_結果なしの場合は空配列を返す() throws Exception {
        when(cardService.searchCards("存在しない")).thenReturn(List.of());

        mockMvc.perform(get("/api/cards/search").param("q", "存在しない"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void searchCards_qパラメータが空の場合は400を返す() throws Exception {
        mockMvc.perform(get("/api/cards/search").param("q", ""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchCards_qパラメータなしの場合は400を返す() throws Exception {
        mockMvc.perform(get("/api/cards/search"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchCards_qパラメータがスペースのみの場合は400を返す() throws Exception {
        mockMvc.perform(get("/api/cards/search").param("q", "   "))
                .andExpect(status().isBadRequest());
    }

    @Test
    void searchCards_複数のカードを返す() throws Exception {
        Card card1 = buildCard(1L, "春のタスク", "春のメモ");
        Card card2 = buildCard(2L, "春の計画", null);
        when(cardService.searchCards("春")).thenReturn(List.of(card1, card2));

        mockMvc.perform(get("/api/cards/search").param("q", "春"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("春のタスク"))
                .andExpect(jsonPath("$[1].title").value("春の計画"));
    }

    // ----- 以下、リクエスト検証（Issue #46）に対するテスト -----
    // 検証の目的は「不正な入力が Service / DB まで到達しないこと」なので、
    // ステータスとメッセージだけでなく verifyNoInteractions でサービス未到達も確認する。

    @Test
    void createCard_titleが無い場合は400でフィールドエラーを返す() throws Exception {
        mockMvc.perform(post("/api/lists/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("入力内容に誤りがあります"))
                .andExpect(jsonPath("$.errors.title").value("カードのタイトルは必須です"));

        verifyNoInteractions(cardService);
    }

    @Test
    void createCard_titleが空白のみの場合は400を返す() throws Exception {
        mockMvc.perform(post("/api/lists/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"   \",\"memo\":\"メモ\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("カードのタイトルは必須です"));

        verifyNoInteractions(cardService);
    }

    @Test
    void createCard_titleが256文字の場合は400を返す() throws Exception {
        String tooLong = "a".repeat(256);

        mockMvc.perform(post("/api/lists/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"" + tooLong + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("カードのタイトルは255文字以内で入力してください"));

        verifyNoInteractions(cardService);
    }

    @Test
    void createCard_memoがnullでも受け付ける() throws Exception {
        Card card = buildCard(1L, "買い物", null);
        when(cardService.createCard(anyLong(), anyString(), any(), any())).thenReturn(card);

        mockMvc.perform(post("/api/lists/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"買い物\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("買い物"));
    }

    @Test
    void updateCard_titleが無い場合は400を返す() throws Exception {
        mockMvc.perform(put("/api/cards/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memo\":\"メモだけ更新\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("カードのタイトルは必須です"));

        verifyNoInteractions(cardService);
    }

    @Test
    void updateCard_正常なtitleはサービスに渡る() throws Exception {
        Card card = buildCard(1L, "変更後", "メモ");
        when(cardService.updateCard(anyLong(), anyString(), any(), any())).thenReturn(card);

        mockMvc.perform(put("/api/cards/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"変更後\",\"memo\":\"メモ\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("変更後"));
    }

    @Test
    void moveCard_targetListIdがnullの場合は400を返す() throws Exception {
        mockMvc.perform(patch("/api/cards/1/move")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":null,\"targetPosition\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.targetListId").value("移動先リストIDは必須です"));

        verifyNoInteractions(cardService);
    }

    @Test
    void moveCard_targetPositionが負の場合は400を返す() throws Exception {
        mockMvc.perform(patch("/api/cards/1/move")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":2,\"targetPosition\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.targetPosition").value("移動先の位置は0以上で指定してください"));

        verifyNoInteractions(cardService);
    }

    @Test
    void moveCard_複数のフィールドが不正な場合は両方のエラーを返す() throws Exception {
        mockMvc.perform(patch("/api/cards/1/move")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":null,\"targetPosition\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.targetListId").value("移動先リストIDは必須です"))
                .andExpect(jsonPath("$.errors.targetPosition").value("移動先の位置は0以上で指定してください"))
                .andExpect(jsonPath("$.errors.length()").value(2));

        verifyNoInteractions(cardService);
    }

    @Test
    void moveCard_正常なリクエストはサービスに渡る() throws Exception {
        Card card = buildCard(1L, "テストカード", "メモ内容");
        when(cardService.moveCard(1L, 2L, 0)).thenReturn(card);

        mockMvc.perform(patch("/api/cards/1/move")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":2,\"targetPosition\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    // ----- Issue #49: GET /api/lists/{listId}/cards と DELETE /api/cards/{id} -----

    @Test
    void getCardsByListId_リストのカードを返す() throws Exception {
        Card card1 = buildCard(1L, "A", "メモA");
        Card card2 = buildCard(2L, "B", null);
        when(cardService.getCardsByListId(1L)).thenReturn(List.of(card1, card2));

        mockMvc.perform(get("/api/lists/1/cards"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("A"))
                .andExpect(jsonPath("$[0].memo").value("メモA"))
                .andExpect(jsonPath("$[0].listId").value(1))
                .andExpect(jsonPath("$[1].title").value("B"));
    }

    @Test
    void getCardsByListId_カードが無ければ空配列を返す() throws Exception {
        when(cardService.getCardsByListId(1L)).thenReturn(List.of());

        mockMvc.perform(get("/api/lists/1/cards"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void deleteCard_指定したIDでサービスを呼び204を返す() throws Exception {
        mockMvc.perform(delete("/api/cards/5"))
                .andExpect(status().isNoContent());

        verify(cardService).deleteCard(5L);
    }

    @Test
    void createCard_期限日を含めてサービスに渡す() throws Exception {
        Card card = buildCard(1L, "買い物", null);
        card.setDueDate(java.time.LocalDate.of(2026, 12, 31));
        when(cardService.createCard(anyLong(), anyString(), any(), any())).thenReturn(card);

        mockMvc.perform(post("/api/lists/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"買い物\",\"dueDate\":\"2026-12-31\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value("2026-12-31"));

        // #45: 期限日がコントローラで落とされず、サービスまで渡ること
        verify(cardService).createCard(1L, "買い物", null, java.time.LocalDate.of(2026, 12, 31));
    }
}
