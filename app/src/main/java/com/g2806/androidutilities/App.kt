package com.g2806.androidutilities

import android.app.Application
import android.os.Build
import com.flyfishxu.kadb.cert.KadbCert
import com.flyfishxu.kadb.cert.OkioFilePrivateKeyStore
import com.g2806.androidutilities.apps.Transfers
import com.g2806.androidutilities.data.SettingsRepository
import com.g2806.androidutilities.local.LocalShell
import java.io.File
import java.security.Security
import okio.Path.Companion.toOkioPath
import org.conscrypt.Conscrypt

class App : Application() {
    val settings by lazy { SettingsRepository(this) }
    val transfers by lazy { Transfers(this) }
    val localShell by lazy { LocalShell(this) }

    override fun onCreate() {
        super.onCreate()
        // Pairing needs TLS 1.3, which Android has from 10.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) Security.insertProviderAt(Conscrypt.newProvider(), 1)
        // The key the paired devices trust. It never leaves this phone (no backup).
        KadbCert.configure(store = OkioFilePrivateKeyStore(File(noBackupFilesDir, "adbkey.pem").toOkioPath()))
    }
}
