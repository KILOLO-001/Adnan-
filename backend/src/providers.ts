import axios from "axios";

export interface VtuDispatchResult {
  success: boolean;
  providerReference: string;
  tokenOrPin?: string;
  message: string;
}

export async function verifyVtpassCustomer(params: {
  serviceID: string;
  billersCode: string;
  type?: string;
}) {
  const baseUrl = process.env.VTPASS_BASE_URL || "https://sandbox.vtpass.com/api";
  const res = await axios.post(
    `${baseUrl}/merchant-verify`,
    {
      serviceID: params.serviceID,
      billersCode: params.billersCode,
      type: params.type,
    },
    {
      headers: {
        "api-key": process.env.VTPASS_API_KEY || "",
        "secret-key": process.env.VTPASS_SECRET_KEY || "",
      },
    }
  );
  const content = res.data?.content || {};
  return {
    success: Boolean(content.Customer_Name),
    customerName: content.Customer_Name || "",
    address: content.Address || "",
    currentBouquet: content.Current_Bouquet || "",
  };
}

export async function dispatchViaVtpass(params: {
  requestId: string;
  serviceID: string;
  billersCode: string;
  variationCode: string;
  amountNaira: number;
  phone: string;
}): Promise<VtuDispatchResult> {
  const baseUrl = process.env.VTPASS_BASE_URL || "https://sandbox.vtpass.com/api";
  const res = await axios.post(
    `${baseUrl}/pay`,
    {
      request_id: params.requestId,
      serviceID: params.serviceID,
      billersCode: params.billersCode,
      variation_code: params.variationCode,
      amount: params.amountNaira,
      phone: params.phone,
    },
    {
      headers: {
        "api-key": process.env.VTPASS_API_KEY || "",
        "secret-key": process.env.VTPASS_SECRET_KEY || "",
      },
    }
  );

  const code = res.data?.code;
  const tx = res.data?.content?.transactions;
  const ok = code === "000" && tx?.status === "delivered";
  const token = res.data?.purchased_code || res.data?.Token || undefined;
  return {
    success: ok,
    providerReference: tx?.transactionId || params.requestId,
    tokenOrPin: token,
    message: res.data?.response_description || (ok ? "Delivered" : "VTPass delivery failed"),
  };
}

export async function dispatchViaClubKonnect(params: {
  requestId: string;
  category: string;
  networkCode: string;
  planCode: string;
  beneficiary: string;
  amountNaira: number;
}): Promise<VtuDispatchResult> {
  const baseUrl = process.env.CLUBKONNECT_BASE_URL || "https://www.nellobytesystems.com";
  const userId = process.env.CLUBKONNECT_USER_ID || "";
  const apiKey = process.env.CLUBKONNECT_API_KEY || "";

  const endpoint =
    params.category === "AIRTIME"
      ? `${baseUrl}/APIAirtimeV1.asp`
      : `${baseUrl}/APIDatabundleV1.asp`;

  const res = await axios.get(endpoint, {
    params: {
      UserID: userId,
      APIKey: apiKey,
      MobileNetwork: params.networkCode,
      DataPlan: params.planCode,
      Amount: params.amountNaira,
      MobileNumber: params.beneficiary,
      RequestID: params.requestId,
    },
  });

  const status = String(res.data?.status || "");
  const ok = status === "ORDER_RECEIVED" || status === "ORDER_COMPLETED";
  return {
    success: ok,
    providerReference: String(res.data?.orderid || params.requestId),
    message: String(res.data?.status || "ClubKonnect response"),
  };
}
