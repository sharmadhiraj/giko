package com.sharmadhiraj.giko.setup

/** What the person still has to do, in this order. */
enum class SetupStep { WIFI, DEVELOPER_OPTIONS, WIRELESS_DEBUGGING, PAIRING }

fun nextStep(hasWifi: Boolean, hasDeveloperOptions: Boolean, isWirelessDebuggingOn: Boolean) = when {
    !hasWifi -> SetupStep.WIFI
    !hasDeveloperOptions -> SetupStep.DEVELOPER_OPTIONS
    !isWirelessDebuggingOn -> SetupStep.WIRELESS_DEBUGGING
    else -> SetupStep.PAIRING
}

/** The code as the phone expects it, or null. People also type it with a space, or in the digits of their language. */
fun pairingCode(typed: CharSequence): String? =
    typed.filter(Char::isDigit).map(Char::digitToInt).joinToString("").takeIf { it.length == CODE_LENGTH }

private const val CODE_LENGTH = 6
