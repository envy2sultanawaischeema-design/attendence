package com.example.attendance.ui

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.attendance.R
import com.example.attendance.data.Repository
import com.example.attendance.databinding.ActivityManageListBinding
import com.example.attendance.model.ClassRoom
import com.example.attendance.model.Role
import com.example.attendance.util.Async

class ManageClassesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityManageListBinding
    private lateinit var repo: Repository

    private val adapter = RowAdapter<ClassRoom> { classRoom ->
        confirmDelete(classRoom.name) {
            Async.run({ repo.deleteClass(classRoom.id) }) { result ->
                if (isFinishing) return@run
                if (result.getOrDefault(false)) {
                    reload()
                } else {
                    toast(R.string.error_class_has_students)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityManageListBinding.inflate(layoutInflater)
        setContentView(binding.root)
        title = getString(R.string.manage_classes_title)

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
        Async.run({ repo.getClasses() }) { result ->
            if (isFinishing) return@run
            val classes = result.getOrDefault(emptyList())
            adapter.submit(
                classes.map { classRoom ->
                    RowItem(
                        item = classRoom,
                        title = classRoom.name,
                        subtitle = "${getString(R.string.label_teacher)}: " +
                            (classRoom.teacherName ?: getString(R.string.label_none)),
                    )
                }
            )
            binding.emptyText.visibility = if (classes.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun showAddDialog() {
        Async.run({ repo.getUsers(Role.TEACHER) }) { result ->
            if (isFinishing) return@run
            val teachers = result.getOrDefault(emptyList()).map { it.user }

            val nameInput = EditText(this).apply { hint = getString(R.string.hint_class_name) }
            val teacherSpinner = Spinner(this).apply {
                adapter = ArrayAdapter(
                    this@ManageClassesActivity,
                    android.R.layout.simple_spinner_dropdown_item,
                    listOf(getString(R.string.label_none)) + teachers.map { it.fullName },
                )
            }

            formDialog(R.string.action_add, formLayout(nameInput, teacherSpinner)) { done ->
                val name = nameInput.text.toString().trim()
                if (name.isEmpty()) {
                    done(R.string.error_required)
                    return@formDialog
                }
                val position = teacherSpinner.selectedItemPosition
                val teacherId = if (position <= 0) null else teachers.getOrNull(position - 1)?.id

                Async.run({ repo.addClass(name, teacherId) }) { saved ->
                    if (!isFinishing) {
                        if (saved.getOrDefault(false)) {
                            done(null)
                            reload()
                        } else {
                            done(R.string.error_class_name_taken)
                        }
                    }
                }
            }
        }
    }
}
