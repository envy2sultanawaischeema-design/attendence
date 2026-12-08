package com.example.attendance.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.attendance.R
import com.example.attendance.data.Repository
import com.example.attendance.databinding.ActivityAdminBinding
import com.example.attendance.model.Role
import com.example.attendance.util.Async
import com.example.attendance.util.DateUtils
import com.example.attendance.util.Session

class AdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminBinding
    private lateinit var repo: Repository
    private lateinit var session: Session

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)
        title = getString(R.string.admin_title)

        repo = Repository(this)
        session = Session(this)

        binding.manageClassesButton.setOnClickListener {
            startActivity(Intent(this, ManageClassesActivity::class.java))
        }
        binding.manageTeachersButton.setOnClickListener {
            startActivity(ManageUsersActivity.intent(this, Role.TEACHER))
        }
        binding.manageStudentsButton.setOnClickListener {
            startActivity(ManageUsersActivity.intent(this, Role.STUDENT))
        }
        binding.reportsButton.setOnClickListener { chooseClassForReport() }
        binding.logoutButton.setOnClickListener { logout(session) }
    }

    override fun onResume() {
        super.onResume()
        loadStats()
    }

    private fun loadStats() {
        Async.run({ repo.counts(DateUtils.todayKey()) }) { result ->
            if (isFinishing) return@run
            result.onSuccess { c ->
                binding.statsText.text = getString(
                    R.string.stats_format, c.students, c.teachers, c.classes, c.markedToday, c.classes,
                )
            }
        }
    }

    private fun chooseClassForReport() {
        Async.run({ repo.getClasses() }) { result ->
            if (isFinishing) return@run
            pickClass(result.getOrDefault(emptyList())) { classRoom ->
                startActivity(ReportActivity.intent(this, classRoom.id))
            }
        }
    }
}
