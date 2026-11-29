package com.trello.backend.dto;

public record MoveCardRequest(Long targetListId, int targetPosition) {}
