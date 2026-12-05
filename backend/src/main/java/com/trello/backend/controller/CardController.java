package com.trello.backend.controller;

import com.trello.backend.dto.CardRequest;
import com.trello.backend.dto.CardResponse;
import com.trello.backend.dto.CompleteCardRequest;
import com.trello.backend.dto.MoveCardRequest;
import com.trello.backend.service.CardService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
public class CardController {

    private final CardService cardService;

    public CardController(CardService cardService) {
        this.cardService = cardService;
    }

    @GetMapping("/cards/search")
    public ResponseEntity<List<CardResponse>> searchCards(@RequestParam(required = false) String q) {
        if (q == null || q.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        List<CardResponse> results = cardService.searchCards(q).stream()
                .map(CardResponse::from)
                .collect(Collectors.toList());
        return ResponseEntity.ok(results);
    }

    @GetMapping("/lists/{listId}/cards")
    public List<CardResponse> getCardsByListId(@PathVariable Long listId) {
        return cardService.getCardsByListId(listId).stream()
                .map(CardResponse::from)
                .collect(Collectors.toList());
    }

    @PostMapping("/lists/{listId}/cards")
    public ResponseEntity<CardResponse> createCard(@PathVariable Long listId, @Valid @RequestBody CardRequest request) {
        CardResponse created = CardResponse.from(
                cardService.createCard(listId, request.title(), request.memo(), request.dueDate()));
        return ResponseEntity.created(URI.create("/api/cards/" + created.id)).body(created);
    }

    @PutMapping("/cards/{id}")
    public CardResponse updateCard(@PathVariable Long id, @Valid @RequestBody CardRequest request) {
        return CardResponse.from(cardService.updateCard(id, request.title(), request.memo(), request.dueDate()));
    }

    @DeleteMapping("/cards/{id}")
    public ResponseEntity<Void> deleteCard(@PathVariable Long id) {
        cardService.deleteCard(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/cards/{id}/move")
    public CardResponse moveCard(@PathVariable Long id, @Valid @RequestBody MoveCardRequest request) {
        return CardResponse.from(cardService.moveCard(id, request.targetListId(), request.targetPosition()));
    }

    @PatchMapping("/cards/{id}/complete")
    public CardResponse completeCard(@PathVariable Long id, @Valid @RequestBody CompleteCardRequest request) {
        return CardResponse.from(cardService.setCompleted(id, request.completed()));
    }
}
