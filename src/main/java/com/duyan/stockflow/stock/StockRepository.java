package com.duyan.stockflow.stock;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Long> {

    Optional<Stock> findByProductId(Long productId);

    /**
     * 비관적 락 — SELECT FOR UPDATE
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Stock s WHERE s.productId = :productId")
    Optional<Stock> findByProductIdWithPessimisticLock(@Param("productId") Long productId);

    /**
     * 낙관적 락 — @Version 필드가 충돌 감지 담당, 별도 Lock 불필요
     */
    @Lock(LockModeType.OPTIMISTIC)
    @Query("SELECT s FROM Stock s WHERE s.productId = :productId")
    Optional<Stock> findByProductIdWithOptimisticLock(@Param("productId") Long productId);

    @Query("SELECT s.quantity FROM Stock s WHERE s.productId = :productId")
    Optional<Integer> findQuantityByProductId(@Param("productId") Long productId);
}
