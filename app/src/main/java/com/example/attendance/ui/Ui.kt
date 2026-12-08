package com.example.attendance.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import com.example.attendance.R
import com.example.attendance.model.ClassRoom
import com.example.attendance.model.Role
import com.example.attendance.util.Session

fun Context.toast(@StringRes messageRes: Int) {
    Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show()
}

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

/** The start screen for each role. */
fun homeFor(role: Role): Class<out Activity> = when (role) {
    Role.ADMIN -> AdminActivity::class.java
    Role.TEACHER -> TeacherActivity::class.java
    Role.STUDENT -> StudentActivity::class.java
}

/** Clears the saved session and returns to the login screen with a fresh back stack. */
fun Activity.logout(session: Session) {
    session.clear()
    startActivity(
        Intent(this, LoginActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    )
    finish()
}

/** Vertical container for form fields used inside dialogs. */
fun Activity.formLayout(vararg views: View): LinearLayout {
    val container = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(24), dp(8), dp(24), 0)
    }
    for (view in views) {
        container.addView(
            view,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { bottomMargin = dp(12) },
        )
    }
    return container
}

/**
 * Save/cancel dialog that stays open when validation fails.
 * [onSubmit] receives a `done` callback: pass null to close the dialog, or a string resource to show an error.
 */
fun Activity.formDialog(
    @StringRes titleRes: Int,
    content: View,
    onSubmit: (done: (errorRes: Int?) -> Unit) -> Unit,
) {
    val dialog = AlertDialog.Builder(this)
        .setTitle(titleRes)
        .setView(content)
        .setPositiveButton(R.string.action_save, null)
        .setNegativeButton(R.string.action_cancel, null)
        .create()
    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            onSubmit { error ->
                if (error == null) dialog.dismiss() else toast(error)
            }
        }
    }
    dialog.show()
}

fun Activity.confirmDelete(name: String, onConfirm: () -> Unit) {
    AlertDialog.Builder(this)
        .setTitle(R.string.confirm_delete_title)
        .setMessage(getString(R.string.confirm_delete_message, name))
        .setPositiveButton(R.string.action_delete) { _, _ -> onConfirm() }
        .setNegativeButton(R.string.action_cancel, null)
        .show()
}

fun Activity.pickClass(classes: List<ClassRoom>, onPick: (ClassRoom) -> Unit) {
    if (classes.isEmpty()) {
        toast(R.string.no_classes_found)
        return
    }
    AlertDialog.Builder(this)
        .setTitle(R.string.pick_class)
        .setItems(classes.map { it.name }.toTypedArray()) { _, which -> onPick(classes[which]) }
        .show()
}
