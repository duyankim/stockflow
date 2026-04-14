package com.duyan.stockflow.order;

import com.duyan.stockflow.order.dto.OrderRequest;
import com.duyan.stockflow.order.dto.OrderResponse;
import com.duyan.stockflow.product.Product;
import com.duyan.stockflow.product.ProductRepository;
import com.duyan.stockflow.stock.Stock;
import com.duyan.stockflow.stock.StockRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Idempotency Key 동작 테스트
 *
 * 같은 Key로 2번 요청 시 → 주문은 1번만 처리되어야 함
 */
@SpringBootTest
class IdempotencyTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private ProductRepository productRepository;

    private Long productId;

    @BeforeEach
    void setUp() {
        orderRepository.deleteAll();
        stockRepository.deleteAll();
        productRepository.deleteAll();

        Product product = productRepository.save(
                Product.builder().name("테스트 상품").price(5000L).build()
        );
        productId = product.getId();

        stockRepository.save(
                Stock.builder().productId(productId).quantity(10).build()
        );
    }

    @Test
    @DisplayName("같은 Idempotency Key로 2번 주문 시 주문은 1건, 재고는 1개만 차감")
    void sameIdempotencyKey_onlyProcessedOnce() {
        String idempotencyKey = UUID.randomUUID().toString();

        OrderRequest request = new OrderRequest();

        // 첫 번째 주문
        OrderResponse first = orderService.orderWithRedissonLock(idempotencyKey, new OrderRequestTestHelper(productId, 1));
        assertThat(first.getStatus()).isEqualTo("SUCCESS");

        // 두 번째 주문 — 동일한 idempotency key이지만 새 주문이 생성되면 안 됨
        // (실제 HTTP 레이어의 멱등성은 IdempotencyFilter에서 처리되므로,
        //  여기서는 DB UNIQUE 제약 레벨을 검증)
        long orderCountBefore = orderRepository.count();

        try {
            orderService.orderWithRedissonLock(idempotencyKey, new OrderRequestTestHelper(productId, 1));
        } catch (Exception e) {
            // DB UNIQUE 제약 위반 예상
        }

        long orderCountAfter = orderRepository.count();
        assertThat(orderCountAfter).isEqualTo(orderCountBefore); // 주문 수 변화 없음

        // 재고는 1개만 차감
        Stock stock = stockRepository.findByProductId(productId).orElseThrow();
        assertThat(stock.getQuantity()).isEqualTo(9);
    }

    @Test
    @DisplayName("다른 Idempotency Key로 각각 주문 시 두 건 모두 처리됨")
    void differentIdempotencyKey_bothProcessed() {
        String key1 = UUID.randomUUID().toString();
        String key2 = UUID.randomUUID().toString();

        orderService.orderWithRedissonLock(key1, new OrderRequestTestHelper(productId, 1));
        orderService.orderWithRedissonLock(key2, new OrderRequestTestHelper(productId, 1));

        assertThat(orderRepository.count()).isEqualTo(2);

        Stock stock = stockRepository.findByProductId(productId).orElseThrow();
        assertThat(stock.getQuantity()).isEqualTo(8); // 2개 차감
    }

    // 테스트용 헬퍼 (OrderRequest가 setter가 없으므로 서브클래스로 생성)
    static class OrderRequestTestHelper extends OrderRequest {
        private final Long productId;
        private final int quantity;

        OrderRequestTestHelper(Long productId, int quantity) {
            this.productId = productId;
            this.quantity = quantity;
        }

        @Override
        public Long getProductId() { return productId; }

        @Override
        public Integer getQuantity() { return quantity; }
    }
}
