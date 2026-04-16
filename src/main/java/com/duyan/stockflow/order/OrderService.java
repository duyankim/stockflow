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
     * 비관적 락 주문 — SELECT FOR UPDATE 가 트랜잭션 내부에 있어야 하므로 @Transactional 유지
     */
    @Transactional
    public OrderResponse orderWithPessimisticLock(String idempotencyKey, OrderRequest request) {
        log.info("[주문-비관적락] idempotencyKey={}, productId={}", idempotencyKey, request.getProductId());
        pessimisticLockStockService.decrease(request.getProductId(), request.getQuantity());
        return saveOrder(idempotencyKey, request);
    }

    /**
     * 낙관적 락 주문
     *
     * @Transactional 제거 이유:
     * 외부 트랜잭션이 있으면 StockDecreaseService(REQUIRED 전파)가
     * 외부 트랜잭션에 참여해 commit이 지연된다.
     * 재고 차감은 StockDecreaseService 내부 트랜잭션에서 독립 commit 되어야 한다.
     * JpaRepository.save() 는 자체 @Transactional 을 가지므로 별도 래핑 불필요.
     */
    public OrderResponse orderWithOptimisticLock(String idempotencyKey, OrderRequest request) {
        log.info("[주문-낙관적락] idempotencyKey={}, productId={}", idempotencyKey, request.getProductId());
        optimisticLockStockService.decrease(request.getProductId(), request.getQuantity());
        return saveOrder(idempotencyKey, request);
    }

    /**
     * Redis 분산락 주문 — 메인 방식
     *
     * @Transactional 제거 이유:
     * 외부 트랜잭션이 있으면 StockDecreaseService 의 commit이 외부 트랜잭션 종료 시점으로 미뤄져
     * 락 해제(finally) 이후에 commit 되는 문제가 재발한다.
     * → 재고 차감: StockDecreaseService 자체 트랜잭션에서 commit
     * → 주문 저장: JpaRepository.save() 자체 @Transactional 로 commit
     */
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
