package com.trello.backend.dto;

import com.trello.backend.entity.BoardList;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

public class BoardListResponse {
    public Long id;
    public String title;
    public int position;
    public List<CardResponse> cards;
    public LocalDateTime createdAt;
    public LocalDateTime updatedAt;

    public static BoardListResponse from(BoardList list) {
        BoardListResponse r = new BoardListResponse();
        r.id = list.getId();
        r.title = list.getTitle();
        r.position = list.getPosition();
        r.cards = list.getCards().stream()
                .map(CardResponse::from)
                .collect(Collectors.toList());
        r.createdAt = list.getCreatedAt();
        r.updatedAt = list.getUpdatedAt();
        return r;
    }
}
