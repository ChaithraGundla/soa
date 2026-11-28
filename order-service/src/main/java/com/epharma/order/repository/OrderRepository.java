package com.epharma.order.repository;

import com.epharma.order.model.OrderStatus;
import com.epharma.order.model.PharmaOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<PharmaOrder, Long> {
    Optional<PharmaOrder> findByOrderNumber(String orderNumber);
    List<PharmaOrder> findByStatus(OrderStatus status);
    List<PharmaOrder> findByCustomerNameIgnoreCase(String customerName);
}
