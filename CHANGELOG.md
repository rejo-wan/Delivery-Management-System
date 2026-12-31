# Changelog: Gmail OTP password reset, Bangladesh validation, delivery configuration

## Added (under src/main/java/com/deliveryapp/)
* `mail/` - EmailService, MailConfig, MailSender, MailException, OtpEmail
* `backend/OtpService.java`, `backend/PasswordResetService.java`
* `security/PasswordHasher.java` (PBKDF2-HMAC-SHA512)
* `validation/Validators.java`
* `model/Contact.java`
* `persistence/PhoneText.java`, `persistence/UpgradeBackup.java`
* `ui/PasswordResetDialog.java`

## Modified
* `backend/DeliveryBackend.java`, `backend/Results.java`, `model/Order.java`
* `persistence/DataStore.java`, `DeliveryData.java`, `CsvCodec.java`
* `ui/AuthDialog`, `PlaceOrderDialog`, `AdminDashboard`, `CustomerDashboard`, `PaymentDialog`, `MainWindow`
* `App.java`, `module-info.java`, `pom.xml`, `css/app.css`, `css/portal.css`
* Tests: updated `AccountTest`, `OrderFlowTest`, `PersistenceTest`, `TestSupport`;
  new `ValidationTest`, `UpgradeTest`, `PasswordResetTest`, `FakeMail`, `TestClock`

## Behaviour changes
* The on-screen demo OTP is gone; codes are sent by email.
* Passwords are stored as hashes.
* Customers and delivery men must give an address.
* Orders need sender and receiver name, phone and address. Six new columns at the end of `orders.csv`.
* Damaged data is no longer reset: unusable rows are kept, and an unreadable file blocks saving.
* Existing accounts keep working, even if their old values would fail the new rules.

---

# Earlier: login portals and Place New Order redesign

## Scope
Only four dialogs changed look: Admin, Customer and Delivery Man **Login / Sign Up**, and **Place New Order**.
Dashboards, message boxes, password-reset prompts and other dialogs are unchanged.

## Modified files (under src/main/)
* `java/com/deliveryapp/ui/AuthDialog.java` - layout code only.
* `java/com/deliveryapp/ui/PlaceOrderDialog.java` - layout code only.
* `java/com/deliveryapp/ui/Icons.java` - new vector icons added; existing ones untouched.

## New files
* `java/com/deliveryapp/ui/Skin.java` - scalable canvas, artwork loading, animations.
* `resources/css/portal.css` - styles for these four dialogs only (`app.css` unchanged).
* `resources/images/portal/` - background art, emblems, map pins and parcel, cut from the supplied reference images.
  Text inside the illustrations (e.g. "Fast Delivery, Happier You") is part of the picture.

## Unchanged
`pom.xml`, dependencies (none added), backend, persistence, models, data format, navigation, event handlers.
`handleLogin`, `handleSignup`, `handleForgotPassword`, `updateTotal`, `onPaymentMethodChanged`, the Place Order /
Cancel handlers and the portal event wiring are textually identical to the original.

## Animations
Entrance fade/rise/scale, floating map pin and parcel, drifting light spots and particles, button hover/press
scaling and colour change, blue input focus glow. Loops stop when the dialog closes.
Disable motion with the JVM property `-Ddelivery.animations=off`.
No loading spinner (the existing operations finish immediately) and no animated Login/Sign Up transition.

## Differences from the reference images
* No "Remember Me", password eye toggle or second "Forgot Password?" link: the app has no such features.
* "Back to Main Menu" is kept although the references omit it.
* The payment list keeps its original item text, so its icons are the system emoji, not the reference artwork.
* Online payment shows Transaction ID and Payment Mobile side by side, in place of the COD note.
* Fonts follow the system (Segoe UI on Windows); card shapes and illustrations are close, not pixel-identical.

## Testing done (Linux, JDK 21, OpenJFX 11, virtual display, software rendering)
* 53 of 53 existing JUnit tests pass; module compile succeeds.
* 46 of 46 scripted real mouse/keyboard checks pass at 1920x1080 and at 1366x768: portal open/close, sign-up for all
  three roles, login, wrong password, wrong role, second-admin block, admin OTP password reset, weight spinner and
  live total, Cancel, Esc, required-field checks, COD / bKash / Nagad / Rocket orders and the saved CSV rows.
* Screenshots checked for all four screens, plus one resized Place New Order window.

## Not tested - please check on your PC
* `mvnw` / `run.bat` build with OpenJFX 21.0.5 (Maven Central was blocked here).
* Windows 10: fonts, emoji, display scaling, multiple monitors.
* Animation smoothness and CPU/GPU use on real hardware.
* Customer and delivery-man password reset; clicking through dashboard actions (approve, assign, accept,
  status updates, payments). That code was not edited and the backend tests pass.
* Logging in with your own existing data file (the storage code was not edited).

## Run
Install JDK 21 x64, unzip, double-click `run.bat` (or `mvnw.cmd javafx:run`). First run needs internet.
To keep a safe copy first, back up `%USERPROFILE%\DeliveryManagementSystem`.
