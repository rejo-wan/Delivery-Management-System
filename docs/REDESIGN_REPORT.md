# UI Redesign Report

## Scope
Visual redesign of the JavaFX UI to follow the supplied reference images (navy landing page, purple Admin, green Customer, purple Delivery Man dashboards). Functionality, workflows, roles, validations, COD rules, charge calculation and search are unchanged. Persistence now saves to CSV (as requested in the prompt's last line).

## Visual changes
* Landing page: animated city backdrop, glass card, three role cards (hover/press), rider and parcel artwork, entrance animation.
* Shared dashboard shell: gradient header with logo, two-tone title, pill Logout/Back buttons, wave footer, staggered entrance animation.
* Welcome banners with artwork (cropped and faded so text never overlaps), gradient quick-action cards with vector icons and hover lift, section cards.
* Admin: System Overview tiles and Order Activity list (derived from real orders), charge-rate card.
* Customer: order summary tiles and a Track Your Order card with a 5-step stepper driven by the selected/first order's real status.
* Delivery Man: CTA buttons, status selector with 3-step progress driven by the focused order's real status.
* Tables, dialogs, inputs restyled via `css/app.css`.
* Things in the reference images that have no matching feature (e.g. "Manage Users") were NOT added.

## CSV persistence
`%USERPROFILE%\DeliveryManagementSystem\settings.csv`, `users.csv`, `orders.csv` (UTF-8 + BOM, RFC 4180 quoting, header rows). Three files instead of one so each opens as a clean table in Excel. A legacy `delivery_data.txt` is imported once if no CSV exists; unreadable CSV is backed up as `.corrupt.bak`.

## Files
Added: `persistence/CsvCodec.java`, `ui/{Icons,Art,Decor,Stepper,StatTile,WelcomeBanner,DashTheme}.java`, `graphics/CityBackdrop.java`, `resources/images/*`, this report.
Rewritten: `persistence/DataStore.java`, `ui/DashboardBase.java`, `ui/LandingView.java`, `resources/css/app.css`.
Modified: `ui/{AdminDashboard,CustomerDashboard,DeliverymanDashboard,Widgets,Motion}.java`, `backend/DeliveryBackend.java` (data directory instead of data file), `App.java` (comment), tests `TestSupport/AccountTest/PersistenceTest`, `run.bat`, README/WORKFLOW_PARITY/MANUAL_UI_CHECKLIST.
Now unused (kept): `graphics/{JourneyPanel,JourneyScene,ParcelScene,ParticleField,Shapes3D,Graphics}.java`.

## Regression testing: what was and was not done
Done:
* 53 JUnit tests pass (backend, accounts, CSV persistence), compiled with javac against OpenJFX 11 + JUnit console launcher.
* Method-by-method comparison against the original source: all `handle*` methods, dialogs, MainWindow navigation and backend methods are byte-identical; the only changed methods differ by display refresh calls (banner/summary/stepper).
* Screenshots of landing, Admin, Customer, Delivery Man (incl. order tables) at 1280x800 and taller, under Xvfb with software rendering.

NOT done (please run the manual checklist in `docs/MANUAL_UI_CHECKLIST.md`):
* The Maven build (`mvnw`) was not run: Maven Central was unreachable in the build environment. Compilation used JavaFX 11, not 21.0.5; Windows 10 was not available.
* No click-through of approve/accept/update-status/mark-received/submit-cash/place-order/search/change-password in the running UI, and no login through AuthDialog.
* Animations were not observed in motion; the 2D fallback renderer was used, so the earlier JavaFX 3D journey scene was replaced by a 2D stepper and not verified on a GPU.
* Dialog restyling (AuthDialog etc.) and very narrow window sizes were not screenshot-checked. Wide tables scroll horizontally at 1280px.
