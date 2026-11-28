package com.epharma.order.service;

import com.epharma.order.client.DownstreamClients;
import com.epharma.order.dto.OrderDtos.*;
import com.epharma.order.exception.ApiException;
import com.epharma.order.model.OrderItem;
import com.epharma.order.model.OrderStatus;
import com.epharma.order.model.PharmaOrder;
import com.epharma.order.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository repository;
    private final DownstreamClients clients;

    public OrderService(OrderRepository repository, DownstreamClients clients) {
        this.repository = repository;
        this.clients = clients;
    }

    /**
     * Order fulfilment orchestration:
     * 1. validate + price every line from the catalog, 2. enforce prescription rule,
     * 3. reserve stock in inventory (FEFO, all-or-nothing), 4. persist as CONFIRMED.
     */
    @Transactional
    public PharmaOrder place(CreateOrderRequest request) {
        PharmaOrder order = new PharmaOrder();
        order.setOrderNumber("ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        order.setCustomerName(request.customerName());
        order.setDeliveryAddress(request.deliveryAddress());
        order.setPrescriptionRef(request.prescriptionRef());

        BigDecimal total = BigDecimal.ZERO;
        for (OrderLine line : request.items()) {
            MedicineInfo med = clients.getMedicine(line.medicineId());
            if (!med.active()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, med.name() + " is discontinued");
            }
            OrderItem item = new OrderItem(med.id(), med.name(), line.quantity(), med.unitPrice(), med.prescriptionRequired());
            order.getItems().add(item);
            total = total.add(item.getLineTotal());
        }

        boolean needsRx = order.getItems().stream().anyMatch(OrderItem::isPrescriptionRequired);
        if (needsRx && (request.prescriptionRef() == null || request.prescriptionRef().isBlank())) {
            List<String> rxItems = order.getItems().stream()
                    .filter(OrderItem::isPrescriptionRequired).map(OrderItem::getMedicineName).toList();
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Prescription required for " + rxItems + " - provide prescriptionRef");
        }

        clients.reserve(new ReserveRequest(order.getOrderNumber(), request.items()));

        order.setTotalAmount(total);
        order.setStatus(OrderStatus.CONFIRMED);
        try {
            return repository.save(order);
        } catch (RuntimeException e) {
            clients.release(order.getOrderNumber()); // compensate: give the stock back
            throw e;
        }
    }

    public List<PharmaOrder> list(OrderStatus status, String customer) {
        if (status != null) return repository.findByStatus(status);
        if (customer != null && !customer.isBlank()) return repository.findByCustomerNameIgnoreCase(customer);
        return repository.findAll();
    }

    public PharmaOrder get(String orderNumber) {
        return repository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order " + orderNumber + " not found"));
    }

    @Transactional
    public PharmaOrder updateStatus(String orderNumber, OrderStatus next) {
        if (next == OrderStatus.CANCELLED) return cancel(orderNumber);
        PharmaOrder order = get(orderNumber);
        checkTransition(order, next);
        order.setStatus(next);
        return repository.save(order);
    }

    @Transactional
    public PharmaOrder cancel(String orderNumber) {
        PharmaOrder order = get(orderNumber);
        checkTransition(order, OrderStatus.CANCELLED);
        clients.release(orderNumber);
        order.setStatus(OrderStatus.CANCELLED);
        return repository.save(order);
    }

    private static void checkTransition(PharmaOrder order, OrderStatus next) {
        if (!order.getStatus().allowedNext().contains(next)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Cannot move order from " + order.getStatus() + " to " + next
                            + " (allowed: " + order.getStatus().allowedNext() + ")");
        }
    }
}
