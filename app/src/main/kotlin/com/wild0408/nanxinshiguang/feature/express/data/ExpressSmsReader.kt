package com.wild0408.nanxinshiguang.feature.express.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat
import com.wild0408.nanxinshiguang.core.common.AppDispatchers
import com.wild0408.nanxinshiguang.core.common.AppLog
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

sealed interface ExpressSmsReadResult {
    data class Success(val messages: List<RawSmsMessage>) : ExpressSmsReadResult
    data object PermissionDenied : ExpressSmsReadResult
    data class Failure(val message: String) : ExpressSmsReadResult
}

interface ExpressSmsReader {
    fun hasReadPermission(): Boolean
    suspend fun readInboxSince(sinceMillis: Long, maxCount: Int = 1000): ExpressSmsReadResult
}

private const val SMS_READER_TAG = "ExpressSmsReader"

@Single(binds = [ExpressSmsReader::class])
class AndroidExpressSmsReader(
    private val context: Context,
    private val dispatchers: AppDispatchers,
) : ExpressSmsReader {

    override fun hasReadPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    override suspend fun readInboxSince(
        sinceMillis: Long,
        maxCount: Int,
    ): ExpressSmsReadResult = withContext(dispatchers.io) {
        if (!hasReadPermission()) {
            return@withContext ExpressSmsReadResult.PermissionDenied
        }

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
        )
        val selection = "${Telephony.Sms.DATE} >= ?"
        val selectionArgs = arrayOf(sinceMillis.toString())
        val sortOrder = "${Telephony.Sms.DATE} DESC"

        try {
            val messages = mutableListOf<RawSmsMessage>()
            context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder,
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
                val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)

                while (cursor.moveToNext() && messages.size < maxCount) {
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                    if (body.isBlank()) continue
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else messages.size.toLong()
                    val sender = if (addressIdx >= 0) cursor.getString(addressIdx).orEmpty() else ""
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()
                    messages.add(
                        RawSmsMessage(
                            id = id,
                            sender = sender,
                            body = body,
                            receivedAtMillis = date,
                        ),
                    )
                }
            }
            ExpressSmsReadResult.Success(messages)
        } catch (se: SecurityException) {
            AppLog.w(SMS_READER_TAG, "READ_SMS denied by system: ${se.message}", se)
            ExpressSmsReadResult.PermissionDenied
        } catch (t: Throwable) {
            AppLog.w(SMS_READER_TAG, "Failed to query SMS inbox: ${t.message}", t)
            ExpressSmsReadResult.Failure(t.message.orEmpty())
        }
    }
}
