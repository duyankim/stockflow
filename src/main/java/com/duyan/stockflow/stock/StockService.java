package com.duyan.stockflow.stock;

import com.duyan.stockflow.common.exception.ProductNotFoundException;
import com.duyan.stockflow.common.exception.StockNotFoundException;
import com.duyan.stockflow.product.ProductRepository;
import com.duyan.stockflow.stock.dto.StockChargeRequest;
import com.duyan.stockflow.stock.dto.StockResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StockService {

    private final StockRepository stockRepository;
    private final StockCacheService stockCacheService;
    private final ProductRepository productRepository;

    /**
     * 재고 충전 — 상품 존재 확인 후 재고 없으면 신규 생성, 있으면 추가
     */
    @Transactional
    public StockResponse charge(Long productId, StockChargeRequest request) {
        productRepository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));

        Stock stock = stockRepository.findByProductId(productId)
                .orElseGet(() -> stockRepository.save(
                        Stock.builder().productId(productId).quantity(0).build()
                ));

        stock.charge(request.getQuantity());

        // 재고 변경 → 캐시 무효화
        stockCacheService.evict(productId);

        return new StockResponse(productId, stock.getQuantity(), "db");
    }

    /**
     * 재고 조회 — Cache-Aside
     */
    @Transactional(readOnly = true)
    public StockResponse getStock(Long productId) {
        int quantity = stockCacheService.getStock(productId);
        return new StockResponse(productId, quantity, "cache");
    }
}
