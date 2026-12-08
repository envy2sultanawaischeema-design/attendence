package com.example.attendance.ui

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.attendance.R
import com.example.attendance.data.Repository
import com.example.attendance.databinding.ActivityMarkAttendanceBinding
import com.example.attendance.databinding.ItemAttendanceBinding
import com.example.attendance.model.AttendanceStatus
import com.example.attendance.model.User
import com.example.attendance.util.Async
import com.example.attendance.util.DateUtils
import java.util.Calendar

class MarkAttendanceActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMarkAttendanceBinding
    private lateinit var repo: Repository
    private lateinit var adapter: AttendanceAdapter

    private var classId: Long = -1L
    private var className: String = ""
    private val selectedDate: Calendar = Calendar.getInstance()
    private var dateKey: String = DateUtils.todayKey()
    /** Statuses as they were last loaded or saved; used to detect unsaved edits. */
    private var savedSnapshot: Map<Long, AttendanceStatus> = emptyMap()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMarkAttendanceBinding.inflate(layoutInflater)
        setContentView(binding.root)

        classId = intent.getLongExtra(EXTRA_CLASS_ID, -1L)
        if (classId < 0) {
            finish()
            return
        }

        repo = Repository(this)
        adapter = AttendanceAdapter()
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        binding.changeDateButton.setOnClickListener { pickDate() }
        binding.markAllButton.setOnClickListener {
            adapter.setAll(AttendanceStatus.PRESENT)
        }
        binding.saveButton.setOnClickListener { save() }

        Async.run({ repo.findClass(classId)?.name.orEmpty() }) { result ->
            if (isFinishing) return@run
            className = result.getOrDefault("")
            title = className.ifEmpty { getString(R.string.mark_attendance_title) }
        }
        showDate()
        loadDay()
    }

    private fun showDate() {
        dateKey = DateUtils.keyFor(selectedDate)
        binding.dateText.text = getString(R.string.label_date_format, dateKey)
    }

    /** Changing the date reloads the list, so warn first if there are unsaved status changes. */
    private fun pickDate() {
        if (adapter.statuses() == savedSnapshot) {
            showDatePicker()
        } else {
            AlertDialog.Builder(this)
                .setTitle(R.string.discard_changes_title)
                .setMessage(R.string.discard_changes_message)
                .setPositiveButton(R.string.action_ok) { _, _ -> showDatePicker() }
                .setNegativeButton(R.string.action_cancel, null)
                .show()
        }
    }

    private fun showDatePicker() {
        DatePickerDialog(
            this,
            { _, year, month, day ->
                selectedDate.set(year, month, day)
                showDate()
                loadDay()
            },
            selectedDate.get(Calendar.YEAR),
            selectedDate.get(Calendar.MONTH),
            selectedDate.get(Calendar.DAY_OF_MONTH),
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }

    /** Loads students and any already-saved statuses for the selected date. Unmarked students default to Present. */
    private fun loadDay() {
        val date = dateKey
        Async.run({
            val students = repo.getStudents(classId)
            val saved = repo.getAttendance(classId, date)
            students.map { student -> AttendanceAdapter.Entry(student, saved[student.id] ?: AttendanceStatus.PRESENT) }
        }) { result ->
            if (isFinishing) return@run
            val entries = result.getOrDefault(emptyList())
            adapter.submit(entries)
            savedSnapshot = adapter.statuses()
            binding.emptyText.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
            binding.saveButton.isEnabled = entries.isNotEmpty()
        }
    }

    private fun save() {
        val statuses = adapter.statuses()
        if (statuses.isEmpty()) {
            toast(R.string.no_students)
            return
        }
        val date = dateKey
        binding.saveButton.isEnabled = false
        Async.run({ repo.saveAttendance(classId, date, statuses) }) { result ->
            if (isFinishing) return@run
            binding.saveButton.isEnabled = true
            if (result.isSuccess) {
                savedSnapshot = statuses
                toast(R.string.attendance_saved)
            } else {
                toast(R.string.error_save_failed)
            }
        }
    }

    /** One row per student. Tapping a row cycles its status. */
    class AttendanceAdapter : RecyclerView.Adapter<AttendanceAdapter.VH>() {

        class Entry(val student: User, var status: AttendanceStatus)

        class VH(val binding: ItemAttendanceBinding) : RecyclerView.ViewHolder(binding.root)

        private val entries = mutableListOf<Entry>()

        fun submit(newEntries: List<Entry>) {
            entries.clear()
            entries += newEntries
            notifyDataSetChanged()
        }

        fun setAll(status: AttendanceStatus) {
            entries.forEach { it.status = status }
            notifyDataSetChanged()
        }

        fun statuses(): Map<Long, AttendanceStatus> =
            entries.associate { it.student.id to it.status }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
            VH(ItemAttendanceBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: VH, position: Int) {
            val entry = entries[position]
            val context = holder.itemView.context
            holder.binding.nameText.text = entry.student.fullName
            holder.binding.rollText.text = context.getString(
                R.string.roll_label_format, entry.student.rollNo ?: "-",
            )
            holder.binding.statusButton.text = entry.status.label
            holder.binding.statusButton.backgroundTintList =
                ColorStateList.valueOf(colorFor(context, entry.status))
            holder.itemView.setOnClickListener {
                val current = holder.bindingAdapterPosition
                if (current == RecyclerView.NO_POSITION) return@setOnClickListener
                entries[current].status = entries[current].status.next()
                notifyItemChanged(current)
            }
        }

        override fun getItemCount(): Int = entries.size

        private fun colorFor(context: Context, status: AttendanceStatus): Int = ContextCompat.getColor(
            context,
            when (status) {
                AttendanceStatus.PRESENT -> R.color.status_present
                AttendanceStatus.ABSENT -> R.color.status_absent
                AttendanceStatus.LATE -> R.color.status_late
                AttendanceStatus.LEAVE -> R.color.status_leave
            },
        )
    }

    companion object {
        const val EXTRA_CLASS_ID = "class_id"

        fun intent(context: Context, classId: Long): Intent =
            Intent(context, MarkAttendanceActivity::class.java).putExtra(EXTRA_CLASS_ID, classId)
    }
}
