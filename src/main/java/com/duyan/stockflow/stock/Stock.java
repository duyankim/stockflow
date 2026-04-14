package com.duyan.stockflow.stock;

import com.duyan.stockflow.common.exception.OutOfStockException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "stocks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Stock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(nullable = false)
    private int quantity;

    /**
     * 낙관적 락용 버전 필드 — UPDATE 시 version 불일치 시 OptimisticLockException 발생
     */
    @Version
    private Long version;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Builder
    public Stock(Long productId, int quantity) {
        this.productId = productId;
        this.quantity = quantity;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 재고 차감 — 음수 방어 포함
     */
    public void decrease(int amount) {
        if (this.quantity < amount) {
            throw new OutOfStockException(this.productId, amount, this.quantity);
        }
        this.quantity -= amount;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 재고 충전
     */
    public void charge(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("충전 수량은 0보다 커야 합니다.");
        }
        this.quantity += amount;
        this.updatedAt = LocalDateTime.now();
    }
}
