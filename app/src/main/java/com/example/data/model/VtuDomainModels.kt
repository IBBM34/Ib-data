package com.example.data.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AirtelRed
import com.example.ui.theme.Emerald700
import com.example.ui.theme.GloGreen
import com.example.ui.theme.MtnYellow
import com.example.ui.theme.NineMobileGreen
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

enum class NetworkProvider(
    val code: String,
    val displayName: String,
    val accentColor: Color,
    val prefixes: Set<String>
) {
    MTN(
        code = "MTN",
        displayName = "MTN Nigeria",
        accentColor = MtnYellow,
        prefixes = setOf(
            "0803", "0806", "0703", "0706", "0813", "0816", "0810", "0814",
            "0903", "0906", "0913", "0916", "0702", "0704"
        )
    ),
    AIRTEL(
        code = "AIRTEL",
        displayName = "Airtel Nigeria",
        accentColor = AirtelRed,
        prefixes = setOf(
            "0802", "0808", "0708", "0812", "0701", "0902", "0901", "0904",
            "0907", "0912", "0911"
        )
    ),
    GLO(
        code = "GLO",
        displayName = "Glo Mobile",
        accentColor = GloGreen,
        prefixes = setOf("0805", "0807", "0705", "0815", "0811", "0905", "0915")
    ),
    NINE_MOBILE(
        code = "9MOBILE",
        displayName = "9mobile",
        accentColor = NineMobileGreen,
        prefixes = setOf("0809", "0818", "0817", "0909", "0908")
    );

    companion object {
        fun fromCode(raw: String): NetworkProvider =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: MTN

        fun detectFromPhone(rawPhone: String): NetworkProvider? {
            val normalized = NigerianValidators.normalizePhone(rawPhone)
            if (normalized.length < 4) return null
            val prefix = normalized.take(4)
            return entries.firstOrNull { prefix in it.prefixes }
        }
    }
}

enum class ElectricityDisco(
    val code: String,
    val displayName: String,
    val region: String
) {
    AEDC("AEDC", "Abuja Electricity (AEDC)", "FCT, Kogi, Nasarawa, Niger"),
    EKEDC("EKEDC", "Eko Electricity (EKEDC)", "Lagos South"),
    IKEDC("IKEDC", "Ikeja Electric (IKEDC)", "Lagos Mainland & North"),
    IBEDC("IBEDC", "Ibadan Electricity (IBEDC)", "Oyo, Ogun, Osun, Kwara"),
    PHED("PHED", "Port Harcourt (PHED)", "Rivers, Bayelsa, Akwa Ibom, Cross River"),
    KEDCO("KEDCO", "Kano Electricity (KEDCO)", "Kano, Katsina, Jigawa"),
    BEDC("BEDC", "Benin Electricity (BEDC)", "Edo, Delta, Ondo, Ekiti"),
    JED("JED", "Jos Electricity (JED)", "Plateau, Bauchi, Benue, Gombe"),
    EEDC("EEDC", "Enugu Electricity (EEDC)", "Enugu, Anambra, Imo, Abia, Ebonyi");

    companion object {
        fun fromCode(raw: String): ElectricityDisco =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: AEDC
    }
}

enum class CableProvider(
    val code: String,
    val displayName: String,
    val accentColor: Color
) {
    DSTV("DSTV", "DStv", Color(0xFF0077C8)),
    GOTV("GOTV", "GOtv", Emerald700),
    STARTIMES("STARTIMES", "StarTimes", Color(0xFFEA580C));

    companion object {
        fun fromCode(raw: String): CableProvider =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: DSTV
    }
}

object NairaFormatter {
    private val nairaLocale = Locale("en", "NG")

    fun formatKobo(kobo: Long): String {
        val naira = kobo / 100.0
        val nf = NumberFormat.getNumberInstance(nairaLocale).apply {
            minimumFractionDigits = if (kobo % 100L == 0L) 0 else 2
            maximumFractionDigits = 2
        }
        return "₦${nf.format(naira)}"
    }

    fun formatKoboWithDecimals(kobo: Long): String {
        val naira = kobo / 100.0
        val nf = NumberFormat.getNumberInstance(nairaLocale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "₦${nf.format(naira)}"
    }
}

object NigerianValidators {
    fun normalizePhone(input: String): String {
        val digits = input.filter { it.isDigit() }
        return when {
            digits.startsWith("234") && digits.length >= 13 -> "0" + digits.drop(3).take(10)
            digits.startsWith("0") -> digits.take(11)
            digits.length == 10 -> "0$digits"
            else -> digits.take(11)
        }
    }

    fun isValidNigerianPhone(input: String): Boolean {
        val normalized = normalizePhone(input)
        return normalized.length == 11 &&
            (normalized.startsWith("07") || normalized.startsWith("08") || normalized.startsWith("09"))
    }

    fun isValidMeterNumber(input: String): Boolean {
        val digits = input.filter { it.isDigit() }
        return digits.length in 10..13
    }

    fun isValidSmartcard(input: String): Boolean {
        val digits = input.filter { it.isDigit() }
        return digits.length in 10..12
    }

    fun generateIdempotencyReference(prefix: String): String {
        val shortUuid = UUID.randomUUID().toString().replace("-", "").take(10).uppercase()
        val ts = (System.currentTimeMillis() / 1000L).toString().takeLast(6)
        return "IBD_${prefix.uppercase()}_${ts}_$shortUuid"
    }

    fun generateReferralCode(fullName: String, uid: String): String {
        val namePart = fullName.uppercase().filter { it.isLetterOrDigit() }.take(4).ifEmpty { "USER" }
        val uidPart = uid.uppercase().filter { it.isLetterOrDigit() }.takeLast(4).ifEmpty { "0001" }
        return "IBD$namePart$uidPart"
    }
}
