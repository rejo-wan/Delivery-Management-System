# Verification: current version

Environment: Linux, JDK 21, system OpenJFX 11 and Jakarta Mail 2.0.0 (Debian). No Windows, no Maven Central, no Gmail access.

| Check | Result |
|---|---|
| Compile (classpath and module mode) | OK |
| JUnit 5 tests | 167 of 167 passed |
| Screen checks, controls driven by a script under a virtual display (fake mail sender) | 42 of 42 passed |
| Email sending to a local test SMTP server with STARTTLS and login | all 3 roles: send, verify, reset, login OK; wrong password, unreachable server, timeout, untrusted certificate and missing settings give clear messages |

**Not verified:** sending through real Gmail; `mvnw` build with the pinned versions (OpenJFX 21.0.5, jakarta.mail 2.0.1);
Windows 10, VS Code, `run.bat`; opening the CSV files in Excel.

---

# Earlier record (previous versions)


Environment of the author: Linux sandbox, OpenJDK + system OpenJFX (Debian package), **no access to Maven Central**, no Windows, no GPU.

## What was run, and the result
| Check | Command (summary) | Result |
|---|---|---|
| Compile all main sources, classpath mode | `javac --module-path /usr/share/openjfx/lib --add-modules javafx.controls …` | OK, no errors |
| Compile with `module-info.java` | `javac --module-path /usr/share/openjfx/lib <all sources>` | OK, no errors |
| Backend / persistence / formatting tests | JUnit 5 console launcher 1.9.1 on the compiled test classes | 48 tests found, 48 passed |
| Launch app as a named module | `java --module-path … -m com.deliveryapp/com.deliveryapp.App` under Xvfb with `-Dprism.order=sw -Ddelivery.graphics=2d` and a temp data dir | Started and ran ~8 s without exceptions (stopped by `pkill`) |
| Headless screenshots (2D fallback, software renderer) | Scene snapshot to PNG | Landing page and customer dashboard with Delivery Journey card rendered; screenshots are **not** included in this archive |

Test fixtures use temporary directories only; the real data file is never read or written by tests.

## NOT verified
* **Maven build** (`mvnw verify`, `javafx:run`): could not run here. `pom.xml`, plugin versions (compiler 3.13.0, surefire 3.5.2, jar 3.4.2, clean 3.4.0, resources 3.3.1, javafx-maven-plugin 0.0.8, JUnit 5.11.3, OpenJFX 21.0.5) and the Maven 3.9.9 wrapper (script-only, wrapper 3.3.2) were written from knowledge and are unverified. The tests were run with JUnit 1.9.1 console, not Surefire, and against the system OpenJFX version (not 21.0.5) — build used the Debian OpenJFX, not the pinned artifact.
* **JavaFX 3D rendering**: 3D code compiles, but no real 3D pipeline was available (Mesa renders blank), so the 3D scenes and journey stages were **never seen**. Framing, lighting and animation of 3D are unchecked.
* **Windows 10**, VS Code tasks/launch configs, `run.bat`, emoji rendering: not run. (Emoji glyphs were also absent in the sandbox screenshots.)
* Dialogs (place order, payment, auth, search, change password) and the admin / delivery-man dashboards were not exercised through the GUI; only compile checks plus the customer dashboard smoke test.
* Source parity of number rounding, `stod` edge cases, and Qt tie rounding is by reasoning, not by comparing with a running Qt build (the original binary was never executed).
* Animations pausing on hide: implemented and code-reviewed; not measured.

## How to verify on Windows
Run `mvnw.cmd verify`, then follow `docs/MANUAL_UI_CHECKLIST.md`.
