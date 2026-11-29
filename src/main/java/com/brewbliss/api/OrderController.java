package com.brewbliss.api;
import com.brewbliss.domain.Inventory;
import com.brewbliss.domain.Product;
import com.brewbliss.repository.InventoryRepository;
import com.brewbliss.repository.ProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@RestController
@RequestMapping("/api")
public class OrderController {
    private final ProductRepository products;
    private final InventoryRepository inventories;
    private final Map<String,Map<String,Object>> orders = new HashMap<>();
    private final AtomicLong sequence = new AtomicLong(1000);
    public OrderController(ProductRepository products, InventoryRepository inventories) {
        this.products=products; this.inventories=inventories;
    }
    public record OrderItemRequest(Long productId, int quantity) {}
    public record OrderRequest(String customerName, String mobile, String email, String address,
                               String deliveryType, String instructions,
                               BigDecimal latitude, BigDecimal longitude,
                               List<OrderItemRequest> items, String couponCode) {}

    @PostMapping("/orders")
    @Transactional
    public Map<String,Object> create(@RequestBody OrderRequest request) {
        if (request.items()==null || request.items().isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cart is empty");
        BigDecimal subtotal=BigDecimal.ZERO;
        List<Map<String,Object>> itemResponses=new ArrayList<>();
        for (OrderItemRequest item : request.items()) {
            Product product=products.findById(item.productId()).orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
            Inventory inventory=inventories.findByProductId(product.getId()).orElseThrow();
            if (item.quantity()<1 || item.quantity()>inventory.getAvailableQuantity())
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Insufficient stock for "+product.getName());
            inventory.setAvailableQuantity(inventory.getAvailableQuantity()-item.quantity());
            inventories.save(inventory);
            BigDecimal price=product.getDiscountPrice()!=null?product.getDiscountPrice():product.getPrice();
            subtotal=subtotal.add(price.multiply(BigDecimal.valueOf(item.quantity())));
            itemResponses.add(Map.of("productId",product.getId(),"name",product.getName(),"quantity",item.quantity(),"price",price));
        }
        BigDecimal delivery=subtotal.compareTo(BigDecimal.valueOf(299))>=0?BigDecimal.ZERO:BigDecimal.valueOf(30);
        if ("PICKUP".equalsIgnoreCase(request.deliveryType())) delivery=BigDecimal.ZERO;
        String number="BB-"+sequence.incrementAndGet();
        Map<String,Object> order=new LinkedHashMap<>();
        order.put("orderNumber",number); order.put("status","ORDER_PLACED");
        order.put("customerName",request.customerName()); order.put("mobile",request.mobile());
        order.put("address",request.address()); order.put("items",itemResponses);
        order.put("subtotal",subtotal); order.put("discount",BigDecimal.ZERO);
        order.put("deliveryCharge",delivery); order.put("finalAmount",subtotal.add(delivery));
        order.put("createdAt",Instant.now().toString());
        orders.put(number,order);
        return order;
    }
    @GetMapping("/customer/orders")
    public Collection<Map<String,Object>> customerOrders() { return orders.values(); }
    @GetMapping("/customer/orders/{orderId}/tracking")
    public Map<String,Object> tracking(@PathVariable String orderId) {
        Map<String,Object> order=orders.get(orderId);
        if (order==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Order not found");
        Map<String,Object> tracking=new LinkedHashMap<>(order);
        tracking.put("timeline",List.of(
            Map.of("status","ORDER_PLACED","description","Order placed","time",order.get("createdAt")),
            Map.of("status","ORDER_CONFIRMED","description","Order confirmed","time",order.get("createdAt"))
        ));
        tracking.put("eta","45–60 minutes");
        return tracking;
    }
    @GetMapping("/admin/orders") public Collection<Map<String,Object>> all() { return orders.values(); }
    @PutMapping("/admin/orders/{orderId}/status")
    public Map<String,Object> status(@PathVariable String orderId,@RequestBody Map<String,Object> request) {
        Map<String,Object> order=orders.get(orderId);
        if (order==null) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Order not found");
        order.put("status",request.getOrDefault("status","ORDER_CONFIRMED"));
        return order;
    }
}
