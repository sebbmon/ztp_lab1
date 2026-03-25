package pl.example.lab1.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pl.example.lab1.model.Product;
import pl.example.lab1.model.ShopOrder;
import pl.example.lab1.store.InMemoryStore;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
public class ShopController {

    private final InMemoryStore store;

    public ShopController(InMemoryStore store) {
        this.store = store;
    }

    @GetMapping("/")
    public Map<String, Object> index() {
        return Map.of(
                "service", "Monolith Shop API",
                "version", "0.1",
                "endpoints", List.of(
                        "GET /products",
                        "POST /products",
                        "GET /orders",
                        "POST /orders"));
    }

    @GetMapping("/health")
    public Map<String, String> getHealth() {
        return Map.of("status", "ok");
    }

    @GetMapping("/products")
    public List<Product> getProducts() {
        return store.getProducts().values().stream().toList();
    }

    @GetMapping("/products/{id}")
    public Product getProduct(@PathVariable long id) {
        Product product = store.getProducts().get(id);
        if (product == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
        }
        return product;
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public Product createProduct(@RequestBody(required = false) Map<String, Object> body) {
        validateBody(body);

        String name = getRequiredString(body, "name");
        double price = getRequiredDoubleGreaterThanZero(body, "price");
        int stock = getRequiredIntGreaterOrEqualToZero(body, "stock");

        long id = store.generateNextProductId();
        Product product = new Product(id, name, price, stock);

        store.getProducts().put(id, product);
        return product;
    }

    @GetMapping("/orders")
    public List<ShopOrder> getOrders() {
        return store.getOrders().values().stream().toList();
    }

    @GetMapping("/orders/{id}")
    public ResponseEntity<?> getOrder(@PathVariable long id) {
        ShopOrder order = store.getOrders().get(id);
        if (order == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Order not found"));
        }
        return ResponseEntity.ok(order);
    }

    @PostMapping("/orders")
    public ResponseEntity<?> createOrder(@RequestBody(required = false) Map<String, Object> body) {
        validateBody(body);

        Long productId = getRequiredLong(body, "productId");
        Product product = store.getProducts().get(productId);
        if (product == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found");
        }

        int quantity = getRequiredIntGreaterThanZero(body, "quantity");

        if (quantity > product.getStock()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "Insufficient stock"));
        }

        product.setStock(product.getStock() - quantity);

        double price = product.getPrice();
        double total = price * quantity;

        long orderId = store.generateNextOrderId();
        ShopOrder order = new ShopOrder(
                orderId,
                productId,
                quantity,
                total,
                Instant.now().toString());

        store.getOrders().put(orderId, order);
        return ResponseEntity.status(HttpStatus.CREATED).body(order);
    }

    // ====== Helper Methods / Validation ======

    private void validateBody(Map<String, Object> body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request body is mandatory");
        }
    }

    private String getRequiredString(Map<String, Object> body, String field) {
        Object value = body.get(field);
        String str = value == null ? null : String.valueOf(value).trim();
        if (str == null || str.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Field '" + field + "' is required and must not be empty");
        }
        return str;
    }

    private double getRequiredDoubleGreaterThanZero(Map<String, Object> body, String field) {
        if (body.get(field) == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + field + "' is required");
        }
        double value;
        try {
            Object val = body.get(field);
            if (val instanceof Number) {
                value = ((Number) val).doubleValue();
            } else {
                value = Double.parseDouble(String.valueOf(val).trim());
            }
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + field + "' must be a number > 0");
        }
        if (value <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + field + "' must be a number > 0");
        }
        return value;
    }

    private int getRequiredIntGreaterOrEqualToZero(Map<String, Object> body, String field) {
        int value = parseRequiredInt(body, field);
        if (value < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + field + "' must be >= 0");
        }
        return value;
    }

    private int getRequiredIntGreaterThanZero(Map<String, Object> body, String field) {
        int value = parseRequiredInt(body, field);
        if (value <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + field + "' must be > 0");
        }
        return value;
    }

    private int parseRequiredInt(Map<String, Object> body, String field) {
        if (body.get(field) == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + field + "' is required");
        }
        Object obj = body.get(field);
        try {
            if (obj instanceof Integer) {
                return (Integer) obj;
            } else if (obj instanceof Number) {
                Number n = (Number) obj;
                if (n.doubleValue() != n.intValue()) {
                    throw new NumberFormatException();
                }
                return n.intValue();
            } else {
                return Integer.parseInt(String.valueOf(obj).trim());
            }
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + field + "' must be an integer");
        }
    }

    private Long getRequiredLong(Map<String, Object> body, String field) {
        if (body.get(field) == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Field '" + field + "' is required");
        }
        Object value = body.get(field);
        try {
            if (value instanceof Number) {
                return ((Number) value).longValue();
            }
            return Long.parseLong(String.valueOf(value).trim());
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid " + field);
        }
    }
}
