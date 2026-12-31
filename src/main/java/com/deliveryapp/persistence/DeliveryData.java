package com.deliveryapp.persistence;

import com.deliveryapp.model.Order;
import com.deliveryapp.model.User;
import com.deliveryapp.util.Text;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * In-memory state held by the backend: the two std::map containers and the charge rate.
 * TreeMaps use std::string ordering so iteration order equals the C++ std::map order.
 */
public final class DeliveryData {
    public final TreeMap<String, User> users = new TreeMap<>(Text.STD_STRING_ORDER);
    public final TreeMap<String, Order> orders = new TreeMap<>(Text.STD_STRING_ORDER);
    public static final double DEFAULT_CHARGE_PER_KG = 50.0;
    public static final double DEFAULT_MAX_WEIGHT_KG = 30.0;

    public double chargePerKg = DEFAULT_CHARGE_PER_KG;
    public double maxWeightKg = DEFAULT_MAX_WEIGHT_KG;

    /** Settings this version does not know about; written back unchanged. */
    public final Map<String, List<String>> otherSettings = new LinkedHashMap<>();
    /** User and order rows that could not be understood; written back unchanged so nothing is lost. */
    public final List<List<String>> unreadUsers = new ArrayList<>();
    public final List<List<String>> unreadOrders = new ArrayList<>();
    /** Set by loading when stored values are in an older form and should be rewritten (after a backup). */
    public boolean upgradeNeeded;

    public void reset() {
        users.clear();
        orders.clear();
        chargePerKg = DEFAULT_CHARGE_PER_KG;
        maxWeightKg = DEFAULT_MAX_WEIGHT_KG;
        otherSettings.clear();
        unreadUsers.clear();
        unreadOrders.clear();
        upgradeNeeded = false;
    }
}
