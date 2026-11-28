package com.epharma.inventory.repository;

import com.epharma.inventory.model.StockBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface StockBatchRepository extends JpaRepository<StockBatch, Long> {

    List<StockBatch> findByMedicineIdOrderByExpiryDateAsc(Long medicineId);

    /** FEFO candidates: non-expired batches with stock, earliest expiry first. */
    List<StockBatch> findByMedicineIdAndExpiryDateAfterAndQuantityGreaterThanOrderByExpiryDateAsc(
            Long medicineId, LocalDate date, Integer quantity);

    List<StockBatch> findByExpiryDateBeforeAndQuantityGreaterThanOrderByExpiryDateAsc(LocalDate date, Integer quantity);
}
