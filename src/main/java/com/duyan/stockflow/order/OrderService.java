package com.duyan.stockflow.order;

import com.duyan.stockflow.order.dto.OrderRequest;
import com.duyan.stockflow.order.dto.OrderResponse;
import com.duyan.stockflow.stock.OptimisticLockStockService;
import com.duyan.stockflow.stock.PessimisticLockStockService;
import com.duyan.stockflow.stock.RedissonLockStockService;
import com.duyan.stockflow.stock.StockCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final PessimisticLockStockService pessimisticLockStockService;
    private final OptimisticLockStockService optimisticLockStockService;
    private final RedissonLockStockService redissonLockStockService;
    private final StockCacheService stockCacheService;

    /**
     * 비관적 락 주문
     */
    @Transactional
    public OrderResponse orderWithPessimisticLock(String idempotencyKey, OrderRequest request) {
        log.info("[주문-비관적락] idempotencyKey={}, productId={}", idempotencyKey, request.getProductId());
        pessimisticLockStockService.decrease(request.getProductId(), request.getQuantity());
        return saveOrder(idempotencyKey, request);
    }

    /**
     * 낙관적 락 주문
     */
    @Transactional
    public OrderResponse orderWithOptimisticLock(String idempotencyKey, OrderRequest request) {
        log.info("[주문-낙관적락] idempotencyKey={}, productId={}", idempotencyKey, request.getProductId());
        optimisticLockStockService.decrease(request.getProductId(), request.getQuantity());
        return saveOrder(idempotencyKey, request);
    }

    /**
     * Redis 분산락 주문 — 메인 방식
     */
    @Transactional
    public OrderResponse orderWithRedissonLock(String idempotencyKey, OrderRequest request) {
        log.info("[주문-Redisson] idempotencyKey={}, productId={}", idempotencyKey, request.getProductId());
        redissonLockStockService.decrease(request.getProductId(), request.getQuantity());
        return saveOrder(idempotencyKey, request);
    }

    private OrderResponse saveOrder(String idempotencyKey, OrderRequest request) {
        Order order = Order.builder()
                .idempotencyKey(idempotencyKey)
                .productId(request.getProductId())
                .quantity(request.getQuantity())
                .status(OrderStatus.SUCCESS)
                .build();

        Order saved = orderRepository.save(order);
        int remainingStock = stockCacheService.getStock(request.getProductId());

        log.info("[주문 완료] orderId={}, remainingStock={}", saved.getId(), remainingStock);
        return new OrderResponse(saved, remainingStock);
    }
}
