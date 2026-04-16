package com.duyan.stockflow.stock;

import com.duyan.stockflow.common.exception.StockLockException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Redis 분산락(Redisson) 방식 재고 차감 — 메인 방식
 *
 * [핵심] @Transactional 을 이 클래스에 두지 않는다.
 * 실제 DB 변경은 StockDecreaseService.decreaseNoLock() 이 처리하고,
 * 그 메서드가 return 될 때 트랜잭션이 commit 된다.
 * commit 이후에 finally 블록의 lock.unlock() 이 실행되므로
 * "락 해제 전 commit 완료"가 보장된다.
 *
 * tryLock(waitTime=5s, leaseTime=3s):
 *   waitTime  — 락 획득 대기 시간 (5초 내 못 얻으면 실패)
 *   leaseTime — 락 보유 최대 시간 (3초 후 자동 해제 → 데드락 방지)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RedissonLockStockService {

    private final RedissonClient redissonClient;
    private final StockDecreaseService stockDecreaseService; // @Transactional 담당

    private static final String LOCK_KEY_PREFIX = "stock:lock:";

    // @Transactional 없음 — 트랜잭션은 stockDecreaseService 내부에서 관리
    public void decrease(Long productId, int quantity) {
        RLock lock = redissonClient.getLock(LOCK_KEY_PREFIX + productId);

        try {
            boolean acquired = lock.tryLock(5, 3, TimeUnit.SECONDS);
            if (!acquired) {
                throw new StockLockException("재고 락 획득 실패 — 잠시 후 재시도해 주세요. productId=" + productId);
            }

            log.debug("[Redisson 락] 획득 productId={}", productId);

            // ✅ 이 호출이 return될 때 commit 완료 → 그 다음에 lock.unlock() 실행
            stockDecreaseService.decreaseNoLock(productId, quantity);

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
