module com.deliveryapp {
    requires javafx.controls;
    requires jakarta.mail;

    exports com.deliveryapp;
    opens com.deliveryapp to javafx.graphics;
}
