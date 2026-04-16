package com.duyan.stockflow.stock;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 비관적 락 방식 재고 차감
 *
 * - SELECT FOR UPDATE로 row를 잠금 (StockDecreaseService 내 트랜잭션에서 실행)
 * - 단일 서버 + 높은 충돌 빈도 환경에 안정적
 * - DB 커넥션 풀 고갈 위험 있음 (대기 스레드 증가)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PessimisticLockStockService {

    private final StockDecreaseService stockDecreaseService;

    public void decrease(Long productId, int quantity) {
        log.debug("[비관적 락] 재고 차감 시작 productId={}, quantity={}", productId, quantity);
        stockDecreaseService.decreaseWithPessimisticLock(productId, quantity);
    }
}
