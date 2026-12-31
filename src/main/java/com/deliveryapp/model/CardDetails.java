package com.deliveryapp.model;

/**
 * Card details as typed at payment. Used only for the payment itself: never saved to the data
 * file or written to logs.
 *
 * @param expiry "MM/YY"
 */
public record CardDetails(String holderName, String number, String expiry, String cvc) {

    @Override
    public String toString() {
        String d = number == null ? "" : number.replaceAll("\\D", "");
        return "card ending in " + (d.length() >= 4 ? d.substring(d.length() - 4) : "????");
    }
}
