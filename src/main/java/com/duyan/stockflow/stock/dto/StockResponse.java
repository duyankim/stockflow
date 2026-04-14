package com.duyan.stockflow.stock.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class StockResponse {
    private final Long productId;
    private final int quantity;
    private final String source; // "cache" or "db"
}
