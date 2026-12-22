# IB DATA — Nigerian VTU & Bill Payment Platform

**Tagline:** Smart Data. Easy Payments.  
**Brand Palette:** Emerald Green (`#055039`), Crisp White (`#FFFFFF`), Metallic Gold (`#D4AF37`)

## Architecture Overview

1. **Android Client (`app/`)**:
   - **UI:** Jetpack Compose + Material Design 3 (`IBDataTheme` with Light & Dark modes), bundled `Outfit`, `Plus Jakarta Sans`, and `JetBrains Mono` typography, and adaptive `NavigationBar` / `NavigationRail` across 5 tabs (`Home`, `Services`, `Transactions`, `Wallet`, `Profile`).
   - **Authentication & Cloud Data:** Google Sign-In via Jetpack `CredentialManager` (`GetSignInWithGoogleOption`) + Firebase Auth + Cloud Firestore (`R.string.firestore_database_id`) enforced by zero-trust `firestore.rules`.
   - **Services:** Data Subscription (with automatic Nigerian prefix detection for MTN, Airtel, Glo, 9mobile), Airtime Recharge, Authorized Recharge Card e-PINs, Electricity (AEDC, EKEDC, IKEDC, IBEDC, PHED, KEDCO, BEDC, JED, EEDC with meter verification), Cable TV (DStv, GOtv, StarTimes with smartcard verification), Wallet (Paystack/Flutterwave initialization), Referrals, Support Tickets + WhatsApp link, and RBAC Admin Dashboard with CSV/HTML report exports.
2. **Backend Service (`backend/`)**:
   - `backend/server.js`: Express API proxy with `helmet`, `express-rate-limit`, `Idempotency-Key` enforcement, server-side plan price verification, Paystack HMAC-SHA512 webhook verification, Flutterwave `verif-hash` verification, and VTU provider calls.
   - `backend/schema.sql`: Complete 16-table PostgreSQL / Supabase schema with kobo integer accounting, unique references, and Row Level Security (RLS) policies.

## Security & Credentials Configuration

Private API keys (`VTU_PROVIDER_API_KEY`, `VTU_PROVIDER_SECRET_KEY`, `PAYSTACK_SECRET_KEY`, `FLUTTERWAVE_SECRET_KEY`, `SUPABASE_SERVICE_ROLE_KEY`) **must stay strictly on the backend** in `backend/.env` (never inside the Android APK).

1. Deploy `backend/` to your Node.js host (Cloud Run, Render, Railway, or Fly.io) and apply `backend/schema.sql` to PostgreSQL/Supabase.
2. Copy `backend/.env.example` to `backend/.env` and fill in your authorized Nigerian VTU provider and Paystack/Flutterwave server keys.
3. Update `IB_DATA_API_BASE_URL` in `app/build.gradle.kts` to point to your deployed backend HTTPS URL.
4. Transactions created without a live backend remain `PENDING` and never fabricate fake success statuses, recharge PINs, or electricity tokens.

## Testing & Verification

- **Firestore Security Rules Emulator Tests:**
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```
- **Android Unit & Robolectric Tests:**
  ```bash
  gradle :app:testDebugUnitTest
  ```
- **Android Debug Compilation:**
  ```bash
  gradle :app:compileDebugKotlin
  ```
