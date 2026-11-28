package com.epharma.inventory.controller;

import com.epharma.inventory.dto.InventoryDtos.ReserveRequest;
import com.epharma.inventory.dto.InventoryDtos.ReserveResponse;
import com.epharma.inventory.dto.InventoryDtos.StockSummary;
import com.epharma.inventory.model.StockBatch;
import com.epharma.inventory.repository.StockBatchRepository;
import com.epharma.inventory.service.InventoryService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryService service;
    private final StockBatchRepository batches;

    @Value("${server.port}")
    private String port;

    public InventoryController(InventoryService service, StockBatchRepository batches) {
        this.service = service;
        this.batches = batches;
    }

    @GetMapping
    public List<StockBatch> allBatches() {
        return batches.findAll();
    }

    @GetMapping("/medicine/{medicineId}")
    public StockSummary stockOf(@PathVariable Long medicineId) {
        return service.summary(medicineId);
    }

    @GetMapping("/medicine/{medicineId}/batches")
    public List<StockBatch> batchesOf(@PathVariable Long medicineId) {
        return batches.findByMedicineIdOrderByExpiryDateAsc(medicineId);
    }

    /** Goods receipt - called by supplier-service when a purchase order is received. */
    @PostMapping("/batches")
    @ResponseStatus(HttpStatus.CREATED)
    public StockBatch addBatch(@Valid @RequestBody StockBatch batch) {
        batch.setId(null);
        return batches.save(batch);
    }

    /** Called by order-service. 200 = reserved, 409 = not enough non-expired stock (nothing reserved). */
    @PostMapping("/reserve")
    public ReserveResponse reserve(@Valid @RequestBody ReserveRequest request) {
        return service.reserve(request);
    }

    @PostMapping("/release/{orderRef}")
    public Map<String, Object> release(@PathVariable String orderRef) {
        return service.release(orderRef);
    }

    @GetMapping("/alerts/low-stock")
    public List<StockSummary> lowStock(@RequestParam(defaultValue = "100") int threshold) {
        return service.lowStock(threshold);
    }

    @GetMapping("/alerts/near-expiry")
    public List<StockBatch> nearExpiry(@RequestParam(defaultValue = "90") int days) {
        return service.nearExpiry(days);
    }

    /** Shows which instance answered - used to demonstrate load balancing across instances. */
    @GetMapping("/instance")
    public Map<String, String> instance() {
        return Map.of("service", "inventory-service", "port", port);
    }
}
