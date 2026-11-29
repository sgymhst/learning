package com.trello.backend.dto;

public class CardRequest {
    private String title;
    private String memo;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
}
