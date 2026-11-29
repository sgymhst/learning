package com.trello.backend.controller;

import com.trello.backend.dto.CardRequest;
import com.trello.backend.dto.MoveCardRequest;
import com.trello.backend.entity.Card;
import com.trello.backend.service.CardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CardController {

    private final CardService cardService;

    public CardController(CardService cardService) {
        this.cardService = cardService;
    }

    // POST /api/lists/{listId}/cards — カード作成
    @PostMapping("/lists/{listId}/cards")
    public Card createCard(@PathVariable Long listId, @RequestBody CardRequest request) {
        return cardService.createCard(listId, request.getTitle(), request.getMemo());
    }

    // PUT /api/cards/{id} — カード更新
    @PutMapping("/cards/{id}")
    public Card updateCard(@PathVariable Long id, @RequestBody CardRequest request) {
        return cardService.updateCard(id, request.getTitle(), request.getMemo());
    }

    // DELETE /api/cards/{id} — カード削除
    @DeleteMapping("/cards/{id}")
    public ResponseEntity<Void> deleteCard(@PathVariable Long id) {
        cardService.deleteCard(id);
        return ResponseEntity.noContent().build();
    }

    // PATCH /api/cards/{id}/move — カード移動（リスト間 / リスト内並び替え共用）
    @PatchMapping("/cards/{id}/move")
    public Card moveCard(@PathVariable Long id, @RequestBody MoveCardRequest request) {
        return cardService.moveCard(id, request.getTargetListId(), request.getTargetPosition());
    }
}
