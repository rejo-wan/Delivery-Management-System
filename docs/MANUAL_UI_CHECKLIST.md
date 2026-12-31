# Manual UI checklist (run on Windows 10; not executed by the author)
1. `run.bat` starts; landing page shows nav bar, card with Admin / Customer / Delivery Man, footer text.
2. Wide window (≥ 1060 px): 3D parcels beside the card; narrow window: they disappear. Minimum size 480×640.
3. Admin sign-up creates the first admin; a second admin sign-up is refused.
4. Customer: place order (cash and online), Select Payment, View My Orders, Search, Change Password, Logout / < Back.
5. Admin: approve, Accept Pay, charge rate change, search, deliveryman info dialog.
6. Delivery man: available orders → accept → In Transit → Delivered; COD mark money received → submit cash.
7. Journey card follows the status after each step in step 4–6 and never changes anything itself.
8. Hide a view (Logout) and confirm CPU use drops (animations paused).
9. `-Ddelivery.graphics=2d` shows 2D scenes.
10. Restart: data persists in the CSV files `settings.csv`, `users.csv` and `orders.csv` in `%USERPROFILE%\DeliveryManagementSystem`.
