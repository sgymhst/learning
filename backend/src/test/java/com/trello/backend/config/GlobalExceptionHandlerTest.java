package com.trello.backend.config;

import com.trello.backend.controller.BoardListController;
import com.trello.backend.controller.CardController;
import com.trello.backend.entity.BoardList;
import com.trello.backend.entity.Card;
import com.trello.backend.exception.InvalidRequestException;
import com.trello.backend.exception.ResourceNotFoundException;
import com.trello.backend.service.BoardListService;
import com.trello.backend.service.CardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 例外 → HTTP ステータスの振り分け（Issue #47）に対するテスト。
 *
 * 変更前は Exception.class 1本で全例外を 400 にしていたため、
 * 「正しいステータスで返ること」と「内部情報が漏れないこと」の両方を固定する。
 */
@WebMvcTest({CardController.class, BoardListController.class})
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CardService cardService;

    @MockitoBean
    private BoardListService boardListService;

    // ----- 404: 存在しないリソース -----

    @Test
    void 存在しないカードの更新は404を返す() throws Exception {
        when(cardService.updateCard(anyLong(), anyString(), any(), any()))
                .thenThrow(new ResourceNotFoundException("Card not found: 999"));

        mockMvc.perform(put("/api/cards/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Card not found: 999"));
    }

    @Test
    void 存在しないリストへのカード作成は404を返す() throws Exception {
        when(cardService.createCard(anyLong(), anyString(), any(), any()))
                .thenThrow(new ResourceNotFoundException("List not found: 999"));

        mockMvc.perform(post("/api/lists/999/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("List not found: 999"));
    }

    @Test
    void 存在しないカードの移動は404を返す() throws Exception {
        when(cardService.moveCard(anyLong(), anyLong(), anyInt()))
                .thenThrow(new ResourceNotFoundException("Card not found: 999"));

        mockMvc.perform(patch("/api/cards/999/move")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":1,\"targetPosition\":0}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void 存在しないカードの完了切替は404を返す() throws Exception {
        when(cardService.setCompleted(anyLong(), org.mockito.ArgumentMatchers.anyBoolean()))
                .thenThrow(new ResourceNotFoundException("Card not found: 999"));

        mockMvc.perform(patch("/api/cards/999/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"completed\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void 存在しないリストの更新は404を返す() throws Exception {
        when(boardListService.updateList(anyLong(), anyString()))
                .thenThrow(new ResourceNotFoundException("List not found: 999"));

        mockMvc.perform(put("/api/lists/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\"}"))
                .andExpect(status().isNotFound());
    }

    // ----- 400: データ状態と矛盾する入力 -----

    @Test
    void 移動先の位置が範囲外の場合は400でメッセージだけを返す() throws Exception {
        when(cardService.moveCard(anyLong(), anyLong(), anyInt()))
                .thenThrow(new InvalidRequestException("移動先の位置が範囲外です: targetPosition=9999, 移動先リストのカード件数=4"));

        mockMvc.perform(patch("/api/cards/1/move")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetListId\":2,\"targetPosition\":9999}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("移動先の位置が範囲外です")))
                .andExpect(jsonPath("$.exceptionClass").doesNotExist());
    }

    // ----- Spring 標準の例外を飲み込まない -----

    @Test
    void 未定義のメソッドは405を返す() throws Exception {
        // GET /api/cards/{id} は存在しない。以前は 400 に上書きされていた
        mockMvc.perform(get("/api/cards/1"))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void Content_Typeが不正な場合は415を返す() throws Exception {
        mockMvc.perform(post("/api/lists")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("title=x"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void JSONが壊れている場合は400を返す() throws Exception {
        mockMvc.perform(post("/api/lists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void パスパラメータの型が不一致の場合は400を返す() throws Exception {
        mockMvc.perform(put("/api/cards/abc")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"x\"}"))
                .andExpect(status().isBadRequest());
    }

    // ----- 500: 想定外の例外。内部情報を出さない -----

    @Test
    void 想定外の例外は500を返し内部情報を含まない() throws Exception {
        when(boardListService.getAllLists())
                .thenThrow(new IllegalStateException("secret internal detail com.trello.backend.entity.BoardList.title"));

        mockMvc.perform(get("/api/lists"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("サーバー内部でエラーが発生しました"))
                .andExpect(jsonPath("$.exceptionClass").doesNotExist())
                .andExpect(jsonPath("$.cause").doesNotExist())
                .andExpect(content().string(not(containsString("secret internal detail"))))
                .andExpect(content().string(not(containsString("com.trello"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))));
    }

    @Test
    void causeのメッセージがnullの例外でもハンドラ自身は落ちない() throws Exception {
        // 以前は e.getCause().getMessage() が null のとき Map.of が NPE を投げ、ハンドラ自身が壊れていた
        RuntimeException withNullMessageCause = new RuntimeException("outer", new RuntimeException((String) null));
        when(boardListService.getAllLists()).thenThrow(withNullMessageCause);

        mockMvc.perform(get("/api/lists"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("サーバー内部でエラーが発生しました"));
    }

    @Test
    void メッセージがnullの例外でもハンドラ自身は落ちない() throws Exception {
        when(boardListService.getAllLists()).thenThrow(new NullPointerException());

        mockMvc.perform(get("/api/lists"))
                .andExpect(status().isInternalServerError());
    }

    // ----- 201 Created + Location -----

    @Test
    void リスト作成は201とLocationヘッダを返す() throws Exception {
        BoardList list = new BoardList();
        list.setId(7L);
        list.setTitle("やること");
        when(boardListService.createList("やること")).thenReturn(list);

        mockMvc.perform(post("/api/lists")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"やること\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/lists/7"))
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    void カード作成は201とLocationヘッダを返す() throws Exception {
        BoardList list = new BoardList();
        list.setId(1L);
        Card card = new Card();
        card.setId(42L);
        card.setTitle("買い物");
        card.setList(list);
        when(cardService.createCard(anyLong(), anyString(), any(), any())).thenReturn(card);

        mockMvc.perform(post("/api/lists/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"買い物\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/cards/42"))
                .andExpect(jsonPath("$.id").value(42));
    }

    // ----- DELETE: 存在しない ID は 404（Issue #61）。存在する ID は 204 -----
    // 以前は冪等性のため 204 を返していたが、フロントのエラー通知（#52）が入ったため 404 にした。

    @Test
    void 存在しないカードの削除は404を返す() throws Exception {
        doThrow(new ResourceNotFoundException("Card not found: 999")).when(cardService).deleteCard(999L);

        mockMvc.perform(delete("/api/cards/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Card not found: 999"));
    }

    @Test
    void 存在しないリストの削除は404を返す() throws Exception {
        doThrow(new ResourceNotFoundException("List not found: 999")).when(boardListService).deleteList(999L);

        mockMvc.perform(delete("/api/lists/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("List not found: 999"));
    }

    @Test
    void 存在するカードの削除は204を返す() throws Exception {
        doNothing().when(cardService).deleteCard(1L);

        mockMvc.perform(delete("/api/cards/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void 存在するリストの削除は204を返す() throws Exception {
        doNothing().when(boardListService).deleteList(1L);

        mockMvc.perform(delete("/api/lists/1"))
                .andExpect(status().isNoContent());
    }
}
