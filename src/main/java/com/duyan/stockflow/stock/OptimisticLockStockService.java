package com.duyan.stockflow.stock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;

/**
 * 낙관적 락 방식 재고 차감
 *
 * [핵심 구조]
 * @Retryable (이 메서드) → StockDecreaseService.decreaseWithOptimisticLock() (@Transactional)
 *
 * @Retryable 과 @Transactional 을 같은 메서드에 두면 Spring AOP 프록시 순서에 따라
 * 동작이 불안정할 수 있다. 트랜잭션을 별도 Bean에 위임해야
 * "retry → 새 트랜잭션 시작"이 확실하게 보장된다.
 *
 * maxAttempts = 50: Flash Sale 100명 동시 접근 시 충돌 빈도가 높아
 * 적은 재시도 횟수로는 일부 스레드가 포기 → stock > 0 이 되는 문제 방지.
 * (포트폴리오 시나리오에서 "낙관적 락이 왜 Flash Sale에 부적합한가"를
 * 재시도 횟수와 소요 시간으로 수치화해 README에 기록 예정)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OptimisticLockStockService {

    private final StockDecreaseService stockDecreaseService;

    @Retryable(
            retryFor = ObjectOptimisticLockingFailureException.class,
            maxAttempts = 50,                            // 고충돌 시에도 충분한 재시도 보장
            backoff = @Backoff(delay = 50, multiplier = 1.5, maxDelay = 300)
    )
    public void decrease(Long productId, int quantity) {
        log.debug("[낙관적 락] 재고 차감 시도 productId={}, quantity={}", productId, quantity);
        // ✅ 각 retry마다 새 트랜잭션 시작 → version 충돌 감지 정상 동작
        stockDecreaseService.decreaseWithOptimisticLock(productId, quantity);
    }
}
