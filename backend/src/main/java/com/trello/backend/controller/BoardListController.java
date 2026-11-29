package com.trello.backend.controller;

import com.trello.backend.dto.BoardListRequest;
import com.trello.backend.entity.BoardList;
import com.trello.backend.service.BoardListService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/lists")
public class BoardListController {

    private final BoardListService boardListService;

    public BoardListController(BoardListService boardListService) {
        this.boardListService = boardListService;
    }

    // GET /api/lists — 全リスト（カード含む）取得
    @GetMapping
    public List<BoardList> getAllLists() {
        return boardListService.getAllLists();
    }

    // POST /api/lists — リスト作成
    @PostMapping
    public BoardList createList(@RequestBody BoardListRequest request) {
        return boardListService.createList(request.getTitle());
    }

    // PUT /api/lists/{id} — リスト名更新
    @PutMapping("/{id}")
    public BoardList updateList(@PathVariable Long id, @RequestBody BoardListRequest request) {
        return boardListService.updateList(id, request.getTitle());
    }

    // DELETE /api/lists/{id} — リスト削除
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteList(@PathVariable Long id) {
        boardListService.deleteList(id);
        return ResponseEntity.noContent().build();
    }
}
