package com.example.attendance.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.attendance.R
import com.example.attendance.data.Repository
import com.example.attendance.databinding.ActivityReportBinding
import com.example.attendance.model.User
import com.example.attendance.util.Async
import com.example.attendance.util.AttendanceCalculator
import com.example.attendance.util.AttendanceCalculator.Summary
import java.util.Locale

/** Per-student attendance summary for one class, with CSV export via the share sheet. */
class ReportActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReportBinding
    private lateinit var repo: Repository

    private var classId: Long = -1L
    private var className: String = ""
    private var rows: List<Pair<User, Summary>> = emptyList()

    private val adapter = RowAdapter<Pair<User, Summary>> { /* read-only list */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        classId = intent.getLongExtra(EXTRA_CLASS_ID, -1L)
        if (classId < 0) {
            finish()
            return
        }

        repo = Repository(this)
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter
        binding.exportButton.setOnClickListener { exportCsv() }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        Async.run({
            val classRoom = repo.findClass(classId)
            classRoom?.name.orEmpty() to repo.classReport(classId)
        }) { result ->
            if (isFinishing) return@run
            val (name, report) = result.getOrDefault("" to emptyList<Pair<User, Summary>>())
            className = name
            rows = report
            title = getString(R.string.report_title_format, className)
            binding.titleText.text = getString(R.string.report_title_format, className)
            binding.emptyText.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
            binding.exportButton.isEnabled = rows.isNotEmpty()

            adapter.submit(
                rows.map { (student, summary) ->
                    RowItem(
                        item = student to summary,
                        title = "${student.fullName} (${getString(R.string.roll_label_format, student.rollNo ?: "-")})",
                        subtitle = summaryLine(summary),
                    )
                }
            )
        }
    }

    private fun summaryLine(summary: Summary): String {
        val percent = AttendanceCalculator.formatPercent(summary.percent) +
            if (summary.isLow) " (${getString(R.string.low_flag)})" else ""
        return getString(
            R.string.summary_format,
            summary.present, summary.absent, summary.late, summary.leave, percent,
        )
    }

    private fun exportCsv() {
        if (rows.isEmpty()) {
            toast(R.string.no_students)
            return
        }
        val csv = buildString {
            appendLine(getString(R.string.csv_header))
            for ((student, s) in rows) {
                val percent = s.percent?.let { String.format(Locale.US, "%.1f", it) } ?: "N/A"
                appendLine(
                    listOf(
                        student.rollNo.orEmpty(),
                        student.fullName,
                        s.present.toString(),
                        s.absent.toString(),
                        s.late.toString(),
                        s.leave.toString(),
                        percent,
                    ).joinToString(",") { csvEscape(it) }
                )
            }
        }
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.csv_subject_format, className))
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        startActivity(Intent.createChooser(share, null))
    }

    private fun csvEscape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }

    companion object {
        const val EXTRA_CLASS_ID = "class_id"

        fun intent(context: Context, classId: Long): Intent =
            Intent(context, ReportActivity::class.java).putExtra(EXTRA_CLASS_ID, classId)
    }
}
