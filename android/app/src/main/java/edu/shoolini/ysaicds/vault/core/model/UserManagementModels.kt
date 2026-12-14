package edu.shoolini.ysaicds.vault.core.model

enum class AccountSetupMode(val wireValue: String, val label: String) {
    PASSWORD("password", "Set Initial Password"),
    INVITE("invite", "Send Invitation Email")
}

data class DirectoryPickOption(
    val id: String,
    val name: String,
    val email: String = "",
    val mobile: String = "",
    val department: String = "",
    val designation: String = "",
    val qualification: String = "",
    val facultyType: String = "",
    val specialization: String = "",
    val programme: String = "",
    val semester: String = "",
    val status: String = "active"
)

data class CreateUserAccountRequest(
    val role: AppRole,
    val fullName: String,
    val officialEmail: String,
    val employeeId: String = "",
    val regNo: String = "",
    val username: String = "",
    val mobile: String = "",
    val department: String = "YSAICDS",
    val designation: String = "",
    val qualification: String = "",
    val facultyType: String = "",
    val specialization: String = "",
    val status: String = "active",
    val setupMode: AccountSetupMode = AccountSetupMode.PASSWORD,
    val password: String = "",
    val sendResetEmail: Boolean = false
)

data class UpdateUserAccountRequest(
    val userId: String,
    val username: String,
    val officialEmail: String,
    val fullName: String,
    val role: AppRole,
    val status: String,
    val employeeId: String = "",
    val department: String = "",
    val designation: String = "",
    val mobile: String = "",
    val qualification: String = "",
    val facultyType: String = "",
    val specialization: String = ""
)

data class StudentPortalData(
    val student: StudentRowDto?,
    val assignments: List<FacultyStudentAssignmentRecord>,
    val documents: List<DocumentRowDto>,
    val notices: List<DepartmentNotice>
)
