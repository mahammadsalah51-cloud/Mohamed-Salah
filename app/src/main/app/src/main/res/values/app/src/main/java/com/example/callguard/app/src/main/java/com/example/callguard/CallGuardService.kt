package com.example.callguard

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService

class CallGuardService : CallScreeningService() {

    override fun onScreenCall(details: Call.Details) {
        var response = CallResponse.Builder().build()
        try {
            val store = Store(this)
            if (details.callDirection == Call.Details.DIRECTION_INCOMING && store.enabled) {
                val number = details.handle?.schemeSpecificPart.orEmpty()
                val (isFav, name) = lookup(number)
                val reason = when (store.mode) {
                    "favorites" -> when {
                        number.isBlank() -> "hidden"
                        !isFav -> "not_favorite"
                        else -> null
                    }
                    else -> if (
                        number.isNotBlank() &&
                        store.blacklist().any { Store.sameNumber(it.phone, number) }
                    ) "blacklist" else null
                }
                if (reason != null) {
                    val b = CallResponse.Builder()
                    if (store.action == "reject") {
                        b.setDisallowCall(true).setRejectCall(true)
                    } else {
                        b.setSilenceCall(true)
                    }
                    response = b.setSkipCallLog(false).setSkipNotification(false).build()
                    store.addLog(Entry(name, number, System.currentTimeMillis(), reason))
                }
            }
        } catch (_: Exception) {
            response = CallResponse.Builder().build()
        }
        respondToCall(details, response)
    }

    /** يرجع (هل هو مفضل؟ ، الاسم). لو الصلاحية مش ممنوحة نرجع false to "". */
    private fun lookup(number: String): Pair<Boolean, String> {
        if (number.isBlank()) return false to ""
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            return false to ""
        }
        var fav = false
        var name = ""
        return try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
            contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.STARRED, ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getInt(0) == 1) fav = true
                    if (name.isEmpty()) name = cursor.getString(1).orEmpty()
                }
            }
            fav to name
        } catch (_: Exception) {
            false to ""
        }
    }
}
