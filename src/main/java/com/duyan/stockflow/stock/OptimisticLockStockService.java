package com.duyan.stockflow.stock;

import com.duyan.stockflow.common.exception.StockNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 낙관적 락 방식 재고 차감
 *
 * - @Version 필드로 충돌 감지 → OptimisticLockException 시 @Retryable 재시도
 * - 읽기 多, 충돌 드문 일반 쇼핑 환경에 적합
 * - Flash Sale처럼 충돌 빈도 높으면 재시도 폭증으로 오히려 느림
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OptimisticLockStockService {

    private final StockRepository stockRepository;

    @Retryable(
            retryFor = ObjectOptimisticLockingFailureException.class,
            maxAttempts = 5,
            backoff = @Backoff(delay = 50, multiplier = 2)
    )
    @Transactional
    public void decrease(Long productId, int quantity) {
        log.debug("[낙관적 락] 재고 차감 시도 productId={}, quantity={}", productId, quantity);

        Stock stock = stockRepository.findByProductIdWithOptimisticLock(productId)
                .orElseThrow(() -> new StockNotFoundException(productId));

        stock.decrease(quantity);
        log.debug("[낙관적 락] 재고 차감 완료 productId={}, 잔여={}", productId, stock.getQuantity());
    }
}
