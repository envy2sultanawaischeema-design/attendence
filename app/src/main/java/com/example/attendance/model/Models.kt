package com.example.attendance.model

enum class Role { ADMIN, TEACHER, STUDENT }

enum class AttendanceStatus(val code: String, val label: String) {
    PRESENT("P", "Present"),
    ABSENT("A", "Absent"),
    LATE("L", "Late"),
    LEAVE("E", "Leave");

    /** Cycles Present -> Absent -> Late -> Leave -> Present. */
    fun next(): AttendanceStatus = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromCode(code: String?): AttendanceStatus =
            entries.firstOrNull { it.code == code } ?: ABSENT
    }
}

data class User(
    val id: Long,
    val username: String,
    val fullName: String,
    val role: Role,
    val rollNo: String?,
    val classId: Long?,
)

/** A user together with the name of the class they belong to (for lists). */
data class UserRow(val user: User, val className: String?)

data class ClassRoom(
    val id: Long,
    val name: String,
    val teacherId: Long?,
    val teacherName: String?,
)

data class AttendanceRecord(
    val date: String,
    val status: AttendanceStatus,
)
