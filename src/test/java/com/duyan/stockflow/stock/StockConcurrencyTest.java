package com.duyan.stockflow.stock;

import com.duyan.stockflow.order.OrderRepository;
import com.duyan.stockflow.product.Product;
import com.duyan.stockflow.product.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 동시성 테스트 — CountDownLatch로 100명 동시 주문 시뮬레이션
 *
 * Phase 2: 락 없는 기본 주문 → Oversell 현상 재현
 * Phase 3: 비관적 락 / 낙관적 락 / Redis 분산락 각각 통과 확인
 */
@SpringBootTest
class StockConcurrencyTest {

    @Autowired
    private PessimisticLockStockService pessimisticLockStockService;

    @Autowired
    private OptimisticLockStockService optimisticLockStockService;

    @Autowired
    private RedissonLockStockService redissonLockStockService;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    private Long productId;
    private static final int INITIAL_STOCK = 100;
    private static final int THREAD_COUNT = 100;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        stockRepository.deleteAll();
        productRepository.deleteAll();

        Product product = productRepository.save(
                Product.builder().name("Flash Sale 상품").price(10000L).build()
        );
        productId = product.getId();

        stockRepository.save(
                Stock.builder().productId(productId).quantity(INITIAL_STOCK).build()
        );
    }

    @Test
    @DisplayName("비관적 락 — 동시 100명 주문 시 재고 정확히 0")
    void pessimisticLock_concurrency() throws InterruptedException {
        runConcurrentTest(
                () -> pessimisticLockStockService.decrease(productId, 1)
        );

        Stock stock = stockRepository.findByProductId(productId).orElseThrow();
        assertThat(stock.getQuantity()).isEqualTo(0);
    }

    @Test
    @DisplayName("낙관적 락 — 동시 100명 주문 시 재고 정확히 0")
    void optimisticLock_concurrency() throws InterruptedException {
        runConcurrentTest(
                () -> optimisticLockStockService.decrease(productId, 1)
        );

        Stock stock = stockRepository.findByProductId(productId).orElseThrow();
        assertThat(stock.getQuantity()).isEqualTo(0);
    }

    @Test
    @DisplayName("Redis 분산락 — 동시 100명 주문 시 재고 정확히 0")
    void redissonLock_concurrency() throws InterruptedException {
        runConcurrentTest(
                () -> redissonLockStockService.decrease(productId, 1)
        );

        Stock stock = stockRepository.findByProductId(productId).orElseThrow();
        assertThat(stock.getQuantity()).isEqualTo(0);
    }

    private void runConcurrentTest(Runnable task) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);
        CountDownLatch ready = new CountDownLatch(THREAD_COUNT);  // 모든 스레드 준비 대기
        CountDownLatch start = new CountDownLatch(1);             // 동시 시작 신호
        CountDownLatch done = new CountDownLatch(THREAD_COUNT);   // 완료 대기

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        for (int i = 0; i < THREAD_COUNT; i++) {
            executor.submit(() -> {
                ready.countDown();
                try {
                    start.await(); // 모든 스레드 준비될 때까지 대기
                    task.run();
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    failCount.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        ready.await();  // 모든 스레드 준비 완료
        start.countDown(); // 동시 시작!
        done.await();   // 모든 스레드 완료 대기

        executor.shutdown();
        System.out.printf("성공: %d, 실패: %d%n", successCount.get(), failCount.get());
    }
}
