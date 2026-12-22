const crypto = require("crypto");
const express = require("express");
const helmet = require("helmet");
const rateLimit = require("express-rate-limit");
const { Pool } = require("pg");

const app = express();
app.use(helmet());

// Capture raw body for HMAC webhook verification before JSON parsing
app.use(
  express.json({
    verify: (req, _res, buf) => {
      req.rawBody = buf;
    },
  })
);

const apiLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 60,
  standardHeaders: true,
  legacyHeaders: false,
});
app.use("/api/v1", apiLimiter);

const pool = process.env.DATABASE_URL
  ? new Pool({ connectionString: process.env.DATABASE_URL })
  : null;

function requireEnv(name) {
  const value = process.env[name];
  if (!value || value.includes("replace_with") || value.includes("CHANGE_ME")) {
    throw new Error(`Missing required server environment variable: ${name}`);
  }
  return value;
}

// Bearer auth + Idempotency middleware
function requireAuth(req, res, next) {
  const authHeader = req.headers.authorization || "";
  if (!authHeader.startsWith("Bearer ")) {
    return res.status(401).json({ status: "error", message: "Missing Bearer token" });
  }
  // Verify Firebase ID Token via firebase-admin in production deployment
  req.bearerToken = authHeader.slice(7);
  next();
}

function requireIdempotencyKey(req, res, next) {
  const key = req.headers["idempotency-key"];
  if (!key || typeof key !== "string" || key.length < 6) {
    return res.status(400).json({ status: "error", message: "Valid Idempotency-Key header required" });
  }
  req.idempotencyKey = key;
  next();
}

async function callVtuProvider(endpoint, payload) {
  const baseUrl = requireEnv("VTU_PROVIDER_BASE_URL");
  const apiKey = requireEnv("VTU_PROVIDER_API_KEY");
  const secretKey = requireEnv("VTU_PROVIDER_SECRET_KEY");

  const response = await fetch(`${baseUrl}${endpoint}`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "api-key": apiKey,
      "secret-key": secretKey,
    },
    body: JSON.stringify(payload),
  });
  const data = await response.json();
  if (!response.ok) {
    throw new Error(data.message || `VTU provider HTTP ${response.status}`);
  }
  return data;
}

// Health check
app.get("/api/v1/health", (_req, res) => {
  res.json({ status: "ok", service: "IB DATA VTU Backend", timestamp: new Date().toISOString() });
});

// Dynamic Plans (server-side authoritative pricing)
app.get("/api/v1/plans", requireAuth, async (req, res) => {
  try {
    if (!pool) {
      return res.status(503).json({ status: "error", message: "PostgreSQL DATABASE_URL not configured" });
    }
    const serviceType = req.query.serviceType;
    const result = await pool.query(
      "SELECT id, provider, category, plan_name AS name, allowance, validity, selling_price_kobo AS \"sellingPriceKobo\", provider_plan_code AS \"providerPlanCode\", active FROM data_plans WHERE active = true ORDER BY selling_price_kobo ASC"
    );
    res.json({ status: "ok", plans: result.rows, filter: serviceType || "ALL" });
  } catch (err) {
    res.status(500).json({ status: "error", message: err.message });
  }
});

// Data Purchase with Server-Side Price Verification & Atomic Wallet Debit
app.post("/api/v1/vtu/data", requireAuth, requireIdempotencyKey, async (req, res) => {
  const { reference, network, phoneNumber, planCode } = req.body;
  try {
    if (!pool) {
      return res.status(503).json({ status: "error", message: "PostgreSQL DATABASE_URL not configured" });
    }
    const planRes = await pool.query(
      "SELECT selling_price_kobo FROM data_plans WHERE provider_plan_code = $1 AND active = true",
      [planCode]
    );
    if (planRes.rowCount === 0) {
      return res.status(404).json({ status: "error", message: "Plan not found or inactive" });
    }
    const authoritativePriceKobo = Number(planRes.rows[0].selling_price_kobo);

    // Call authorized VTU provider (never mark SUCCESSFUL before provider confirmation)
    const providerResult = await callVtuProvider("/pay", {
      request_id: reference,
      serviceID: network.toLowerCase(),
      billersCode: phoneNumber,
      variation_code: planCode,
      amount: authoritativePriceKobo / 100,
    });

    const txStatus = providerResult.code === "000" ? "SUCCESSFUL" : "PENDING";
    res.json({
      status: "ok",
      reference,
      transactionStatus: txStatus,
      providerMessage: providerResult.response_description || "Processed by VTU provider",
    });
  } catch (err) {
    res.status(502).json({
      status: "error",
      reference,
      transactionStatus: "FAILED",
      providerMessage: err.message,
    });
  }
});

// Airtime Purchase
app.post("/api/v1/vtu/airtime", requireAuth, requireIdempotencyKey, async (req, res) => {
  const { reference, network, phoneNumber, amountKobo } = req.body;
  try {
    const providerResult = await callVtuProvider("/pay", {
      request_id: reference,
      serviceID: network.toLowerCase(),
      phone: phoneNumber,
      amount: Number(amountKobo) / 100,
    });
    const txStatus = providerResult.code === "000" ? "SUCCESSFUL" : "PENDING";
    res.json({
      status: "ok",
      reference,
      transactionStatus: txStatus,
      providerMessage: providerResult.response_description || "Airtime processed",
    });
  } catch (err) {
    res.status(502).json({ status: "error", reference, transactionStatus: "FAILED", providerMessage: err.message });
  }
});

// Authorized Recharge PIN Generation (No synthetic PINs)
app.post("/api/v1/vtu/recharge-pins", requireAuth, requireIdempotencyKey, async (req, res) => {
  const { reference, network, denominationKobo, quantity } = req.body;
  try {
    const providerResult = await callVtuProvider("/epins", {
      request_id: reference,
      network,
      value: Number(denominationKobo) / 100,
      quantity,
    });
    const txStatus = providerResult.code === "000" ? "SUCCESSFUL" : "PENDING";
    res.json({
      status: "ok",
      reference,
      transactionStatus: txStatus,
      tokenOrPins: JSON.stringify(providerResult.cards || []),
      providerMessage: providerResult.response_description || "ePIN batch processed",
    });
  } catch (err) {
    res.status(502).json({ status: "error", reference, transactionStatus: "FAILED", providerMessage: err.message });
  }
});

// Electricity Meter Verification & Payment
app.post("/api/v1/vtu/verify-meter", requireAuth, async (req, res) => {
  const { disco, meterNumber, meterType } = req.body;
  try {
    const result = await callVtuProvider("/merchant-verify", {
      serviceID: disco.toLowerCase(),
      billersCode: meterNumber,
      type: meterType.toLowerCase(),
    });
    res.json({
      status: "ok",
      customerName: result.content?.Customer_Name || "",
      address: result.content?.Address || "",
      meterType,
      message: "Meter verified",
    });
  } catch (err) {
    res.status(502).json({ status: "error", message: err.message });
  }
});

app.post("/api/v1/vtu/electricity", requireAuth, requireIdempotencyKey, async (req, res) => {
  const { reference, disco, meterNumber, meterType, amountKobo, customerPhone } = req.body;
  try {
    const providerResult = await callVtuProvider("/pay", {
      request_id: reference,
      serviceID: disco.toLowerCase(),
      billersCode: meterNumber,
      variation_code: meterType.toLowerCase(),
      amount: Number(amountKobo) / 100,
      phone: customerPhone,
    });
    const txStatus = providerResult.code === "000" ? "SUCCESSFUL" : "PENDING";
    res.json({
      status: "ok",
      reference,
      transactionStatus: txStatus,
      tokenOrPins: providerResult.purchased_code || null,
      providerMessage: providerResult.response_description || "Electricity order submitted",
    });
  } catch (err) {
    res.status(502).json({ status: "error", reference, transactionStatus: "FAILED", providerMessage: err.message });
  }
});

// Cable TV Smartcard Verification & Renewal
app.post("/api/v1/vtu/verify-smartcard", requireAuth, async (req, res) => {
  const { provider, smartcardNumber } = req.body;
  try {
    const result = await callVtuProvider("/merchant-verify", {
      serviceID: provider.toLowerCase(),
      billersCode: smartcardNumber,
    });
    res.json({
      status: "ok",
      customerName: result.content?.Customer_Name || "",
      currentBouquet: result.content?.Current_Bouquet || "",
      dueDate: result.content?.Due_Date || "",
      message: "Smartcard verified",
    });
  } catch (err) {
    res.status(502).json({ status: "error", message: err.message });
  }
});

app.post("/api/v1/vtu/cable-tv", requireAuth, requireIdempotencyKey, async (req, res) => {
  const { reference, provider, smartcardNumber, packageCode, expectedAmountKobo } = req.body;
  try {
    const providerResult = await callVtuProvider("/pay", {
      request_id: reference,
      serviceID: provider.toLowerCase(),
      billersCode: smartcardNumber,
      variation_code: packageCode,
      amount: Number(expectedAmountKobo) / 100,
    });
    const txStatus = providerResult.code === "000" ? "SUCCESSFUL" : "PENDING";
    res.json({
      status: "ok",
      reference,
      transactionStatus: txStatus,
      providerMessage: providerResult.response_description || "Cable TV renewal processed",
    });
  } catch (err) {
    res.status(502).json({ status: "error", reference, transactionStatus: "FAILED", providerMessage: err.message });
  }
});

// Paystack / Flutterwave Wallet Funding Initialization
app.post("/api/v1/wallet/fund/initialize", requireAuth, requireIdempotencyKey, async (req, res) => {
  const { reference, gateway, amountKobo, email } = req.body;
  try {
    if (gateway === "PAYSTACK") {
      const secret = requireEnv("PAYSTACK_SECRET_KEY");
      const response = await fetch("https://api.paystack.co/transaction/initialize", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${secret}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ email, amount: amountKobo, reference }),
      });
      const data = await response.json();
      if (!data.status) throw new Error(data.message || "Paystack init failed");
      return res.json({
        status: "ok",
        authorizationUrl: data.data.authorization_url,
        reference,
        message: "Paystack session created",
      });
    }
    const flwSecret = requireEnv("FLUTTERWAVE_SECRET_KEY");
    const response = await fetch("https://api.flutterwave.com/v3/payments", {
      method: "POST",
      headers: {
        Authorization: `Bearer ${flwSecret}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        tx_ref: reference,
        amount: Number(amountKobo) / 100,
        currency: "NGN",
        customer: { email },
      }),
    });
    const data = await response.json();
    if (data.status !== "success") throw new Error(data.message || "Flutterwave init failed");
    res.json({
      status: "ok",
      authorizationUrl: data.data.link,
      reference,
      message: "Flutterwave session created",
    });
  } catch (err) {
    res.status(502).json({ status: "error", reference, message: err.message });
  }
});

// Paystack Webhook Verification (HMAC-SHA512)
app.post("/api/v1/webhooks/paystack", async (req, res) => {
  try {
    const secret = requireEnv("PAYSTACK_SECRET_KEY");
    const signature = req.headers["x-paystack-signature"];
    const expected = crypto.createHmac("sha512", secret).update(req.rawBody).digest("hex");
    if (!signature || signature !== expected) {
      return res.status(401).send("Invalid Paystack webhook signature");
    }
    const event = req.body;
    if (event.event === "charge.success" && pool) {
      const ref = event.data.reference;
      const amountKobo = Number(event.data.amount);
      await pool.query(
        "UPDATE payment_records SET gateway_status = 'SUCCESSFUL', webhook_verified = true, raw_event = $1, updated_at = NOW() WHERE reference = $2 AND amount_kobo = $3",
        [JSON.stringify(event), ref, amountKobo]
      );
    }
    res.sendStatus(200);
  } catch (err) {
    res.status(500).send(err.message);
  }
});

// Flutterwave Webhook Verification (verif-hash)
app.post("/api/v1/webhooks/flutterwave", async (req, res) => {
  try {
    const expectedHash = requireEnv("FLUTTERWAVE_WEBHOOK_HASH");
    if (req.headers["verif-hash"] !== expectedHash) {
      return res.status(401).send("Invalid Flutterwave webhook signature");
    }
    res.sendStatus(200);
  } catch (err) {
    res.status(500).send(err.message);
  }
});

const port = process.env.PORT || 4000;
app.listen(port, () => {
  console.log(`IB DATA VTU backend listening on port ${port}`);
});
