package com.trello.backend.dto;

import java.time.LocalDate;

public record CardRequest(String title, String memo, LocalDate dueDate) {}
