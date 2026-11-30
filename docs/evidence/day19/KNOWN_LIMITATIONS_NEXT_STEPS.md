# Known Limitations and Next Steps

## Project
Store Visit Management System — Week 4 Final Handoff

## Verified Functionality

- Login and assigned store selection.
- Offline task creation and photo capture.
- Room persistence across application restarts.
- WorkManager synchronization after connectivity returns.
- 100 task records synchronized with unique record IDs.
- 50 linked photo records synchronized.
- Saturday offline restart demonstration: 1 task and 1 photo synchronized.
- Backend integration tests: 15/15 passed.
- Android JVM tests: 46/46 passed.
- Connected instrumentation tests: 11/11 passed.
- Final Codex review: APPROVE.

## Known Limitations

### 1. Physical Network Failure Demonstrations

The following scenarios have automated coverage but remain UNVERIFIED end-to-end on the physical OnePlus device:

- Mid-upload network interruption and recovery.
- HTTP 500 failure followed by successful retry.
- HTTP 504-after-save duplicate-free replay.
- HTTP 401 expired-session recovery through re-login.

These must not be reported as physically passed.

### 2. Dynamic Backend IP Address

The local Node.js backend uses the laptop's LAN IP address.

The laptop's IP can change when reconnecting to Wi-Fi.

The demo APK requires the correct backend host during build.

Future improvement:
- Configurable backend URL for development.
- Stable development hostname or network configuration.

### 3. Release Distribution

The verified bootcamp artifact is a debug-signed APK.

The release APK remains unsigned and is not submitted as a tested production release.

Future improvement:
- Production HTTPS backend.
- Secure release signing and distribution.
- Release-specific network configuration.

### 4. Permanent Server Rejections

Permanent HTTP 400 rejections can leave affected operations in a terminal failure state while preserving local records and evidence.

Future improvement:
- Explicit user-driven repair and retry functionality.
- Improved UI for rejected operations.

### 5. Test Backend

The Node.js/SQLite backend is intended for isolated development and bootcamp demonstrations.

It is not presented as a production deployment.

## Recommended Next Steps

1. Complete the four outstanding physical failure-recovery tests.
2. Improve permanent rejection recovery UX.
3. Introduce configurable backend URLs.
4. Configure and validate production HTTPS networking.
5. Prepare a securely signed release build.
6. Obtain trainer review and acceptance.
7. Continue to supervised company-project assignments.

## Final Status

The implemented bootcamp demo and verified automated tests are ready for review.

Physical failure-recovery scenarios and production release preparation remain outstanding and are documented transparently.
