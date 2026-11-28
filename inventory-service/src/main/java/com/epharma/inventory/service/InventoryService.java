package com.epharma.inventory.service;

import com.epharma.inventory.dto.InventoryDtos.*;
import com.epharma.inventory.exception.ApiException;
import com.epharma.inventory.model.Reservation;
import com.epharma.inventory.model.StockBatch;
import com.epharma.inventory.repository.ReservationRepository;
import com.epharma.inventory.repository.StockBatchRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InventoryService {

    private final StockBatchRepository batches;
    private final ReservationRepository reservations;

    public InventoryService(StockBatchRepository batches, ReservationRepository reservations) {
        this.batches = batches;
        this.reservations = reservations;
    }

    public StockSummary summary(Long medicineId) {
        List<StockBatch> list = batches.findByMedicineIdOrderByExpiryDateAsc(medicineId);
        int available = list.stream().filter(b -> !b.isExpired()).mapToInt(StockBatch::getQuantity).sum();
        int expired = list.stream().filter(StockBatch::isExpired).mapToInt(StockBatch::getQuantity).sum();
        return new StockSummary(medicineId, available, expired, list.size());
    }

    /**
     * All-or-nothing FEFO reservation: first checks every line can be satisfied from non-expired batches,
     * then deducts stock from the earliest-expiring batches first.
     */
    @Transactional
    public ReserveResponse reserve(ReserveRequest request) {
        if (!reservations.findByOrderRefAndReleasedFalse(request.orderRef()).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Stock already reserved for " + request.orderRef());
        }
        // merge duplicate medicine lines
        Map<Long, Integer> needed = request.items().stream()
                .collect(Collectors.toMap(ReserveItem::medicineId, ReserveItem::quantity, Integer::sum, LinkedHashMap::new));

        LocalDate today = LocalDate.now();
        Map<Long, List<StockBatch>> candidates = new HashMap<>();
        List<String> shortages = new ArrayList<>();
        needed.forEach((medicineId, qty) -> {
            List<StockBatch> fefo = batches
                    .findByMedicineIdAndExpiryDateAfterAndQuantityGreaterThanOrderByExpiryDateAsc(medicineId, today, 0);
            int available = fefo.stream().mapToInt(StockBatch::getQuantity).sum();
            if (available < qty) {
                shortages.add("medicine " + medicineId + ": requested " + qty + ", available " + available);
            }
            candidates.put(medicineId, fefo);
        });
        if (!shortages.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "Insufficient stock - " + String.join("; ", shortages));
        }

        List<Allocation> allocations = new ArrayList<>();
        needed.forEach((medicineId, qty) -> {
            int remaining = qty;
            for (StockBatch batch : candidates.get(medicineId)) {
                if (remaining == 0) break;
                int take = Math.min(remaining, batch.getQuantity());
                batch.setQuantity(batch.getQuantity() - take);
                reservations.save(new Reservation(request.orderRef(), batch.getId(), medicineId, take));
                allocations.add(new Allocation(medicineId, batch.getId(), batch.getBatchNumber(), batch.getExpiryDate(), take));
                remaining -= take;
            }
        });
        return new ReserveResponse(request.orderRef(), "RESERVED", allocations);
    }

    @Transactional
    public Map<String, Object> release(String orderRef) {
        List<Reservation> list = reservations.findByOrderRefAndReleasedFalse(orderRef);
        int restored = 0;
        for (Reservation r : list) {
            StockBatch batch = batches.findById(r.getBatchId()).orElseThrow();
            batch.setQuantity(batch.getQuantity() + r.getQuantity());
            r.setReleased(true);
            restored += r.getQuantity();
        }
        return Map.of("orderRef", orderRef, "status", "RELEASED", "unitsRestored", restored);
    }

    public List<StockSummary> lowStock(int threshold) {
        return batches.findAll().stream()
                .map(StockBatch::getMedicineId).distinct().sorted()
                .map(this::summary)
                .filter(s -> s.availableQuantity() < threshold)
                .toList();
    }

    public List<StockBatch> nearExpiry(int days) {
        return batches.findByExpiryDateBeforeAndQuantityGreaterThanOrderByExpiryDateAsc(LocalDate.now().plusDays(days), 0);
    }
}
