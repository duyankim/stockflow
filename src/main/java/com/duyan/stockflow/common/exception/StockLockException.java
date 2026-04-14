package com.duyan.stockflow.common.exception;

public class StockLockException extends RuntimeException {

    public StockLockException(String message) {
        super(message);
    }
}
