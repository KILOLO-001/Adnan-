package com.example.data

import com.example.model.ServicePlan
import com.example.model.ServiceProviderConfig

object DefaultCatalogSeed {
    val defaultProviders: List<ServiceProviderConfig> = listOf(
        ServiceProviderConfig(
            id = "provider_vtpass",
            code = "VTPASS",
            displayName = "VTPass Live API",
            category = "VTU",
            active = true,
            priority = 1L,
            healthStatus = "OPERATIONAL",
            webhookEnabled = true,
        ),
        ServiceProviderConfig(
            id = "provider_clubkonnect",
            code = "CLUBKONNECT",
            displayName = "ClubKonnect VTU",
            category = "VTU",
            active = true,
            priority = 2L,
            healthStatus = "OPERATIONAL",
            webhookEnabled = true,
        ),
        ServiceProviderConfig(
            id = "provider_paystack",
            code = "PAYSTACK",
            displayName = "Paystack Titan & Card",
            category = "PAYMENT_GATEWAY",
            active = true,
            priority = 1L,
            healthStatus = "OPERATIONAL",
            webhookEnabled = true,
        ),
        ServiceProviderConfig(
            id = "provider_monnify",
            code = "MONNIFY",
            displayName = "Monnify Virtual Accounts",
            category = "PAYMENT_GATEWAY",
            active = true,
            priority = 2L,
            healthStatus = "OPERATIONAL",
            webhookEnabled = true,
        ),
    )

    val defaultPlans: List<ServicePlan> = listOf(
        // MTN Data
        ServicePlan("mtn_500mb_sme", "DATA", "MTN", "MTN-SME-500", "MTN 500MB SME", "30 Days", 13500L, 16000L, "CLUBKONNECT", true, 1L),
        ServicePlan("mtn_1gb_sme", "DATA", "MTN", "MTN-SME-1GB", "MTN 1GB SME", "30 Days", 26000L, 29000L, "CLUBKONNECT", true, 2L),
        ServicePlan("mtn_2gb_sme", "DATA", "MTN", "MTN-SME-2GB", "MTN 2GB SME", "30 Days", 52000L, 58000L, "CLUBKONNECT", true, 3L),
        ServicePlan("mtn_5gb_cg", "DATA", "MTN", "MTN-CG-5GB", "MTN 5GB Corporate", "30 Days", 128000L, 142000L, "VTPASS", true, 4L),
        ServicePlan("mtn_10gb_cg", "DATA", "MTN", "MTN-CG-10GB", "MTN 10GB Corporate", "30 Days", 255000L, 280000L, "VTPASS", true, 5L),

        // Airtel Data
        ServicePlan("airtel_1gb_cg", "DATA", "AIRTEL", "AIR-CG-1GB", "Airtel 1GB Corporate", "30 Days", 27500L, 31000L, "VTPASS", true, 10L),
        ServicePlan("airtel_2gb_cg", "DATA", "AIRTEL", "AIR-CG-2GB", "Airtel 2GB Corporate", "30 Days", 55000L, 61000L, "VTPASS", true, 11L),
        ServicePlan("airtel_5gb_cg", "DATA", "AIRTEL", "AIR-CG-5GB", "Airtel 5GB Corporate", "30 Days", 135000L, 148000L, "VTPASS", true, 12L),

        // Glo Data
        ServicePlan("glo_1gb_cg", "DATA", "GLO", "GLO-CG-1GB", "Glo 1GB Corporate", "30 Days", 25500L, 28500L, "CLUBKONNECT", true, 20L),
        ServicePlan("glo_2gb_cg", "DATA", "GLO", "GLO-CG-2GB", "Glo 2GB Corporate", "30 Days", 51000L, 57000L, "CLUBKONNECT", true, 21L),
        ServicePlan("glo_5gb_cg", "DATA", "GLO", "GLO-CG-5GB", "Glo 5GB Mega", "30 Days", 125000L, 140000L, "VTPASS", true, 22L),

        // 9mobile Data
        ServicePlan("9mobile_1gb", "DATA", "9MOBILE", "9MOB-1GB", "9mobile 1GB Corporate", "30 Days", 21000L, 25000L, "CLUBKONNECT", true, 30L),
        ServicePlan("9mobile_2gb", "DATA", "9MOBILE", "9MOB-2GB", "9mobile 2GB Corporate", "30 Days", 42000L, 49000L, "CLUBKONNECT", true, 31L),

        // Airtime presets
        ServicePlan("airtime_100", "AIRTIME", "AIRTIME", "VTU-100", "₦100 Instant Airtime", "Instant", 9700L, 9900L, "VTPASS", true, 40L),
        ServicePlan("airtime_500", "AIRTIME", "AIRTIME", "VTU-500", "₦500 Instant Airtime", "Instant", 48500L, 49200L, "VTPASS", true, 41L),
        ServicePlan("airtime_1000", "AIRTIME", "AIRTIME", "VTU-1000", "₦1,000 Instant Airtime", "Instant", 97000L, 98500L, "VTPASS", true, 42L),
        ServicePlan("airtime_2000", "AIRTIME", "AIRTIME", "VTU-2000", "₦2,000 Instant Airtime", "Instant", 194000L, 197000L, "VTPASS", true, 43L),

        // Electricity
        ServicePlan("ikedc_prepaid", "ELECTRICITY", "ELECTRICITY", "ikeja-electric", "IKEDC Ikeja Electric (Prepaid)", "Token", 198000L, 200000L, "VTPASS", true, 50L),
        ServicePlan("ekedc_prepaid", "ELECTRICITY", "ELECTRICITY", "eko-electric", "EKEDC Eko Electric (Prepaid)", "Token", 198000L, 200000L, "VTPASS", true, 51L),
        ServicePlan("aedc_prepaid", "ELECTRICITY", "ELECTRICITY", "abuja-electric", "AEDC Abuja Electric (Prepaid)", "Token", 198000L, 200000L, "VTPASS", true, 52L),
        ServicePlan("kedco_prepaid", "ELECTRICITY", "ELECTRICITY", "kano-electric", "KEDCO Kano Electric (Prepaid)", "Token", 198000L, 200000L, "VTPASS", true, 53L),

        // Cable TV
        ServicePlan("dstv_padi", "CABLE_TV", "DSTV", "dstv-padi", "DStv Padi Bouquet", "1 Month", 350000L, 360000L, "VTPASS", true, 60L),
        ServicePlan("dstv_yanga", "CABLE_TV", "DSTV", "dstv-yanga", "DStv Yanga Bouquet", "1 Month", 500000L, 510000L, "VTPASS", true, 61L),
        ServicePlan("dstv_confam", "CABLE_TV", "DSTV", "dstv-confam", "DStv Confam Bouquet", "1 Month", 910000L, 930000L, "VTPASS", true, 62L),
        ServicePlan("gotv_jolli", "CABLE_TV", "GOTV", "gotv-jolli", "GOtv Jolli Package", "1 Month", 470000L, 485000L, "VTPASS", true, 63L),
        ServicePlan("gotv_max", "CABLE_TV", "GOTV", "gotv-max", "GOtv Max Package", "1 Month", 700000L, 720000L, "VTPASS", true, 64L),
        ServicePlan("startimes_basic", "CABLE_TV", "STARTIMES", "startimes-basic", "Startimes Basic Bouquet", "1 Month", 320000L, 330000L, "CLUBKONNECT", true, 65L),
        ServicePlan("startimes_smart", "CABLE_TV", "STARTIMES", "startimes-smart", "Startimes Smart Bouquet", "1 Month", 410000L, 420000L, "CLUBKONNECT", true, 66L),

        // Exam PINs & Education
        ServicePlan("waec_pin", "EXAM_PIN", "EXAM_PIN", "waec", "WAEC Result Checker PIN", "Instant PIN", 335000L, 350000L, "VTPASS", true, 70L),
        ServicePlan("neco_pin", "EXAM_PIN", "EXAM_PIN", "neco", "NECO Result Token", "Instant PIN", 115000L, 125000L, "CLUBKONNECT", true, 71L),
        ServicePlan("jamb_pin", "EXAM_PIN", "EXAM_PIN", "jamb", "JAMB UTME e-PIN", "Instant PIN", 610000L, 620000L, "VTPASS", true, 72L),
        ServicePlan("edu_nabteb", "EDUCATION", "EDUCATION", "nabteb", "NABTEB Result Checker PIN", "Instant PIN", 95000L, 105000L, "CLUBKONNECT", true, 80L),
        ServicePlan("edu_nysc_verify", "EDUCATION", "EDUCATION", "edu-verify", "NYSC / Transcript Verification Voucher", "Voucher", 240000L, 260000L, "VTPASS", true, 81L),
    )
}
