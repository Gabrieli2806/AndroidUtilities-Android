package com.g2806.androidutilities.core

/** Why Android refused an app, in the groups the app has a sentence for. */
enum class InstallProblem {
    /** A newer version is already there. */
    DOWNGRADE,

    /** The same app signed by someone else is there (another store, or a debug build). */
    SIGNATURE,
    STORAGE,

    /** It needs a newer Android. */
    ANDROID_VERSION,

    /** Made for another processor, or without the pieces this model needs. */
    NOT_FOR_DEVICE,

    /** Play Protect, a work policy or the person said no. */
    BLOCKED,
    INVALID_APK,
    OTHER,
}

object Installs {
    private val SESSION = Regex("\\[(\\d+)]")
    private val CODE = Regex("INSTALL_(?:PARSE_)?FAILED_[A-Z0-9_]+")

    /** The id in "Success: created install session [123]". */
    fun sessionId(output: String): Int? = if (output.contains("Success")) SESSION.find(output)?.groupValues?.get(1)?.toInt() else null

    fun succeeded(output: String) = output.trimStart().startsWith("Success")

    /** The INSTALL_FAILED_… in the output of `pm`, or its first line. */
    fun code(output: String): String = CODE.find(output)?.value ?: output.lineSequence().map(String::trim).firstOrNull(String::isNotEmpty).orEmpty()

    fun problem(output: String): InstallProblem = when (code(output)) {
        "INSTALL_FAILED_VERSION_DOWNGRADE" -> InstallProblem.DOWNGRADE
        "INSTALL_FAILED_UPDATE_INCOMPATIBLE", "INSTALL_FAILED_SHARED_USER_INCOMPATIBLE", "INSTALL_FAILED_DUPLICATE_PERMISSION" -> InstallProblem.SIGNATURE
        "INSTALL_FAILED_INSUFFICIENT_STORAGE" -> InstallProblem.STORAGE
        "INSTALL_FAILED_OLDER_SDK", "INSTALL_FAILED_DEPRECATED_SDK_VERSION" -> InstallProblem.ANDROID_VERSION
        "INSTALL_FAILED_NO_MATCHING_ABIS", "INSTALL_FAILED_CPU_ABI_INCOMPATIBLE", "INSTALL_FAILED_MISSING_SPLIT",
        "INSTALL_FAILED_MISSING_FEATURE", "INSTALL_FAILED_MISSING_SHARED_LIBRARY" -> InstallProblem.NOT_FOR_DEVICE
        "INSTALL_FAILED_VERIFICATION_FAILURE", "INSTALL_FAILED_VERIFICATION_TIMEOUT", "INSTALL_FAILED_USER_RESTRICTED",
        "INSTALL_FAILED_ABORTED" -> InstallProblem.BLOCKED
        "INSTALL_FAILED_INVALID_APK" -> InstallProblem.INVALID_APK
        else -> if (code(output).startsWith("INSTALL_PARSE_FAILED")) InstallProblem.INVALID_APK else InstallProblem.OTHER
    }
}
