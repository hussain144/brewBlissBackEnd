package com.brewbliss.domain;

public class Enums {
    public enum RoleName { ROLE_CUSTOMER, ROLE_ADMIN, ROLE_DELIVERY_PARTNER }
    public enum OrderStatus {
        ORDER_PLACED, ORDER_CONFIRMED, PREPARING, READY_FOR_PICKUP,
        DELIVERY_PARTNER_ASSIGNED, PICKED_UP, OUT_FOR_DELIVERY,
        ARRIVING_SOON, DELIVERED, CANCELLED
    }
}
