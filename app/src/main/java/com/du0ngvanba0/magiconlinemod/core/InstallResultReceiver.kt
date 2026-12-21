package com.du0ngvanba0.magiconlinemod.core

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import java.lang.ref.WeakReference

class InstallResultReceiver : BroadcastReceiver() {
    companion object {
        @Volatile
        private var hostActivityRef: WeakReference<Activity>? = null

        fun setHostActivity(activity: Activity?) {
            hostActivityRef = activity?.let { WeakReference(it) }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    val act = hostActivityRef?.get()
                    if (act != null && !act.isFinishing && !act.isDestroyed) {
                        runCatching { act.startActivity(confirmIntent) }.onFailure {
                            confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(confirmIntent) }
                        }
                    } else {
                        confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(confirmIntent) }
                    }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Toast.makeText(
                    context,
                    L10n.t("Cài đặt APK thành công!", "APK installed successfully!"),
                    Toast.LENGTH_SHORT
                ).show()
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                // User cancelled installation
            }
            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                Toast.makeText(
                    context,
                    L10n.t(
                        "Xung đột chữ ký! Hãy gỡ bản Magic Online cũ trước rồi cài lại.",
                        "Signature conflict! Uninstall the existing Magic Online app first, then install again."
                    ),
                    Toast.LENGTH_LONG
                ).show()
            }
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Code $status"
                Toast.makeText(
                    context,
                    L10n.t("Lỗi cài đặt APK: $msg", "APK install error: $msg"),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
