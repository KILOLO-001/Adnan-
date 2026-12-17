import crypto from "crypto";
import axios from "axios";

export function verifyPaystackSignature(rawBody: Buffer, signatureHeader: string | undefined): boolean {
  const secret = process.env.PAYSTACK_SECRET_KEY || "";
  if (!secret || !signatureHeader) return false;
  const computed = crypto.createHmac("sha512", secret).update(rawBody).digest("hex");
  return crypto.timingSafeEqual(Buffer.from(computed), Buffer.from(signatureHeader));
}

export function verifyMonnifySignature(rawBody: Buffer, signatureHeader: string | undefined): boolean {
  const secret = process.env.MONNIFY_SECRET_KEY || "";
  if (!secret || !signatureHeader) return false;
  const computed = crypto.createHmac("sha512", secret).update(rawBody).digest("hex");
  return crypto.timingSafeEqual(Buffer.from(computed), Buffer.from(signatureHeader));
}

export async function createPaystackDedicatedAccount(params: {
  email: string;
  fullName: string;
  phoneNumber: string;
}) {
  const secret = process.env.PAYSTACK_SECRET_KEY;
  if (!secret) throw new Error("PAYSTACK_SECRET_KEY not configured");

  const [firstName, ...rest] = params.fullName.trim().split(" ");
  const lastName = rest.join(" ") || "Customer";

  const customerRes = await axios.post(
    "https://api.paystack.co/customer",
    {
      email: params.email,
      first_name: firstName,
      last_name: lastName,
      phone: params.phoneNumber,
    },
    { headers: { Authorization: `Bearer ${secret}` } }
  );

  const customerCode = customerRes.data?.data?.customer_code;
  const dvaRes = await axios.post(
    "https://api.paystack.co/dedicated_account",
    {
      customer: customerCode,
      preferred_bank: process.env.PAYSTACK_DVA_PREFERRED_BANK || "titan-paystack",
    },
    { headers: { Authorization: `Bearer ${secret}` } }
  );

  const acct = dvaRes.data?.data;
  return {
    gateway: "PAYSTACK",
    bankName: acct?.bank?.name || "Paystack-Titan",
    accountNumber: acct?.account_number || "",
    accountName: acct?.account_name || params.fullName,
  };
}

async function getMonnifyToken(): Promise<string> {
  const apiKey = process.env.MONNIFY_API_KEY;
  const secret = process.env.MONNIFY_SECRET_KEY;
  const baseUrl = process.env.MONNIFY_BASE_URL || "https://sandbox.monnify.com";
  if (!apiKey || !secret) throw new Error("Monnify credentials not configured");

  const basic = Buffer.from(`${apiKey}:${secret}`).toString("base64");
  const res = await axios.post(
    `${baseUrl}/api/v1/auth/login`,
    {},
    { headers: { Authorization: `Basic ${basic}` } }
  );
  return res.data.responseBody.accessToken;
}

export async function createMonnifyReservedAccount(params: {
  uid: string;
  email: string;
  fullName: string;
}) {
  const baseUrl = process.env.MONNIFY_BASE_URL || "https://sandbox.monnify.com";
  const contractCode = process.env.MONNIFY_CONTRACT_CODE;
  if (!contractCode) throw new Error("MONNIFY_CONTRACT_CODE not configured");

  const token = await getMonnifyToken();
  const res = await axios.post(
    `${baseUrl}/api/v2/bank-transfer/reserved-accounts`,
    {
      accountReference: `ADN_${params.uid}`,
      accountName: params.fullName,
      currencyCode: "NGN",
      contractCode,
      customerEmail: params.email,
      customerName: params.fullName,
      getAllAvailableBanks: true,
    },
    { headers: { Authorization: `Bearer ${token}` } }
  );

  const account = res.data?.responseBody?.accounts?.[0];
  return {
    gateway: "MONNIFY",
    bankName: account?.bankName || "Wema Bank",
    accountNumber: account?.accountNumber || "",
    accountName: res.data?.responseBody?.accountName || params.fullName,
  };
}

export async function verifyPaystackTransaction(reference: string): Promise<{ verified: boolean; amountKobo: number; email: string }> {
  const secret = process.env.PAYSTACK_SECRET_KEY;
  if (!secret) throw new Error("PAYSTACK_SECRET_KEY not configured");

  const res = await axios.get(`https://api.paystack.co/transaction/verify/${encodeURIComponent(reference)}`, {
    headers: { Authorization: `Bearer ${secret}` },
  });
  const data = res.data?.data;
  return {
    verified: data?.status === "success",
    amountKobo: Number(data?.amount || 0),
    email: data?.customer?.email || "",
  };
}
