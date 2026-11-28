package com.epharma.inventory.config;

import com.epharma.inventory.model.StockBatch;
import com.epharma.inventory.repository.StockBatchRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/** Sample batches for the seeded medicines 1..6, including one expired and one near-expiry batch. */
@Component
public class DataSeeder implements CommandLineRunner {

    private final StockBatchRepository repository;

    public DataSeeder(StockBatchRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) return;
        LocalDate today = LocalDate.now();
        repository.saveAll(List.of(
                new StockBatch(1L, "DOLO-B001", 40, today.minusDays(10), "WH-MAIN"),   // expired - never allocated
                new StockBatch(1L, "DOLO-B002", 300, today.plusDays(45), "WH-MAIN"),   // near expiry - allocated first (FEFO)
                new StockBatch(1L, "DOLO-B003", 500, today.plusMonths(18), "WH-MAIN"),
                new StockBatch(2L, "AUG-B101", 120, today.plusMonths(12), "WH-COLD"),
                new StockBatch(3L, "GLY-B201", 400, today.plusMonths(20), "WH-MAIN"),
                new StockBatch(4L, "CET-B301", 60, today.plusMonths(9), "WH-MAIN"),     // low stock
                new StockBatch(5L, "BEC-B401", 250, today.plusMonths(14), "WH-MAIN"),
                new StockBatch(6L, "ATV-B501", 80, today.plusMonths(16), "WH-MAIN")     // low stock
        ));
    }
}
