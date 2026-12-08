package com.example.attendance.ui

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.attendance.R
import com.example.attendance.data.Repository
import com.example.attendance.databinding.ActivityStudentBinding
import com.example.attendance.model.AttendanceRecord
import com.example.attendance.util.Async
import com.example.attendance.util.AttendanceCalculator
import com.example.attendance.util.AttendanceCalculator.Summary
import com.example.attendance.util.Session
import com.example.attendance.model.User

class StudentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStudentBinding
    private lateinit var repo: Repository
    private lateinit var session: Session

    private val adapter = RowAdapter<AttendanceRecord> { /* read-only history */ }

    private data class Dashboard(
        val user: User,
        val className: String?,
        val summary: Summary,
        val records: List<AttendanceRecord>,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStudentBinding.inflate(layoutInflater)
        setContentView(binding.root)
        title = getString(R.string.student_title)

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
        val studentId = session.userId
        Async.run({
            val user = repo.getUser(studentId) ?: return@run null
            val className = user.classId?.let { repo.findClass(it)?.name }
            val records = repo.studentRecords(user.id)
            Dashboard(user, className, AttendanceCalculator.summarize(records.map { it.status }), records)
        }) { result ->
            if (isFinishing) return@run
            val dashboard = result.getOrNull()
            if (dashboard == null) {
                logout(session)
                return@run
            }
            bind(dashboard)
        }
    }

    private fun bind(d: Dashboard) {
        binding.nameText.text = d.user.fullName
        binding.rollText.text = getString(R.string.roll_label_format, d.user.rollNo ?: "-")
        binding.classText.text = getString(R.string.class_label_format, d.className ?: getString(R.string.label_none))
        binding.percentText.text = AttendanceCalculator.formatPercent(d.summary.percent)
        binding.countsText.text = getString(
            R.string.counts_format,
            d.summary.present, d.summary.absent, d.summary.late, d.summary.leave,
        )
        binding.warningText.visibility = if (d.summary.isLow) View.VISIBLE else View.GONE
        binding.emptyText.visibility = if (d.records.isEmpty()) View.VISIBLE else View.GONE
        adapter.submit(d.records.map { RowItem(it, it.date, it.status.label) })
    }
}
