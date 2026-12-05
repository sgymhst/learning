package com.trello.backend.dto;

import com.trello.backend.entity.Card;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class CardResponse {
    public Long id;
    public String title;
    public String memo;
    public LocalDate dueDate;
    public boolean completed;
    public int position;
    public Long listId;
    public LocalDateTime createdAt;
    public LocalDateTime updatedAt;

    public static CardResponse from(Card card) {
        CardResponse r = new CardResponse();
        r.id = card.getId();
        r.title = card.getTitle();
        r.memo = card.getMemo();
        r.dueDate = card.getDueDate();
        r.completed = card.isCompleted();
        r.position = card.getPosition();
        r.listId = card.getList().getId();
        r.createdAt = card.getCreatedAt();
        r.updatedAt = card.getUpdatedAt();
        return r;
    }
}
