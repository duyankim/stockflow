package com.duyan.stockflow.stock;

import com.duyan.stockflow.stock.dto.StockChargeRequest;
import com.duyan.stockflow.stock.dto.StockResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/stocks")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;

    /**
     * 재고 충전
     * POST /api/stocks/{productId}/charge
     */
    @PostMapping("/{productId}/charge")
    public ResponseEntity<StockResponse> charge(
            @PathVariable Long productId,
            @Valid @RequestBody StockChargeRequest request) {
        return ResponseEntity.ok(stockService.charge(productId, request));
    }

    /**
     * 재고 조회 (Cache-Aside)
     * GET /api/stocks/{productId}
     */
    @GetMapping("/{productId}")
    public ResponseEntity<StockResponse> getStock(@PathVariable Long productId) {
        return ResponseEntity.ok(stockService.getStock(productId));
    }
}
