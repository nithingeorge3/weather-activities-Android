package com.example.weatheractivities.networking

import java.io.IOException
import retrofit2.HttpException
import retrofit2.Response

class InvalidResponseException : IOException("Unable to read the server response.")

internal fun <T : Any> Response<T>.requireBody(): T {
    if (!isSuccessful) throw HttpException(this)
    return body() ?: throw InvalidResponseException()
}
