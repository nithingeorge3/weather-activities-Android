package com.example.weatheractivities.presentation

import java.io.InterruptedIOException
import java.net.SocketException
import java.net.UnknownHostException

/** Transport diagnostics belong outside the UI; null selects the screen's localized retry message. */
internal fun Exception.presentationMessage(): String? = when (this) {
    is UnknownHostException, is SocketException, is InterruptedIOException -> null
    else -> localizedMessage?.takeIf(String::isNotBlank)
}
