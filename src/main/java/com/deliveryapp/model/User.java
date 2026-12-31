package com.deliveryapp.model;

/**
 * Port of {@code struct User} (models.h). All eight fields are plain strings;
 * role values are "admin", "customer" or "deliveryman".
 */
public final class User {
    public String name = "";
    public String userId = "";
    public String password = "";
    public String role = "";
    public String mobile = "";
    public String email = "";
    public String address = "";
    public String nid = "";

    public User() {
    }

    public User copy() {
        User u = new User();
        u.name = name;
        u.userId = userId;
        u.password = password;
        u.role = role;
        u.mobile = mobile;
        u.email = email;
        u.address = address;
        u.nid = nid;
        return u;
    }
}
