package com.duyan.stockflow.stock;

import com.duyan.stockflow.common.exception.StockLockException;
import com.duyan.stockflow.common.exception.StockNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

/**
 * Redis 분산락(Redisson) 방식 재고 차감 — 메인 방식
 *
 * - Redis 키로 전역 뮤텍스: 다중 서버에서 단 하나의 스레드만 진입
 * - DB 락 불필요, TTL로 데드락 자동 해제
 * - Flash Sale 다중 인스턴스 + 높은 동시성 환경 최적
 *
 * tryLock(waitTime=3s, leaseTime=2s):
 *   waitTime  — 락 획득 대기 시간 (3초 내 획득 못하면 실패)
 *   leaseTime — 락 보유 최대 시간 (2초 후 자동 해제 → 데드락 방지)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedissonLockStockService {

    private final RedissonClient redissonClient;
    private final StockRepository stockRepository;
    private final StockCacheService stockCacheService;

    private static final String LOCK_KEY_PREFIX = "stock:lock:";

    @Transactional
    public void decrease(Long productId, int quantity) {
        RLock lock = redissonClient.getLock(LOCK_KEY_PREFIX + productId);

        try {
            boolean acquired = lock.tryLock(3, 2, TimeUnit.SECONDS);
            if (!acquired) {
                throw new StockLockException("재고 락 획득 실패 — 잠시 후 재시도해 주세요. productId=" + productId);
            }

            log.debug("[Redisson 락] 획득 productId={}", productId);

            Stock stock = stockRepository.findByProductId(productId)
                    .orElseThrow(() -> new StockNotFoundException(productId));

            stock.decrease(quantity);

            // 재고 변경 → 캐시 무효화
            stockCacheService.evict(productId);

            log.debug("[Redisson 락] 재고 차감 완료 productId={}, 잔여={}", productId, stock.getQuantity());

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new StockLockException("재고 락 획득 중 인터럽트 발생 productId=" + productId);
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
                log.debug("[Redisson 락] 해제 productId={}", productId);
            }
        }
    }
}
