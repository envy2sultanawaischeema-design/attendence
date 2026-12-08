package com.example.attendance.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.attendance.model.AttendanceRecord
import com.example.attendance.model.AttendanceStatus
import com.example.attendance.model.ClassRoom
import com.example.attendance.model.Role
import com.example.attendance.model.User
import com.example.attendance.model.UserRow
import com.example.attendance.util.AttendanceCalculator
import com.example.attendance.util.PasswordHasher

/** Every database operation the UI needs. Call these from a background thread (see Async). */
class Repository(context: Context) {

    private val helper = AppDatabase(context.applicationContext)

    data class Counts(val students: Int, val teachers: Int, val classes: Int, val markedToday: Int)

    // ---------- Auth ----------

    fun login(username: String, password: String): User? {
        val db = helper.readableDatabase
        db.rawQuery(
            "SELECT id, username, full_name, role, roll_no, class_id, password_hash, salt " +
                "FROM users WHERE username = ?",
            arrayOf(username.trim()),
        ).use { c ->
            if (!c.moveToFirst()) return null
            val storedHash = c.getString(6)
            val salt = c.getString(7)
            if (!PasswordHasher.verify(password, salt, storedHash)) return null
            return c.toUser()
        }
    }

    fun getUser(id: Long): User? = queryUsers(
        "SELECT id, username, full_name, role, roll_no, class_id FROM users WHERE id = ?",
        arrayOf(id.toString()),
    ).firstOrNull()

    // ---------- Classes ----------

    fun getClasses(teacherId: Long? = null): List<ClassRoom> {
        val sql = CLASS_SELECT +
            (if (teacherId != null) " WHERE c.teacher_id = ?" else "") +
            " ORDER BY c.name"
        val args = if (teacherId != null) arrayOf(teacherId.toString()) else emptyArray()
        return queryClasses(sql, args)
    }

    fun findClass(id: Long): ClassRoom? =
        queryClasses("$CLASS_SELECT WHERE c.id = ?", arrayOf(id.toString())).firstOrNull()

    /** Returns false if the name is already taken. */
    fun addClass(name: String, teacherId: Long?): Boolean {
        val values = ContentValues().apply {
            put("name", name.trim())
            if (teacherId != null) put("teacher_id", teacherId) else putNull("teacher_id")
        }
        return helper.writableDatabase.insert("classes", null, values) != -1L
    }

    /** Returns false if the class still has students (they must be moved or removed first). */
    fun deleteClass(id: Long): Boolean {
        val db = helper.writableDatabase
        db.rawQuery("SELECT COUNT(*) FROM users WHERE class_id = ?", arrayOf(id.toString())).use { c ->
            c.moveToFirst()
            if (c.getInt(0) > 0) return false
        }
        return db.delete("classes", "id = ?", arrayOf(id.toString())) > 0
    }

    // ---------- Users ----------

    fun getUsers(role: Role): List<UserRow> {
        val db = helper.readableDatabase
        db.rawQuery(
            "SELECT u.id, u.username, u.full_name, u.role, u.roll_no, u.class_id, c.name " +
                "FROM users u LEFT JOIN classes c ON c.id = u.class_id " +
                "WHERE u.role = ? ORDER BY u.full_name",
            arrayOf(role.name),
        ).use { c ->
            val rows = mutableListOf<UserRow>()
            while (c.moveToNext()) {
                rows += UserRow(c.toUser(), if (c.isNull(6)) null else c.getString(6))
            }
            return rows
        }
    }

    /** Students of one class, ordered by roll number, for attendance and reports. */
    fun getStudents(classId: Long): List<User> = queryUsers(
        "SELECT id, username, full_name, role, roll_no, class_id FROM users " +
            "WHERE role = ? AND class_id = ? ORDER BY roll_no, full_name",
        arrayOf(Role.STUDENT.name, classId.toString()),
    )

    /** Returns false if the username is already taken. */
    fun addUser(
        username: String,
        password: String,
        fullName: String,
        role: Role,
        rollNo: String?,
        classId: Long?,
    ): Boolean {
        val salt = PasswordHasher.newSalt()
        val values = ContentValues().apply {
            put("username", username.trim())
            put("password_hash", PasswordHasher.hash(password, salt))
            put("salt", salt)
            put("full_name", fullName.trim())
            put("role", role.name)
            if (rollNo.isNullOrBlank()) putNull("roll_no") else put("roll_no", rollNo.trim())
            if (classId != null) put("class_id", classId) else putNull("class_id")
        }
        return helper.writableDatabase.insert("users", null, values) != -1L
    }

    fun deleteUser(id: Long): Boolean =
        helper.writableDatabase.delete("users", "id = ? AND role != ?", arrayOf(id.toString(), Role.ADMIN.name)) > 0

    // ---------- Attendance ----------

    fun getAttendance(classId: Long, date: String): Map<Long, AttendanceStatus> {
        val db = helper.readableDatabase
        db.rawQuery(
            "SELECT student_id, status FROM attendance WHERE class_id = ? AND date = ?",
            arrayOf(classId.toString(), date),
        ).use { c ->
            val map = HashMap<Long, AttendanceStatus>()
            while (c.moveToNext()) map[c.getLong(0)] = AttendanceStatus.fromCode(c.getString(1))
            return map
        }
    }

    /** Stores the statuses for one class on one date, replacing earlier values in one transaction. */
    fun saveAttendance(classId: Long, date: String, statuses: Map<Long, AttendanceStatus>) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            for ((studentId, status) in statuses) {
                val values = ContentValues().apply {
                    put("student_id", studentId)
                    put("class_id", classId)
                    put("date", date)
                    put("status", status.code)
                }
                db.insertWithOnConflict("attendance", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun studentRecords(studentId: Long): List<AttendanceRecord> {
        val db = helper.readableDatabase
        db.rawQuery(
            "SELECT date, status FROM attendance WHERE student_id = ? ORDER BY date DESC",
            arrayOf(studentId.toString()),
        ).use { c ->
            val list = mutableListOf<AttendanceRecord>()
            while (c.moveToNext()) list += AttendanceRecord(c.getString(0), AttendanceStatus.fromCode(c.getString(1)))
            return list
        }
    }

    fun studentSummary(studentId: Long): AttendanceCalculator.Summary =
        AttendanceCalculator.summarize(studentRecords(studentId).map { it.status })

    /** Each student of the class with their attendance summary. */
    fun classReport(classId: Long): List<Pair<User, AttendanceCalculator.Summary>> {
        val students = getStudents(classId)
        val byStudent = HashMap<Long, MutableList<AttendanceStatus>>()
        helper.readableDatabase.rawQuery(
            "SELECT student_id, status FROM attendance WHERE class_id = ?",
            arrayOf(classId.toString()),
        ).use { c ->
            while (c.moveToNext()) {
                byStudent.getOrPut(c.getLong(0)) { mutableListOf() }
                    .add(AttendanceStatus.fromCode(c.getString(1)))
            }
        }
        return students.map { it to AttendanceCalculator.summarize(byStudent[it.id].orEmpty()) }
    }

    // ---------- Dashboard ----------

    fun counts(today: String): Counts {
        val db = helper.readableDatabase
        fun count(sql: String, args: Array<String> = emptyArray()): Int =
            db.rawQuery(sql, args).use { c -> c.moveToFirst(); c.getInt(0) }
        return Counts(
            students = count("SELECT COUNT(*) FROM users WHERE role = ?", arrayOf(Role.STUDENT.name)),
            teachers = count("SELECT COUNT(*) FROM users WHERE role = ?", arrayOf(Role.TEACHER.name)),
            classes = count("SELECT COUNT(*) FROM classes"),
            markedToday = count("SELECT COUNT(DISTINCT class_id) FROM attendance WHERE date = ?", arrayOf(today)),
        )
    }

    // ---------- Helpers ----------

    private fun queryUsers(sql: String, args: Array<String>): List<User> {
        helper.readableDatabase.rawQuery(sql, args).use { c ->
            val list = mutableListOf<User>()
            while (c.moveToNext()) list += c.toUser()
            return list
        }
    }

    private fun queryClasses(sql: String, args: Array<String>): List<ClassRoom> {
        helper.readableDatabase.rawQuery(sql, args).use { c ->
            val list = mutableListOf<ClassRoom>()
            while (c.moveToNext()) {
                list += ClassRoom(
                    id = c.getLong(0),
                    name = c.getString(1),
                    teacherId = if (c.isNull(2)) null else c.getLong(2),
                    teacherName = if (c.isNull(3)) null else c.getString(3),
                )
            }
            return list
        }
    }

    /** Maps columns: id, username, full_name, role, roll_no, class_id. */
    private fun Cursor.toUser(): User = User(
        id = getLong(0),
        username = getString(1),
        fullName = getString(2),
        role = Role.valueOf(getString(3)),
        rollNo = if (isNull(4)) null else getString(4),
        classId = if (isNull(5)) null else getLong(5),
    )

    private companion object {
        const val CLASS_SELECT =
            "SELECT c.id, c.name, c.teacher_id, u.full_name FROM classes c " +
                "LEFT JOIN users u ON u.id = c.teacher_id"
    }
}
