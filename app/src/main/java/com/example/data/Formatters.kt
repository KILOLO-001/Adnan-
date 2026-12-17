package com.example.data

import com.google.firebase.Timestamp
import java.security.MessageDigest
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

fun formatNaira(kobo: Long, showDecimal: Boolean = true): String {
    val naira = kobo / 100.0
    val formatter = NumberFormat.getNumberInstance(Locale("en", "NG")).apply {
        minimumFractionDigits = if (showDecimal) 2 else 0
        maximumFractionDigits = if (showDecimal) 2 else 0
    }
    return "₦${formatter.format(naira)}"
}

fun formatTimestamp(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    return sdf.format(date)
}

fun sha256(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
}

fun isValidNigerianPhone(phone: String): Boolean {
    val cleaned = phone.replace("\\s+".toRegex(), "")
    return cleaned.matches(Regex("^(0[789][01]\\d{8}|\\+?234[789][01]\\d{8})$"))
}

fun maskAccountNumber(number: String): String {
    if (number.length < 4) return number
    return "••••••${number.takeLast(4)}"
}
