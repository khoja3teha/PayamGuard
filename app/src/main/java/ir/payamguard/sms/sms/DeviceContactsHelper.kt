package ir.payamguard.sms.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import ir.payamguard.sms.domain.SpamFilterEngine
import java.util.concurrent.ConcurrentHashMap

data class DeviceContact(
    val name: String,
    val phone: String
)

object DeviceContactsHelper {
    private val nameCache = ConcurrentHashMap<String, String>()
    private val photoUriCache = ConcurrentHashMap<String, String>()
    private val photoBitmapCache = ConcurrentHashMap<String, Bitmap>()
    private val noPhotoCache = ConcurrentHashMap.newKeySet<String>()
    @Volatile
    private var directoryLoadedAt: Long = 0L

    fun getCachedName(normalizedPhone: String): String? = nameCache[normalizedPhone]

    fun getCachedPhoto(normalizedPhone: String): Bitmap? = photoBitmapCache[normalizedPhone]

    /**
     * Loads all contact display names and photo URIs in a SINGLE fast ContentResolver query
     * instead of hundreds of slow per-thread PhoneLookup IPC calls.
     */
    fun preloadContactDirectory(context: Context, force: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        if (!force && directoryLoadedAt > 0L && (now - directoryLoadedAt) < 120_000L) {
            return false
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return false

        var updated = false
        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val photoIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.PHOTO_THUMBNAIL_URI)
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim() else null
                    val rawNum = if (numIdx >= 0) cursor.getString(numIdx)?.trim() else null
                    if (name.isNullOrBlank() || rawNum.isNullOrBlank()) continue
                    val norm = SpamFilterEngine.normalizePhone(rawNum)
                    if (nameCache.put(norm, name) != name) {
                        updated = true
                    }
                    val photoUri = if (photoIdx >= 0) cursor.getString(photoIdx) else null
                    if (!photoUri.isNullOrBlank()) {
                        photoUriCache[norm] = photoUri
                    }
                }
            }
            directoryLoadedAt = now
        } catch (_: Exception) {
        }
        return updated
    }

    fun decodeCachedPhotoIfAvailable(context: Context, normalizedPhone: String): Bitmap? {
        photoBitmapCache[normalizedPhone]?.let { return it }
        if (noPhotoCache.contains(normalizedPhone)) return null
        val uriStr = photoUriCache[normalizedPhone]
        if (uriStr.isNullOrBlank()) {
            noPhotoCache.add(normalizedPhone)
            return null
        }
        return try {
            val bmp = context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
            if (bmp != null) {
                photoBitmapCache[normalizedPhone] = bmp
            } else {
                noPhotoCache.add(normalizedPhone)
            }
            bmp
        } catch (_: Exception) {
            noPhotoCache.add(normalizedPhone)
            null
        }
    }

    fun lookupContactName(context: Context, phoneNumber: String): String? {
        if (phoneNumber.isBlank()) return null
        val norm = SpamFilterEngine.normalizePhone(phoneNumber)
        nameCache[norm]?.let { return it }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return null
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)?.also { nameCache[norm] = it }
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun lookupContactPhoto(context: Context, phoneNumber: String): Bitmap? {
        if (phoneNumber.isBlank()) return null
        val norm = SpamFilterEngine.normalizePhone(phoneNumber)
        photoBitmapCache[norm]?.let { return it }
        if (noPhotoCache.contains(norm)) return null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return null
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            val photoUriStr = context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.PHOTO_URI),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: run {
                noPhotoCache.add(norm)
                return null
            }

            context.contentResolver.openInputStream(Uri.parse(photoUriStr))?.use { stream ->
                BitmapFactory.decodeStream(stream)?.also { photoBitmapCache[norm] = it }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun loadAllContacts(context: Context): List<DeviceContact> {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) return emptyList()

        val seen = linkedMapOf<String, DeviceContact>()
        try {
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx)?.trim() ?: continue
                    val rawNum = cursor.getString(numIdx)?.trim() ?: continue
                    if (rawNum.isBlank()) continue
                    val norm = SpamFilterEngine.normalizePhone(rawNum)
                    if (!seen.containsKey(norm)) {
                        seen[norm] = DeviceContact(name = name, phone = rawNum)
                        nameCache[norm] = name
                    }
                }
            }
        } catch (_: Exception) {
        }
        return seen.values.toList()
    }
}
