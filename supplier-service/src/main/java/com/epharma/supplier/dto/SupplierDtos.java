package com.epharma.supplier.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class SupplierDtos {

    private SupplierDtos() {
    }

    public record CreatePurchaseOrder(@NotNull Long supplierId,
                                      @NotNull Long medicineId,
                                      @NotNull @Min(1) Integer quantity,
                                      @NotNull @DecimalMin("0.0") BigDecimal unitCost,
                                      LocalDate expectedDeliveryDate) {
    }

    public record ReceiveGoods(@NotBlank String batchNumber,
                               @NotNull @Future LocalDate expiryDate,
                               String warehouseLocation) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MedicineInfo(Long id, String name) {
    }

    /** Body for inventory-service POST /api/inventory/batches */
    public record NewBatch(Long medicineId, String batchNumber, Integer quantity, LocalDate expiryDate, String warehouseLocation) {
    }
}
