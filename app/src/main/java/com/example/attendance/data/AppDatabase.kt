package com.example.attendance.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.attendance.model.Role
import com.example.attendance.util.PasswordHasher

/**
 * Local SQLite schema. Seeds demo accounts on first creation so the app is usable immediately.
 * Demo passwords must be changed before a real deployment.
 */
class AppDatabase(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE classes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL UNIQUE,
                teacher_id INTEGER REFERENCES users(id) ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                username TEXT NOT NULL UNIQUE,
                password_hash TEXT NOT NULL,
                salt TEXT NOT NULL,
                full_name TEXT NOT NULL,
                role TEXT NOT NULL,
                roll_no TEXT,
                class_id INTEGER REFERENCES classes(id) ON DELETE SET NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE attendance (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                student_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                class_id INTEGER NOT NULL REFERENCES classes(id) ON DELETE CASCADE,
                date TEXT NOT NULL,
                status TEXT NOT NULL,
                UNIQUE(student_id, date)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_attendance_class_date ON attendance(class_id, date)")
        seed(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the first schema. Future migrations go here.
    }

    private fun seed(db: SQLiteDatabase) {
        insertUser(db, "admin", "admin123", "School Admin", Role.ADMIN, null, null)

        val teacher1 = insertUser(db, "teacher1", "teacher123", "Ayesha Khan", Role.TEACHER, null, null)
        val teacher2 = insertUser(db, "teacher2", "teacher123", "Ali Raza", Role.TEACHER, null, null)

        val class5a = insertClass(db, "Grade 5-A", teacher1)
        val class6b = insertClass(db, "Grade 6-B", teacher2)

        val students5a = listOf("Hassan Ahmed", "Mariam Tariq", "Zain Malik", "Sara Iqbal", "Usman Shah")
        students5a.forEachIndexed { i, name ->
            insertUser(db, "5a%02d".format(i + 1), "student123", name, Role.STUDENT, "%02d".format(i + 1), class5a)
        }
        val students6b = listOf("Fatima Noor", "Bilal Javed", "Hira Farooq", "Omar Sheikh", "Iqra Latif")
        students6b.forEachIndexed { i, name ->
            insertUser(db, "6b%02d".format(i + 1), "student123", name, Role.STUDENT, "%02d".format(i + 1), class6b)
        }
    }

    private fun insertClass(db: SQLiteDatabase, name: String, teacherId: Long?): Long {
        val values = ContentValues().apply {
            put("name", name)
            if (teacherId != null) put("teacher_id", teacherId) else putNull("teacher_id")
        }
        return db.insertOrThrow("classes", null, values)
    }

    private fun insertUser(
        db: SQLiteDatabase,
        username: String,
        password: String,
        fullName: String,
        role: Role,
        rollNo: String?,
        classId: Long?,
    ): Long {
        val salt = PasswordHasher.newSalt()
        val values = ContentValues().apply {
            put("username", username)
            put("password_hash", PasswordHasher.hash(password, salt))
            put("salt", salt)
            put("full_name", fullName)
            put("role", role.name)
            if (rollNo != null) put("roll_no", rollNo) else putNull("roll_no")
            if (classId != null) put("class_id", classId) else putNull("class_id")
        }
        return db.insertOrThrow("users", null, values)
    }

    companion object {
        const val NAME = "attendance.db"
        const val VERSION = 1
    }
}
