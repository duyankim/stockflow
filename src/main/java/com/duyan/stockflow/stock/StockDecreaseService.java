package com.duyan.stockflow.stock;

import com.duyan.stockflow.common.exception.StockNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 실제 DB 재고 차감 트랜잭션을 담당하는 서비스.
 *
 * 왜 별도 Bean인가?
 * -----------------------------------------------------------------
 * Redisson / Optimistic 서비스에서 @Transactional을 함께 쓰면
 * Spring AOP 프록시가 메서드 return 후에 commit()을 호출한다.
 *
 *   lock.unlock()  ← finally 블록 (메서드 내부)
 *   [메서드 return]
 *   commit()       ← Spring AOP (메서드 return 이후)
 *
 * 즉, 락 해제 → commit 사이에 다른 스레드가 락을 획득하고
 * 커밋 전 재고값을 읽을 수 있어 Oversell이 발생한다.
 *
 * 이 Bean을 별도로 두면 호출하는 쪽(lock wrapper)은 트랜잭션 밖에 있으므로:
 *   lock.tryLock()
 *   decreaseNoLock()  ← 이 메서드가 return될 때 바로 commit 완료
 *   lock.unlock()     ← commit 이후에 실행 → 정합성 보장
 * -----------------------------------------------------------------
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockDecreaseService {

    private final StockRepository stockRepository;
    private final StockCacheService stockCacheService;

    /**
     * 락 없이 순수 DB 감소만 수행 — Redisson이 외부에서 직렬화를 보장
     */
    @Transactional
    public void decreaseNoLock(Long productId, int quantity) {
        Stock stock = stockRepository.findByProductId(productId)
                .orElseThrow(() -> new StockNotFoundException(productId));
        stock.decrease(quantity);
        stockCacheService.evict(productId);
        log.debug("[StockDecreaseService] 차감 완료 productId={}, 잔여={}", productId, stock.getQuantity());
    }

    /**
     * 비관적 락 — SELECT FOR UPDATE
     */
    @Transactional
    public void decreaseWithPessimisticLock(Long productId, int quantity) {
        Stock stock = stockRepository.findByProductIdWithPessimisticLock(productId)
                .orElseThrow(() -> new StockNotFoundException(productId));
        stock.decrease(quantity);
        stockCacheService.evict(productId);
    }

    /**
     * 낙관적 락 — @Version 충돌 감지용 (@Retryable 이 외부에서 재시도)
     */
    @Transactional
    public void decreaseWithOptimisticLock(Long productId, int quantity) {
        Stock stock = stockRepository.findByProductIdWithOptimisticLock(productId)
                .orElseThrow(() -> new StockNotFoundException(productId));
        stock.decrease(quantity);
        stockCacheService.evict(productId);
    }
}
