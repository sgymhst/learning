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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
}
