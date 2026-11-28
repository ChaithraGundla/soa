package com.epharma.order.client;

import com.epharma.order.dto.OrderDtos.MedicineInfo;
import com.epharma.order.dto.OrderDtos.ReserveRequest;
import com.epharma.order.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * Calls to other microservices. Note the URLs use Eureka service names - never host:port.
 */
@Component
public class DownstreamClients {

    private static final String CATALOG = "http://MEDICINE-CATALOG-SERVICE/api/medicines/";
    private static final String INVENTORY = "http://INVENTORY-SERVICE/api/inventory/";

    private final RestTemplate rest;

    public DownstreamClients(RestTemplate rest) {
        this.rest = rest;
    }

    public MedicineInfo getMedicine(Long id) {
        try {
            return rest.getForObject(CATALOG + id, MedicineInfo.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Medicine " + id + " does not exist in catalog");
        } catch (RestClientException | IllegalStateException e) {
            throw unavailable("medicine-catalog-service", e);
        }
    }

    public void reserve(ReserveRequest request) {
        try {
            rest.postForObject(INVENTORY + "reserve", request, Map.class);
        } catch (HttpClientErrorException e) {
            throw new ApiException(HttpStatus.valueOf(e.getStatusCode().value()), messageOf(e));
        } catch (RestClientException | IllegalStateException e) {
            throw unavailable("inventory-service", e);
        }
    }

    public void release(String orderRef) {
        try {
            rest.postForObject(INVENTORY + "release/" + orderRef, null, Map.class);
        } catch (RestClientException | IllegalStateException e) {
            throw unavailable("inventory-service", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static String messageOf(HttpClientErrorException e) {
        try {
            Map<String, Object> body = e.getResponseBodyAs(Map.class);
            if (body != null && body.get("message") != null) return body.get("message").toString();
        } catch (RuntimeException ignored) {
            // fall through
        }
        return e.getStatusText();
    }

    private static ApiException unavailable(String service, Exception e) {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, service + " unavailable: " + e.getMessage());
    }
}
