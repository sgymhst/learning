package com.trello.backend.controller;

import com.trello.backend.dto.BoardListRequest;
import com.trello.backend.dto.BoardListResponse;
import com.trello.backend.service.BoardListService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/lists")
public class BoardListController {

    private final BoardListService boardListService;

    public BoardListController(BoardListService boardListService) {
        this.boardListService = boardListService;
    }

    @GetMapping
    public List<BoardListResponse> getAllLists() {
        return boardListService.getAllLists().stream()
                .map(BoardListResponse::from)
                .collect(Collectors.toList());
    }

    @PostMapping
    public BoardListResponse createList(@Valid @RequestBody BoardListRequest request) {
        return BoardListResponse.from(boardListService.createList(request.title()));
    }

    @PutMapping("/{id}")
    public BoardListResponse updateList(@PathVariable Long id, @Valid @RequestBody BoardListRequest request) {
        return BoardListResponse.from(boardListService.updateList(id, request.title()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteList(@PathVariable Long id) {
        boardListService.deleteList(id);
        return ResponseEntity.noContent().build();
    }
}
