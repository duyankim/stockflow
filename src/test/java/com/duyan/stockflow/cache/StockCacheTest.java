package com.duyan.stockflow.cache;

import com.duyan.stockflow.product.Product;
import com.duyan.stockflow.product.ProductRepository;
import com.duyan.stockflow.stock.Stock;
import com.duyan.stockflow.stock.StockCacheService;
import com.duyan.stockflow.stock.StockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Cache-Aside 패턴 동작 검증
 */
@SpringBootTest
class StockCacheTest {

    @Autowired
    private StockCacheService stockCacheService;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private RedisTemplate<String, Integer> integerRedisTemplate;

    private Long productId;
    private static final String CACHE_KEY_PREFIX = "stock:cache:";

    @BeforeEach
    void setUp() {
        stockRepository.deleteAll();
        productRepository.deleteAll();

        Product product = productRepository.save(
                Product.builder().name("캐시 테스트 상품").price(3000L).build()
        );
        productId = product.getId();

        stockRepository.save(
                Stock.builder().productId(productId).quantity(50).build()
        );

        // 캐시 초기화
        integerRedisTemplate.delete(CACHE_KEY_PREFIX + productId);
    }

    @Test
    @DisplayName("첫 조회 시 캐시 미스 — DB에서 로드 후 Redis에 적재")
    void firstAccess_cacheMiss_loadFromDb() {
        String cacheKey = CACHE_KEY_PREFIX + productId;

        // 캐시 없음 확인
        assertThat(integerRedisTemplate.hasKey(cacheKey)).isFalse();

        int quantity = stockCacheService.getStock(productId);
        assertThat(quantity).isEqualTo(50);

        // 캐시 적재 확인
        assertThat(integerRedisTemplate.hasKey(cacheKey)).isTrue();
        assertThat(integerRedisTemplate.opsForValue().get(cacheKey)).isEqualTo(50);
    }

    @Test
    @DisplayName("두 번째 조회 시 캐시 히트 — Redis에서 반환")
    void secondAccess_cacheHit() {
        // 첫 번째 조회로 캐시 적재
        stockCacheService.getStock(productId);

        // 두 번째 조회 — 캐시 히트
        int quantity = stockCacheService.getStock(productId);
        assertThat(quantity).isEqualTo(50);
    }

    @Test
    @DisplayName("캐시 evict 후 다음 조회 시 DB에서 재로드")
    void evict_thenReload() {
        // 캐시 적재
        stockCacheService.getStock(productId);
        assertThat(integerRedisTemplate.hasKey(CACHE_KEY_PREFIX + productId)).isTrue();

        // 캐시 무효화
        stockCacheService.evict(productId);
        assertThat(integerRedisTemplate.hasKey(CACHE_KEY_PREFIX + productId)).isFalse();

        // 다음 조회 시 DB 재로드
        int quantity = stockCacheService.getStock(productId);
        assertThat(quantity).isEqualTo(50);
        assertThat(integerRedisTemplate.hasKey(CACHE_KEY_PREFIX + productId)).isTrue();
    }
}
