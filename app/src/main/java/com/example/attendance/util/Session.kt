package com.example.attendance.util

import android.content.Context
import com.example.attendance.model.Role
import com.example.attendance.model.User

/** Remembers who is logged in between app launches. */
class Session(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("session", Context.MODE_PRIVATE)

    fun save(user: User) {
        prefs.edit()
            .putLong(KEY_USER_ID, user.id)
            .putString(KEY_ROLE, user.role.name)
            .apply()
    }

    val userId: Long
        get() = prefs.getLong(KEY_USER_ID, NO_USER)

    val role: Role?
        get() = prefs.getString(KEY_ROLE, null)?.let { runCatching { Role.valueOf(it) }.getOrNull() }

    val isLoggedIn: Boolean
        get() = userId != NO_USER && role != null

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_ROLE = "role"
        const val NO_USER = -1L
    }
}
