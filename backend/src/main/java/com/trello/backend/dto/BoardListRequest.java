package com.trello.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BoardListRequest(
        @NotBlank(message = "リスト名は必須です")
        @Size(max = 255, message = "リスト名は255文字以内で入力してください")
        String title
) {}
