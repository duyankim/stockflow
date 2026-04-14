package com.duyan.stockflow.order;

import com.duyan.stockflow.order.dto.OrderRequest;
import com.duyan.stockflow.order.dto.OrderResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    /**
     * 비관적 락 주문
     * POST /api/orders/pessimistic
     */
    @PostMapping("/pessimistic")
    public ResponseEntity<OrderResponse> orderWithPessimisticLock(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody OrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.orderWithPessimisticLock(idempotencyKey, request));
    }

    /**
     * 낙관적 락 주문
     * POST /api/orders/optimistic
     */
    @PostMapping("/optimistic")
    public ResponseEntity<OrderResponse> orderWithOptimisticLock(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody OrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.orderWithOptimisticLock(idempotencyKey, request));
    }

    /**
     * Redis 분산락 주문 — 메인
     * POST /api/orders/redisson
     * Header: Idempotency-Key: {uuid}
     */
    @PostMapping("/redisson")
    public ResponseEntity<OrderResponse> orderWithRedissonLock(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody OrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(orderService.orderWithRedissonLock(idempotencyKey, request));
    }
}
