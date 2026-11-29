package com.brewbliss.api;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class OfferController {
    private final Map<Long,Object> offers = new HashMap<>();
    public OfferController() {
        offers.put(1L, Map.of("id",1,"name","Free Delivery over ₹299","description","Free delivery on eligible orders",
                "discountType","FREE_DELIVERY","active",true));
    }
    @GetMapping("/offers/active") public Collection<Object> active() { return offers.values(); }
    @PostMapping("/admin/offers") public Object create(@RequestBody Map<String,Object> offer) {
        long id = offers.size()+1L; offer.put("id",id); offers.put(id,offer); return offer;
    }
    @PutMapping("/admin/offers/{id}") public Object update(@PathVariable Long id,@RequestBody Map<String,Object> offer) {
        offer.put("id",id); offers.put(id,offer); return offer;
    }
}
