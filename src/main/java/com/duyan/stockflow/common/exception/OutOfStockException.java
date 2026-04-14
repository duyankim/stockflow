package com.duyan.stockflow.common.exception;

public class OutOfStockException extends RuntimeException {

    public OutOfStockException(Long productId, int requested, int available) {
        super(String.format("재고 부족. productId=%d, 요청=%d, 잔여=%d", productId, requested, available));
    }
}
