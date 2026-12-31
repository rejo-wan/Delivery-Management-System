package com.deliveryapp.model;

/**
 * Port of {@code struct Order} (models.h), including the four payment fields
 * that exist in the attached source (payment_method, payment_status,
 * transaction_id, payment_mobile). Tracking IDs are the map keys and are not
 * part of this object, exactly as in the C++ source.
 */
public final class Order {
    public String fromDetails = "";
    public String toDetails = "";
    public String status = "";
    public String customerId = "";
    public double weightKg = 0.0;
    public double deliveryCharge = 0.0;
    public String assignedDeliverymanId = "";

    /** COD | bKash | Nagad | Rocket | "" */
    public String paymentMethod = "";
    /** "", Pending, Money Received, Submitted, Payment Done, Verification Pending */
    public String paymentStatus = "";
    /** online payment only */
    public String transactionId = "";
    /** mobile used for online payment */
    public String paymentMobile = "";

    /** Separate sender/receiver details; empty on orders created before they were collected. */
    public String senderName = "";
    public String senderPhone = "";
    public String senderAddress = "";
    public String receiverName = "";
    public String receiverPhone = "";
    public String receiverAddress = "";

    public Order() {
    }

    public Order copy() {
        Order o = new Order();
        o.fromDetails = fromDetails;
        o.toDetails = toDetails;
        o.status = status;
        o.customerId = customerId;
        o.weightKg = weightKg;
        o.deliveryCharge = deliveryCharge;
        o.assignedDeliverymanId = assignedDeliverymanId;
        o.paymentMethod = paymentMethod;
        o.paymentStatus = paymentStatus;
        o.transactionId = transactionId;
        o.paymentMobile = paymentMobile;
        o.senderName = senderName;
        o.senderPhone = senderPhone;
        o.senderAddress = senderAddress;
        o.receiverName = receiverName;
        o.receiverPhone = receiverPhone;
        o.receiverAddress = receiverAddress;
        return o;
    }
}
