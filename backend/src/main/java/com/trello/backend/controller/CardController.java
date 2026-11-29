package com.trello.backend.controller;

import com.trello.backend.dto.CardRequest;
import com.trello.backend.dto.CardResponse;
import com.trello.backend.dto.MoveCardRequest;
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

    @PostMapping("/lists/{listId}/cards")
    public CardResponse createCard(@PathVariable Long listId, @RequestBody CardRequest request) {
        return CardResponse.from(cardService.createCard(listId, request.title(), request.memo()));
    }

    @PutMapping("/cards/{id}")
    public CardResponse updateCard(@PathVariable Long id, @RequestBody CardRequest request) {
        return CardResponse.from(cardService.updateCard(id, request.title(), request.memo()));
    }

    @DeleteMapping("/cards/{id}")
    public ResponseEntity<Void> deleteCard(@PathVariable Long id) {
        cardService.deleteCard(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/cards/{id}/move")
    public CardResponse moveCard(@PathVariable Long id, @RequestBody MoveCardRequest request) {
        return CardResponse.from(cardService.moveCard(id, request.targetListId(), request.targetPosition()));
    }
}
