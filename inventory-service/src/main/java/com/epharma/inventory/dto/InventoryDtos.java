package com.epharma.inventory.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public final class InventoryDtos {

    private InventoryDtos() {
    }

    public record ReserveItem(@NotNull Long medicineId, @NotNull @Min(1) Integer quantity) {
    }

    public record ReserveRequest(@NotBlank String orderRef, @NotEmpty List<@Valid ReserveItem> items) {
    }

    public record Allocation(Long medicineId, Long batchId, String batchNumber, LocalDate expiryDate, Integer quantity) {
    }

    public record ReserveResponse(String orderRef, String status, List<Allocation> allocations) {
    }

    public record StockSummary(Long medicineId, int availableQuantity, int expiredQuantity, int batchCount) {
    }
}
