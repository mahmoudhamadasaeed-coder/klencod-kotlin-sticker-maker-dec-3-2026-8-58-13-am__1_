package com.example.whatsapp

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

sealed class WhatsAppActionResult {
    data class Launched(val packageName: String) : WhatsAppActionResult()
    data object NotInstalled : WhatsAppActionResult()
    data class Failed(val reason: String) : WhatsAppActionResult()
}

/**
 * Targets ONLY the native WhatsApp / WhatsApp Business apps installed on the phone,
 * never falling back to browser / WhatsApp Web.
 */
object WhatsAppIntegrationHelper {

    const val WHATSAPP_PACKAGE = "com.whatsapp"
    const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"
    private const val ACTION_ENABLE_STICKER_PACK = "com.whatsapp.intent.action.ENABLE_STICKER_PACK"

    fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        val candidates = listOf(WHATSAPP_PACKAGE, WHATSAPP_BUSINESS_PACKAGE)
        for (pkg in candidates) {
            if (isPackageInstalled(pm, pkg)) {
                return pkg
            }
        }
        return null
    }

    fun isWhatsAppInstalled(context: Context): Boolean = findInstalledWhatsAppPackage(context) != null

    fun createAddStickerPackIntent(
        context: Context,
        packId: String,
        packName: String
    ): Pair<Intent?, String?> {
        val targetPkg = findInstalledWhatsAppPackage(context) ?: return null to null
        val intent = Intent(ACTION_ENABLE_STICKER_PACK).apply {
            putExtra("sticker_pack_id", packId)
            putExtra("sticker_pack_authority", StickerContentProvider.AUTHORITY)
            putExtra("sticker_pack_name", packName)
            setPackage(targetPkg)
        }
        return intent to targetPkg
    }

    fun openWhatsAppApp(context: Context): WhatsAppActionResult {
        val targetPkg = findInstalledWhatsAppPackage(context)
            ?: return WhatsAppActionResult.NotInstalled
        val launchIntent = context.packageManager.getLaunchIntentForPackage(targetPkg)
            ?: return WhatsAppActionResult.NotInstalled
        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            WhatsAppActionResult.Launched(targetPkg)
        } catch (e: Exception) {
            WhatsAppActionResult.Failed(e.localizedMessage ?: "تعذر فتح تطبيق واتساب.")
        }
    }

    fun openDeveloperWhatsAppChat(
        context: Context,
        phoneDigits: String,
        message: String
    ): WhatsAppActionResult {
        val targetPkg = findInstalledWhatsAppPackage(context)
            ?: return WhatsAppActionResult.NotInstalled

        val encodedText = Uri.encode(message.ifBlank { "مرحباً، أراسلك من تطبيق Sticker Maker" })
        val deepLink = Uri.parse("whatsapp://send?phone=$phoneDigits&text=$encodedText")
        val intent = Intent(Intent.ACTION_VIEW, deepLink).apply {
            setPackage(targetPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            WhatsAppActionResult.Launched(targetPkg)
        } catch (_: ActivityNotFoundException) {
            WhatsAppActionResult.NotInstalled
        } catch (e: Exception) {
            WhatsAppActionResult.Failed(e.localizedMessage ?: "تعذر فتح المحادثة في واتساب.")
        }
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
