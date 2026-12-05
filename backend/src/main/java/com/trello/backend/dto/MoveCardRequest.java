package com.trello.backend.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MoveCardRequest(
        @NotNull(message = "移動先リストIDは必須です")
        Long targetListId,

        // 上限は移動先リストのカード件数に依存するため CardService 側で検証する
        @Min(value = 0, message = "移動先の位置は0以上で指定してください")
        int targetPosition
) {}
