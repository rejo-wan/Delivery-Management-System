package com.deliveryapp.ui;

/** Per-role look of the dashboards (colour class, header logo, title parts and footer lines). */
enum DashTheme {
    ADMIN("theme-admin", "logo_shield.png", "Admin", " Dashboard", "Manage your system efficiently",
            "Delivery Management System", "Admin Panel", "Smart Management. Better Service."),
    CUSTOMER("theme-customer", "logo_cart.png", "Customer", " Dashboard", "",
            "Shop with confidence", "Secure & Reliable Delivery Service", ""),
    DELIVERYMAN("theme-dm", "logo_rider.png", "Delivery Man", " Dashboard", "",
            "Delivery Management System", "Deliver with Care  •  Serve with Trust", "");

    final String css;
    final String logo;
    final String titleStrong;
    final String titleLight;
    final String subtitle;
    final String footerStrong;
    final String footerNormal;
    final String footerRight;

    DashTheme(String css, String logo, String titleStrong, String titleLight, String subtitle,
              String footerStrong, String footerNormal, String footerRight) {
        this.css = css;
        this.logo = logo;
        this.titleStrong = titleStrong;
        this.titleLight = titleLight;
        this.subtitle = subtitle;
        this.footerStrong = footerStrong;
        this.footerNormal = footerNormal;
        this.footerRight = footerRight;
    }
}
