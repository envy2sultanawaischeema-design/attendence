package com.example.attendance.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.attendance.R
import com.example.attendance.data.Repository
import com.example.attendance.databinding.ActivityTeacherBinding
import com.example.attendance.model.ClassRoom
import com.example.attendance.util.Async
import com.example.attendance.util.Session

class TeacherActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTeacherBinding
    private lateinit var repo: Repository
    private lateinit var session: Session

    private val adapter = RowAdapter<ClassRoom> { classRoom -> showClassActions(classRoom) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTeacherBinding.inflate(layoutInflater)
        setContentView(binding.root)
        title = getString(R.string.teacher_title)

        repo = Repository(this)
        session = Session(this)

        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter
        binding.logoutButton.setOnClickListener { logout(session) }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        val teacherId = session.userId
        Async.run({
            val user = repo.getUser(teacherId)
            user to repo.getClasses(teacherId)
        }) { result ->
            if (isFinishing) return@run
            val (user, classes) = result.getOrNull() ?: return@run
            if (user == null) {
                logout(session)
                return@run
            }
            binding.welcomeText.text = getString(R.string.welcome_format, user.fullName)
            adapter.submit(classes.map { RowItem(it, it.name, getString(R.string.tap_to_open)) })
            binding.emptyText.visibility = if (classes.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun showClassActions(classRoom: ClassRoom) {
        val actions = arrayOf(
            getString(R.string.action_mark_attendance),
            getString(R.string.action_view_report),
        )
        AlertDialog.Builder(this)
            .setTitle(classRoom.name)
            .setItems(actions) { _, which ->
                val intent = if (which == 0) {
                    MarkAttendanceActivity.intent(this, classRoom.id)
                } else {
                    ReportActivity.intent(this, classRoom.id)
                }
                startActivity(intent)
            }
            .show()
    }
}
