# Workflow parity with the C++ source

Rule used: **where the task description and the C++ source disagree, the source wins.**
"Observed" = read directly in the C++ code. "Assumed" = inferred, not executed (the original binary was never run).

## Preserved (observed in source)
* Roles: admin (only one allowed), customer, deliveryman (NID required at signup). Login checks id + password + role.
* Password minimum of 4 is measured in **bytes** (`std::string::size()`), so e.g. 2 non-ASCII characters can satisfy it.
* Order statuses Placed → Approved → Accepted → In Transit → Delivered; sorting uses a hand-written stable bubble sort on the status string; search uses a linear scan by tracking ID. Both are ported as algorithms (`DeliveryBackend.bubbleSortOrdersByStatus`, `linearSearchOrderByTrackingId`).
* Charge = weight × charge-per-KG; rate editable by admin; payment methods, verification, COD "money received" and "submit cash" steps, admin "Accept Pay".
* Map ordering of users/orders follows `std::map<std::string,…>` (byte order of UTF-8 / code-point order, `Text.STD_STRING_ORDER`).
* Number parsing mimics `stod` (prefix parse); settings are written like `ostream` with precision 6 (`Fmt.general6`); table numbers use Qt `'f'` formatting (`Fmt.qtFixed`).
* File format: `SETTINGS`, `USERS`, `ORDERS` sections, `|` separators with the source's escaping, legacy 3-field users, short legacy order records, empty trailing fields, CRLF input, BOM quirk. A corrupt `USERS` section makes the loader delete and recreate the file (source behaviour). The obsolete `DELIVERY_ORDERS` section is ignored.
* Messages (warnings, info boxes) are copied verbatim from the source.

## UI quirks kept on purpose
* Admin dashboard tables stay as they were after logout/login; customer and delivery-man dashboards hide their tables on entry.
* Search dialog: `exec()` → run the search → `exec()` again to show the result.
* Place-order dialog validates online-payment fields itself; "Both From and To details are required." is checked only **after** the dialog closes.
* Empty states are single-column "Message" tables; delivery-man handlers treat a table with fewer than 7 columns as "no selectable row" (`isMessageOnly`).
* Refreshing a table clears the selection (assumed Qt behaviour).
* Both **Logout** and **< Back** return to the landing page (both call the same callback in the source).

## Differences between the task description and the source (source followed)
* Payment features (method, transaction id, mobile, COD cash flow) exist in the source and are implemented.
* Data location: the task asked for a stable location; the Qt app used the Qt app-data path. Java uses `<user.home>/DeliveryManagementSystem/` as `settings.csv`, `users.csv`, `orders.csv` (a legacy `delivery_data.txt` there is imported once if no CSV exists).
* Status selector for delivery-men offers Accepted / In Transit / Delivered as in the source.

## Known limitations / quirks documented, not repaired
* `Fmt.stod` does not parse hexadecimal floats or `inf`/`nan` spellings that `stod` would accept.
* Rounding of exact ties: Qt formatting is **assumed** to round half-up and iostream half-even; not verified against a running Qt build.
* `QString::trimmed` is modelled by `Text.trimmed` / `qtIsSpace` (QChar::isSpace rules); exotic Unicode spaces were not cross-checked against Qt.
* An unassigned order has assigned id `""`, so the "assigned to you" check passes for an empty assignment (source logic).

## Added (not in the source)
* `graphics/*`: 3D parcel scene, 2D fallback, particle field, Delivery Journey card; `ui/Motion` hover/press feedback and short reveal transitions. These read data only and call no backend mutators.
