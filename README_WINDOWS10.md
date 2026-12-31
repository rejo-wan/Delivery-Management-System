# Delivery Management System — Java + JavaFX (Windows 10 x64, VS Code)

A Java 21 / JavaFX 21 port of the C++ Qt6 "DeliveryManagementGUI" (v10). Business rules, roles,
navigation, validation, calculations, storage format and messages follow the C++ source; see
`WORKFLOW_PARITY.md`. Added on top: a JavaFX 3D parcel scene (with a 2D fallback) and an
order-journey card that mirrors the real order status (display only).

## Requirements
* Windows 10 x64
* **JDK 21 (LTS), x64** on `PATH` (any vendor, e.g. Temurin 21). `java -version` must print 21.x.
* Internet access on the first run (Maven wrapper downloads Maven 3.9.9; Maven downloads OpenJFX 21.0.5 and plugins).
* VS Code with the "Extension Pack for Java" (recommended in `.vscode/extensions.json`) — optional.

No separate Maven or JavaFX SDK install is needed.

## Shortest way to run
1. Unzip the archive.
2. Double-click `run.bat` (or in a terminal inside the folder: `mvnw.cmd javafx:run`).

In VS Code: *File → Open Folder…*, then *Terminal → Run Task… → "Run app (javafx:run)"*.
The launch configurations in `.vscode/launch.json` start `com.deliveryapp.App` directly through the Java extension.

## Set up the password-reset email (Gmail)
The app reads two Windows environment variables. Nothing is stored in the project.

1. In your Google Account: *Security* → turn on *2-Step Verification* → create an **App Password** (16 letters).
2. Open Command Prompt and run (use your own values):
   ```
   setx GMAIL_SENDER_EMAIL "your-address@gmail.com"
   setx GMAIL_APP_PASSWORD "your-16-letter-app-password"
   ```
3. Close **all** terminals and VS Code, then start the app again. `setx` does not change windows that are already open.

Server: `smtp.gmail.com:587`, STARTTLS required. Dependency: `com.sun.mail:jakarta.mail:2.0.1`
(Maven downloads it automatically on the next run).
Never put the app password in source code, screenshots or shared files. If it has been shared, delete it in
Google Account and create a new one.

### Test Forgot Password
1. Sign up an account (any role) with an email address you can open.
2. Log out, open that portal, click **Forgot Password**, enter the email, click **Send OTP**.
3. Type the 6-digit code, choose a new password (8+ characters, a letter and a number), then log in with it.

Rules: code valid 5 minutes; resend after 60 seconds; 5 wrong attempts cancel the code; at most 5 codes per hour.
An unregistered email shows the same message as a registered one, but nothing is sent.

## Input rules
| Field | Rule |
|---|---|
| Name | Bangla or English letters; spaces, dots, hyphens, apostrophes |
| User ID | `A-Z a-z 0-9` only, up to 30, unique |
| Mobile | 11 digits starting 013–019 (`+8801…` is converted) |
| Email | valid format; unique within the same account type |
| Address | meaningful text, Bangla or English |
| NID (delivery man) | digits only; 10, 13 or 17; unique |
| Parcel weight | more than 0, not above the admin's maximum, up to 2 decimals |

The admin sets the charge per KG and the maximum weight (default 30 KG) in **Delivery Configuration** at the
bottom of the Admin dashboard. Price = weight × charge per KG.

## Build and test
```
mvnw.cmd verify
```
Tests are plain JUnit 5 and only use temporary directories; they never touch your real data file.

## Where data is stored
`%USERPROFILE%\DeliveryManagementSystem\` as CSV files (`settings.csv`, `users.csv`, `orders.csv`, `password_resets.csv`; UTF-8 with header rows, openable in Excel).
* Passwords and codes are stored only as hashes. Phone and NID values are written as `="01711196925"` so Excel keeps the leading zero.
* On the first start with older data, the app first copies it to `backup-before-upgrade\<time>\`, then hashes passwords and restores missing leading zeros on mobile numbers. Close Excel before starting the app.
* Override the folder: `-Ddelivery.data.dir=C:\some\folder` (e.g. `mvnw.cmd javafx:run -Djavafx.args="-Ddelivery.data.dir=C:\tmp\dms"`).
* The Qt app stored its file under Qt's app-data location, not here. **If an old `delivery_data.txt` is placed in the folder above and no CSV files exist yet, it is imported automatically on first start and saved as CSV.** No accounts or data file are shipped; the first admin is created through the Admin → Sign Up tab.
* Build and test never overwrite the data file.

## Graphics
* 3D: `Box` + `PhongMaterial`, `PerspectiveCamera`, lights, depth-buffered `SubScene`. JavaFX transitions only.
* If `ConditionalFeature.SCENE3D` is unavailable (or you pass `-Ddelivery.graphics=2d`), an isometric 2D scene is drawn instead.
* Animations pause when their screen is hidden or the window closes.
* The "Delivery Journey" card (customer and delivery-man dashboards, and the Search dialog on a hit) reads the order status
  from the backend: Placed → Approved → Accepted → In Transit → Delivered. It never changes an order.

## Troubleshooting
* `java` not found / wrong version: install JDK 21 x64, open a new terminal.
* Download errors on first run: corporate proxy — configure Maven proxy in `%USERPROFILE%\.m2\settings.xml`.
* Blank or odd 3D area: run with `-Ddelivery.graphics=2d`, or update the GPU driver.
* Emoji icons rely on the Windows "Segoe UI Emoji" font (present on Windows 10).

## UI redesign (visual only)

The interface was restyled (landing page, Admin, Customer and Delivery Man dashboards) to follow the supplied reference images. Handlers, navigation, roles, validations, COD rules, charge calculation and search are unchanged; all figures shown (overview tiles, order activity, order tracker, delivery progress) are computed from the real orders. Artwork lives in `src/main/resources/images/`, styling in `src/main/resources/css/app.css`. The old JavaFX-3D classes in `com.deliveryapp.graphics` are no longer used by the UI and are kept only for reference.

## Login portal and Place New Order redesign
See `CHANGELOG.md` for the changed files, test coverage and known differences.
