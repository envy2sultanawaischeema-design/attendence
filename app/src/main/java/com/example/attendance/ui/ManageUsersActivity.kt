package com.example.attendance.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.attendance.R
import com.example.attendance.data.Repository
import com.example.attendance.databinding.ActivityManageListBinding
import com.example.attendance.model.Role
import com.example.attendance.model.UserRow
import com.example.attendance.util.Async

/** Lists and manages teachers or students, depending on the [EXTRA_ROLE] passed in. */
class ManageUsersActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageListBinding
    private lateinit var repo: Repository
    private lateinit var role: Role

    private val adapter = RowAdapter<UserRow> { row ->
        confirmDelete(row.user.fullName) {
            Async.run({ repo.deleteUser(row.user.id) }) { _ ->
                if (!isFinishing) reload()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        role = runCatching { Role.valueOf(intent.getStringExtra(EXTRA_ROLE) ?: "") }
            .getOrDefault(Role.STUDENT)
        title = getString(
            if (role == Role.TEACHER) R.string.manage_teachers_title else R.string.manage_students_title,
        )

        repo = Repository(this)
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter
        binding.addFab.setOnClickListener { showAddDialog() }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        Async.run({ repo.getUsers(role) }) { result ->
            if (isFinishing) return@run
            val rows = result.getOrDefault(emptyList())
            adapter.submit(
                rows.map { row ->
                    RowItem(
                        item = row,
                        title = row.user.fullName,
                        subtitle = if (role == Role.STUDENT) {
                            getString(
                                R.string.roll_format,
                                row.user.rollNo ?: "-",
                                row.className ?: getString(R.string.no_class_assigned),
                            )
                        } else {
                            row.user.username
                        },
                    )
                }
            )
            binding.emptyText.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun showAddDialog() {
        val isStudent = role == Role.STUDENT
        Async.run({ repo.getClasses() }) { result ->
            if (isFinishing) return@run
            val classes = result.getOrDefault(emptyList())

            val fullName = EditText(this).apply { hint = getString(R.string.hint_full_name) }
            val username = EditText(this).apply { hint = getString(R.string.hint_username) }
            val password = EditText(this).apply {
                hint = getString(R.string.hint_password)
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            val views = mutableListOf<View>(fullName, username, password)

            val rollNo = if (isStudent) EditText(this).apply { hint = getString(R.string.hint_roll_no) } else null
            val classSpinner = if (isStudent) {
                Spinner(this).apply {
                    adapter = ArrayAdapter(
                        this@ManageUsersActivity,
                        android.R.layout.simple_spinner_dropdown_item,
                        classes.map { it.name },
                    )
                }
            } else {
                null
            }
            if (rollNo != null) views += rollNo
            if (classSpinner != null) {
                views += TextView(this).apply { text = getString(R.string.label_class) }
                views += classSpinner
            }

            formDialog(R.string.action_add, formLayout(*views.toTypedArray())) { done ->
                val name = fullName.text.toString().trim()
                val user = username.text.toString().trim()
                val pass = password.text.toString()
                val roll = rollNo?.text?.toString()?.trim().orEmpty()
                val classId = classSpinner?.let { classes.getOrNull(it.selectedItemPosition)?.id }

                when {
                    name.isEmpty() || user.isEmpty() || pass.isEmpty() -> done(R.string.error_required)
                    isStudent && roll.isEmpty() -> done(R.string.error_required)
                    isStudent && classId == null -> done(R.string.error_select_class)
                    pass.length < MIN_PASSWORD_LENGTH -> done(R.string.error_password_short)
                    else -> Async.run({
                        repo.addUser(user, pass, name, role, if (isStudent) roll else null, classId)
                    }) { saved ->
                        if (!isFinishing) {
                            if (saved.getOrDefault(false)) {
                                done(null)
                                reload()
                            } else {
                                done(R.string.error_username_taken)
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_ROLE = "role"
        private const val MIN_PASSWORD_LENGTH = 6

        fun intent(context: Context, role: Role): Intent =
            Intent(context, ManageUsersActivity::class.java).putExtra(EXTRA_ROLE, role.name)
    }
}
