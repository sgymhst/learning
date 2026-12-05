package com.trello.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CardRequest(
        @NotBlank(message = "カードのタイトルは必須です")
        @Size(max = 255, message = "カードのタイトルは255文字以内で入力してください")
        String title,

        // memo は TEXT カラムのため上限を設けない。null・空文字も許可する
        String memo,

        LocalDate dueDate
) {}
