package com.example.admin.mfs

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Telephony
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Metadata-rich representation of an existing SMS in the Admin device inbox,
 * used strictly by the owner to inspect real bKash/Nagad Sender Addresses & bodies.
 * Never uploaded to any server automatically.
 */
data class DeviceSmsItem(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val dateMs: Long,
    val type: Int,
    val subId: String,
    val serviceCenter: String,
    val read: Boolean,
)

object AdminSmsInboxReader {
    fun hasReadSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    suspend fun loadRecentInbox(context: Context, limit: Int = 150): Result<List<DeviceSmsItem>> =
        withContext(Dispatchers.IO) {
            if (!hasReadSmsPermission(context)) {
                return@withContext Result.failure(SecurityException("READ_SMS permission not granted."))
            }
            runCatching {
                val items = mutableListOf<DeviceSmsItem>()
                val projection = arrayOf(
                    Telephony.Sms._ID,
                    Telephony.Sms.THREAD_ID,
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE,
                    Telephony.Sms.TYPE,
                    Telephony.Sms.SUBSCRIPTION_ID,
                    Telephony.Sms.SERVICE_CENTER,
                    Telephony.Sms.READ,
                )
                val uri: Uri = Telephony.Sms.Inbox.CONTENT_URI
                context.contentResolver.query(
                    uri,
                    projection,
                    null,
                    null,
                    "${Telephony.Sms.DATE} DESC",
                )?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
                    val threadIdx = cursor.getColumnIndex(Telephony.Sms.THREAD_ID)
                    val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                    val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                    val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                    val typeIdx = cursor.getColumnIndex(Telephony.Sms.TYPE)
                    val subIdx = cursor.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)
                    val scIdx = cursor.getColumnIndex(Telephony.Sms.SERVICE_CENTER)
                    val readIdx = cursor.getColumnIndex(Telephony.Sms.READ)

                    var count = 0
                    while (cursor.moveToNext() && count < limit) {
                        items += DeviceSmsItem(
                            id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L,
                            threadId = if (threadIdx >= 0) cursor.getLong(threadIdx) else 0L,
                            address = if (addrIdx >= 0) cursor.getString(addrIdx).orEmpty() else "",
                            body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else "",
                            dateMs = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L,
                            type = if (typeIdx >= 0) cursor.getInt(typeIdx) else 1,
                            subId = if (subIdx >= 0 && !cursor.isNull(subIdx)) cursor.getString(subIdx).orEmpty() else "—",
                            serviceCenter = if (scIdx >= 0) cursor.getString(scIdx).orEmpty().ifBlank { "—" } else "—",
                            read = readIdx >= 0 && cursor.getInt(readIdx) == 1,
                        )
                        count++
                    }
                }
                items
            }
        }
}
