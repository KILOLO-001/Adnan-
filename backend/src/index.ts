import "dotenv/config";
import express, { Request, Response, NextFunction } from "express";
import admin from "firebase-admin";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import {
  createMonnifyReservedAccount,
  createPaystackDedicatedAccount,
  verifyMonnifySignature,
  verifyPaystackSignature,
  verifyPaystackTransaction,
} from "./gateways";
import {
  dispatchViaClubKonnect,
  dispatchViaVtpass,
  verifyVtpassCustomer,
} from "./providers";

admin.initializeApp();
const databaseId = process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-adnandat-7cc8834e-e08f-422a-9631-62de9ccfad80";
const db = getFirestore(databaseId);

const app = express();

// Raw body capture for webhook HMAC signature verification
app.use(
  express.json({
    verify: (req: any, _res, buf) => {
      req.rawBody = buf;
    },
  })
);

interface AuthedRequest extends Request {
  uid?: string;
  email?: string;
  rawBody?: Buffer;
}

async function requireFirebaseAuth(req: AuthedRequest, res: Response, next: NextFunction) {
  const header = req.headers.authorization || "";
  const token = header.startsWith("Bearer ") ? header.slice(7) : "";
  if (!token) return res.status(401).json({ success: false, message: "Missing Bearer token" });

  try {
    const decoded = await admin.auth().verifyIdToken(token);
    req.uid = decoded.uid;
    req.email = decoded.email || "";
    next();
  } catch {
    res.status(401).json({ success: false, message: "Invalid Firebase ID token" });
  }
}

async function creditWalletAtomically(params: {
  uid: string;
  reference: string;
  amountKobo: number;
  gateway: string;
  channel: string;
  narration: string;
}) {
  const eventId = `${params.gateway}_${params.reference}`;
  await db.runTransaction(async (tx) => {
    const webhookRef = db.collection("webhook_events").doc(eventId);
    const existingEvent = await tx.get(webhookRef);
    if (existingEvent.exists) return; // Idempotent guard against duplicate webhooks

    const userRef = db.collection("users").doc(params.uid);
    const userSnap = await tx.get(userRef);
    if (!userSnap.exists) throw new Error(`User ${params.uid} not found`);

    const beforeKobo = Number(userSnap.data()?.walletBalanceKobo || 0);
    const totalFunded = Number(userSnap.data()?.totalFundedKobo || 0);
    const afterKobo = beforeKobo + params.amountKobo;

    tx.set(webhookRef, {
      reference: params.reference,
      gateway: params.gateway,
      uid: params.uid,
      amountKobo: params.amountKobo,
      processedAt: FieldValue.serverTimestamp(),
    });

    tx.update(userRef, {
      walletBalanceKobo: afterKobo,
      totalFundedKobo: totalFunded + params.amountKobo,
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(db.collection("wallet_ledger").doc(`led_${eventId}`), {
      userId: params.uid,
      reference: params.reference,
      entryType: "CREDIT",
      channel: params.channel,
      gateway: params.gateway,
      amountKobo: params.amountKobo,
      balanceBeforeKobo: beforeKobo,
      balanceAfterKobo: afterKobo,
      narration: params.narration,
      verified: true,
      createdAt: FieldValue.serverTimestamp(),
    });

    tx.set(db.collection("transactions").doc(`tx_${eventId}`), {
      userId: params.uid,
      reference: params.reference,
      category: "WALLET_FUNDING",
      serviceCode: `${params.gateway}_${params.channel}`,
      title: `Wallet Funding (${params.gateway})`,
      beneficiary: userSnap.data()?.email || "Wallet",
      provider: params.gateway,
      amountKobo: params.amountKobo,
      feeKobo: 0,
      balanceBeforeKobo: beforeKobo,
      balanceAfterKobo: afterKobo,
      txType: "CREDIT",
      status: "SUCCESS",
      receiptNote: params.narration,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });

    tx.set(db.collection("users").doc(params.uid).collection("notifications").doc(`not_${eventId}`), {
      userId: params.uid,
      title: `Wallet Credited: ₦${(params.amountKobo / 100).toFixed(2)}`,
      body: `${params.narration} (Ref: ${params.reference})`,
      notifType: "WALLET",
      unread: true,
      createdAt: FieldValue.serverTimestamp(),
    });
  });
}

// 1. Provision Dedicated Virtual Bank Account (Paystack or Monnify)
app.post("/api/wallet/virtual-account", requireFirebaseAuth, async (req: AuthedRequest, res: Response) => {
  try {
    const { gateway, fullName, email, phoneNumber } = req.body;
    const dva =
      gateway === "MONNIFY"
        ? await createMonnifyReservedAccount({ uid: req.uid!, email, fullName })
        : await createPaystackDedicatedAccount({ email, fullName, phoneNumber });

    await db.collection("users").doc(req.uid!).update({
      virtualAccountBank: dva.bankName,
      virtualAccountNumber: dva.accountNumber,
      virtualAccountName: dva.accountName,
      virtualAccountProvider: dva.gateway,
      updatedAt: FieldValue.serverTimestamp(),
    });

    res.json({ success: true, ...dva });
  } catch (err: any) {
    res.status(400).json({ success: false, message: err.message });
  }
});

// 2. Paystack Webhook Handler (HMAC-SHA512 verified)
app.post("/api/webhooks/paystack", async (req: AuthedRequest, res: Response) => {
  if (!verifyPaystackSignature(req.rawBody!, req.headers["x-paystack-signature"] as string | undefined)) {
    return res.status(401).send("Invalid Paystack signature");
  }
  const event = req.body;
  if (event?.event === "charge.success") {
    const data = event.data;
    const email = data?.customer?.email;
    const users = await db.collection("users").where("email", "==", email).limit(1).get();
    if (!users.empty) {
      await creditWalletAtomically({
        uid: users.docs[0].id,
        reference: data.reference,
        amountKobo: Number(data.amount),
        gateway: "PAYSTACK",
        channel: data.channel === "dedicated_nuban" ? "BANK_TRANSFER_DVA" : "DEBIT_CARD",
        narration: `Paystack verified payment (${data.channel})`,
      });
    }
  }
  res.sendStatus(200);
});

// 3. Monnify Webhook Handler (SHA-512 verified)
app.post("/api/webhooks/monnify", async (req: AuthedRequest, res: Response) => {
  if (!verifyMonnifySignature(req.rawBody!, req.headers["monnify-signature"] as string | undefined)) {
    return res.status(401).send("Invalid Monnify signature");
  }
  const event = req.body;
  if (event?.eventType === "SUCCESSFUL_TRANSACTION") {
    const data = event.eventData;
    const email = data?.customer?.email;
    const users = await db.collection("users").where("email", "==", email).limit(1).get();
    if (!users.empty) {
      await creditWalletAtomically({
        uid: users.docs[0].id,
        reference: data.transactionReference,
        amountKobo: Math.round(Number(data.amountPaid) * 100),
        gateway: "MONNIFY",
        channel: data.paymentMethod === "ACCOUNT_TRANSFER" ? "BANK_TRANSFER_DVA" : "DEBIT_CARD",
        narration: `Monnify verified payment (${data.paymentMethod})`,
      });
    }
  }
  res.sendStatus(200);
});

// 4. Verify Payment Reference
app.post("/api/wallet/verify-payment", requireFirebaseAuth, async (req: AuthedRequest, res: Response) => {
  try {
    const { gateway, reference } = req.body;
    const verification = await verifyPaystackTransaction(reference);
    if (verification.verified) {
      await creditWalletAtomically({
        uid: req.uid!,
        reference,
        amountKobo: verification.amountKobo,
        gateway: gateway || "PAYSTACK",
        channel: "DEBIT_CARD",
        narration: "Verified gateway payment",
      });
    }
    res.json({ success: true, verified: verification.verified, amountKobo: verification.amountKobo });
  } catch (err: any) {
    res.status(400).json({ success: false, message: err.message });
  }
});

// 5. Verify Electricity Meter / Cable Smartcard
app.post("/api/vtu/verify-bill-customer", requireFirebaseAuth, async (req: AuthedRequest, res: Response) => {
  try {
    const { serviceCode, billersCode, variationType } = req.body;
    const result = await verifyVtpassCustomer({ serviceID: serviceCode, billersCode, type: variationType });
    res.json(result);
  } catch (err: any) {
    res.status(400).json({ success: false, message: err.message });
  }
});

// 6. Atomic VTU Purchase with Duplicate Prevention & Auto-Refund on Failure
app.post("/api/vtu/purchase", requireFirebaseAuth, async (req: AuthedRequest, res: Response) => {
  const uid = req.uid!;
  const { requestId, category, serviceCode, planCode, beneficiary, amountKobo, provider } = req.body;
  const txRef = db.collection("transactions").doc(`tx_${requestId}`);

  try {
    // Step A: Atomic pre-debit with duplicate requestId check
    await db.runTransaction(async (tx) => {
      if ((await tx.get(txRef)).exists) {
        throw new Error("Duplicate transaction requestId");
      }
      const userRef = db.collection("users").doc(uid);
      const userSnap = await tx.get(userRef);
      const beforeKobo = Number(userSnap.data()?.walletBalanceKobo || 0);
      if (beforeKobo < amountKobo) throw new Error("Insufficient wallet balance");

      tx.update(userRef, {
        walletBalanceKobo: beforeKobo - amountKobo,
        totalSpentKobo: Number(userSnap.data()?.totalSpentKobo || 0) + amountKobo,
        updatedAt: FieldValue.serverTimestamp(),
      });

      tx.set(txRef, {
        userId: uid,
        reference: requestId,
        category,
        serviceCode: planCode,
        title: `${serviceCode} (${planCode})`,
        beneficiary,
        provider,
        amountKobo,
        feeKobo: 0,
        balanceBeforeKobo: beforeKobo,
        balanceAfterKobo: beforeKobo - amountKobo,
        txType: "DEBIT",
        status: "PENDING",
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
    });

    // Step B: Dispatch to VTPass or ClubKonnect
    const dispatch =
      provider === "CLUBKONNECT"
        ? await dispatchViaClubKonnect({
            requestId,
            category,
            networkCode: serviceCode,
            planCode,
            beneficiary,
            amountNaira: Math.round(amountKobo / 100),
          })
        : await dispatchViaVtpass({
            requestId,
            serviceID: planCode,
            billersCode: beneficiary,
            variationCode: planCode,
            amountNaira: Math.round(amountKobo / 100),
            phone: beneficiary,
          });

    if (dispatch.success) {
      await txRef.update({
        status: "SUCCESS",
        tokenOrPin: dispatch.tokenOrPin || null,
        receiptNote: dispatch.message,
        updatedAt: FieldValue.serverTimestamp(),
      });
      res.json({ success: true, reference: requestId, status: "SUCCESS", tokenOrPin: dispatch.tokenOrPin, message: dispatch.message });
    } else {
      // Step C: Atomic refund on provider failure
      await db.runTransaction(async (tx) => {
        const userRef = db.collection("users").doc(uid);
        const userSnap = await tx.get(userRef);
        const current = Number(userSnap.data()?.walletBalanceKobo || 0);
        tx.update(userRef, {
          walletBalanceKobo: current + amountKobo,
          updatedAt: FieldValue.serverTimestamp(),
        });
        tx.update(txRef, {
          status: "REFUNDED",
          receiptNote: `Auto-refunded: ${dispatch.message}`,
          updatedAt: FieldValue.serverTimestamp(),
        });
      });
      res.status(502).json({ success: false, reference: requestId, status: "REFUNDED", message: dispatch.message });
    }
  } catch (err: any) {
    res.status(400).json({ success: false, message: err.message });
  }
});

const port = process.env.PORT || 8080;
app.listen(port, () => {
  console.log(`Adnan Data backend listening on port ${port}`);
});
