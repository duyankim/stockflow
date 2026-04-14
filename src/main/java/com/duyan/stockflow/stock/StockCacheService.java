package com.duyan.stockflow.stock;

import com.duyan.stockflow.common.exception.StockNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Cache-Aside 패턴으로 재고 조회 성능 향상
 *
 * - 캐시 히트 시: Redis에서 즉시 반환 (DB 미조회)
 * - 캐시 미스 시: DB 조회 후 Redis에 TTL 30초로 적재
 * - 재고 차감 후: 캐시 즉시 삭제 (다음 조회 시 DB 재적재)
 *
 * 왜 Cache-Aside인가?
 * Flash Sale에서 재고 조회 트래픽은 주문의 수십~수백 배. Write-Through는 재고 차감마다
 * 캐시 동기화 복잡도 증가, Write-Back은 캐시 장애 시 데이터 유실 위험.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StockCacheService {

    private final StockRepository stockRepository;
    private final RedisTemplate<String, Integer> integerRedisTemplate;

    private static final String CACHE_KEY_PREFIX = "stock:cache:";
    private static final Duration CACHE_TTL = Duration.ofSeconds(30);

    /**
     * Cache-Aside 조회
     */
    public int getStock(Long productId) {
        String key = CACHE_KEY_PREFIX + productId;
        Integer cached = integerRedisTemplate.opsForValue().get(key);

        if (cached != null) {
            log.debug("[Cache-Aside] 캐시 히트 productId={}, quantity={}", productId, cached);
            return cached;
        }

        // 캐시 미스 → DB 조회 후 적재
        log.debug("[Cache-Aside] 캐시 미스 productId={}, DB 조회", productId);
        int quantity = stockRepository.findQuantityByProductId(productId)
                .orElseThrow(() -> new StockNotFoundException(productId));

        integerRedisTemplate.opsForValue().set(key, quantity, CACHE_TTL);
        log.debug("[Cache-Aside] 캐시 적재 productId={}, quantity={}", productId, quantity);
        return quantity;
    }

    /**
     * 재고 변경 시 캐시 무효화
     */
    public void evict(Long productId) {
        String key = CACHE_KEY_PREFIX + productId;
        integerRedisTemplate.delete(key);
        log.debug("[Cache-Aside] 캐시 삭제 productId={}", productId);
    }
}
