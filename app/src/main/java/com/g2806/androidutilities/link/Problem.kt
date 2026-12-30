package com.g2806.androidutilities.link

import com.flyfishxu.kadb.exception.AdbPairAuthException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.TimeoutCancellationException

enum class Failure { UNREACHABLE, NOT_PAIRED, WRONG_CODE, OTHER }

/** What went wrong with the other device, in the kinds the app has a sentence for. */
data class Problem(val failure: Failure, val detail: String = "")

private fun causes(e: Throwable) = generateSequence(e) { it.cause }.take(8)

fun isUnreachable(e: Throwable) = causes(e).any {
    it is TimeoutCancellationException || it is ConnectException || it is SocketTimeoutException || it is NoRouteToHostException || it is UnknownHostException
}

fun problemOf(e: Throwable) = when {
    causes(e).any { it is AdbPairAuthException } -> Problem(Failure.NOT_PAIRED)
    isUnreachable(e) -> Problem(Failure.UNREACHABLE)
    else -> Problem(Failure.OTHER, e.message ?: e.javaClass.simpleName)
}
