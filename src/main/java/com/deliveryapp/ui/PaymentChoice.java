package com.deliveryapp.ui;

/** Entry of the payment combo boxes: display text with emoji and the stored value. */
record PaymentChoice(String label, String value) {
    static final PaymentChoice[] ALL = {
            new PaymentChoice("🏠  Cash on Delivery (COD)", "COD"),
            new PaymentChoice("📱  bKash", "bKash"),
            new PaymentChoice("📱  Nagad", "Nagad"),
            new PaymentChoice("📱  Rocket", "Rocket"),
            new PaymentChoice("💳  Card (Visa / Mastercard)", "Card")};

    @Override
    public String toString() {
        return label;
    }
}
