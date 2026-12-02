package com.arvix.app

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.ContactsContract
import android.provider.MediaStore

data class ContactHit(val name: String, val number: String)

object Actions {
    fun openApp(c: Context, pkg: String): String {
        val i = if (pkg == "camera") Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA) else c.packageManager.getLaunchIntentForPackage(pkg)
        return if (i == null) "That app is not installed on this phone." else { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); "Opening." }
    }
    fun findContact(c: Context, spoken: String): ContactHit? {
        for (alias in CommandParser.aliases(spoken)) {
            c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$alias%"), null)?.use {
                if (it.moveToFirst()) return ContactHit(it.getString(0), it.getString(1))
            }
        }
        return null
    }
    /** Opens the dialer with the number filled in; the user presses the call button. */
    fun dial(c: Context, number: String) = c.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    /** Opens the chat with the text pre-filled. The user must press send. */
    fun whatsapp(c: Context, number: String, msg: String) {
        val n = number.filter { it.isDigit() }
        c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$n?text=${Uri.encode(msg)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    fun battery(c: Context): String {
        val b = c.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        return "${b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%"
    }
    private var torch = false
    fun flashlight(c: Context): String = try {
        val cm = c.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val next = !torch; cm.setTorchMode(cm.cameraIdList.first(), next); torch = next
        if (next) "Flashlight on." else "Flashlight off."
    } catch (e: Exception) { "Flashlight is not available on this device." }
    fun search(c: Context, q: String) = c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(q)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
