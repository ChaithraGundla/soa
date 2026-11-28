package com.epharma.order.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.List;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record OrderLine(@NotNull Long medicineId, @NotNull @Min(1) Integer quantity) {
    }

    public record CreateOrderRequest(@NotBlank String customerName,
                                     @NotBlank String deliveryAddress,
                                     String prescriptionRef,
                                     @NotEmpty List<@Valid OrderLine> items) {
    }

    /** Subset of the medicine-catalog-service response that this service needs. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MedicineInfo(Long id, String name, BigDecimal unitPrice, boolean prescriptionRequired, boolean active) {
    }

    /** Body sent to inventory-service /api/inventory/reserve. */
    public record ReserveRequest(String orderRef, List<OrderLine> items) {
    }
}
