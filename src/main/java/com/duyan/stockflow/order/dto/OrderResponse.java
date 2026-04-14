package com.duyan.stockflow.order.dto;

import com.duyan.stockflow.order.Order;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class OrderResponse {

    private final Long orderId;
    private final Long productId;
    private final int quantity;
    private final String status;
    private final int remainingStock;
    private final String idempotencyKey;
    private final LocalDateTime createdAt;

    public OrderResponse(Order order, int remainingStock) {
        this.orderId = order.getId();
        this.productId = order.getProductId();
        this.quantity = order.getQuantity();
        this.status = order.getStatus().name();
        this.remainingStock = remainingStock;
        this.idempotencyKey = order.getIdempotencyKey();
        this.createdAt = order.getCreatedAt();
    }
}
