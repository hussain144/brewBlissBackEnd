package com.brewbliss.api;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class DeliveryOutletController {
    private final Map<String,Object> delivery = new java.util.HashMap<>();
    private final Map<String,Object> outlet = new java.util.HashMap<>();
    public DeliveryOutletController() {
        delivery.putAll(Map.of("enabled",true,"freeDeliveryThreshold",299.0,"normalCharge",30.0,
                "minimumOrder",0.0,"estimatedMinutes",45,"homeDelivery",true,"pickup",true,"radiusKm",7.0,
                "provider","OpenStreetMap","mapZoom",13));
        outlet.putAll(Map.of("open",true,"latitude",11.4102,"longitude",76.6950,"address","Ooty, Tamil Nadu",
                "manualOverride",true));
    }
    @GetMapping("/delivery/settings") public Map<String,Object> delivery() { return delivery; }
    @PutMapping("/admin/delivery/settings") public Map<String,Object> updateDelivery(@RequestBody Map<String,Object> value) {
        delivery.putAll(value); return delivery;
    }
    @PostMapping("/delivery/check-availability")
    public Map<String,Object> check(@RequestBody Map<String,Object> location) {
        double lat = Double.parseDouble(location.getOrDefault("latitude","0").toString());
        double lon = Double.parseDouble(location.getOrDefault("longitude","0").toString());
        double distance = haversine(lat,lon,(double)outlet.get("latitude"),(double)outlet.get("longitude"));
        boolean available = distance <= 7.0;
        return Map.of("available",available,"distanceKm",Math.round(distance*10)/10.0,
                "message",available?"Delivery available in your area":"Delivery is outside the 7 KM radius");
    }
    @GetMapping("/outlet/status") public Map<String,Object> status() {
        return Map.of("open",outlet.get("open"),"status",(boolean)outlet.get("open")?"OPEN NOW":"CLOSED NOW",
                "timezone","Asia/Kolkata");
    }
    @GetMapping("/outlet/business-hours") public Map<String,Object> hours() {
        return Map.of("Monday-Friday","9 AM–9 PM","Saturday","9 AM–10 PM","Sunday","10 AM–10 PM");
    }
    @PutMapping("/admin/outlet/status") public Map<String,Object> outletStatus(@RequestBody Map<String,Object> value) {
        outlet.putAll(value); return outlet;
    }
    @PutMapping("/admin/outlet/location") public Map<String,Object> outletLocation(@RequestBody Map<String,Object> value) {
        outlet.putAll(value); return outlet;
    }
    private static double haversine(double lat1,double lon1,double lat2,double lon2) {
        double r=6371.0, dLat=Math.toRadians(lat2-lat1), dLon=Math.toRadians(lon2-lon1);
        double a=Math.sin(dLat/2)*Math.sin(dLat/2)+Math.cos(Math.toRadians(lat1))*Math.cos(Math.toRadians(lat2))*Math.sin(dLon/2)*Math.sin(dLon/2);
        return r*2*Math.atan2(Math.sqrt(a),Math.sqrt(1-a));
    }
}
