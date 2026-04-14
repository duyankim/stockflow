package com.duyan.stockflow.common.exception;

public class StockNotFoundException extends RuntimeException {

    public StockNotFoundException(Long productId) {
        super("재고 정보를 찾을 수 없습니다. productId=" + productId);
    }
}
