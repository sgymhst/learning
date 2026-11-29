package com.trello.backend.dto;

public class MoveCardRequest {
    private Long targetListId;
    private int targetPosition;

    public Long getTargetListId() { return targetListId; }
    public void setTargetListId(Long targetListId) { this.targetListId = targetListId; }

    public int getTargetPosition() { return targetPosition; }
    public void setTargetPosition(int targetPosition) { this.targetPosition = targetPosition; }
}
