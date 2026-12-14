package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Mirrors row schema of `public.profiles` in Supabase PostgreSQL.
 */
@Serializable
data class UserProfile(
    val id: String,
    val email: String = "",
    @SerialName("full_name")
    val fullName: String = "",
    val role: String = "read_only",
    val status: String = "active",
    val username: String? = null,
    @SerialName("employee_id")
    val employeeId: String? = null,
    @SerialName("linked_faculty_id")
    val linkedFacultyId: String? = null,
    @SerialName("linked_staff_id")
    val linkedStaffId: String? = null,
    @SerialName("linked_student_reg_no")
    val linkedStudentRegNo: String? = null,
    val department: String? = null,
    val designation: String? = null,
    val mobile: String? = null,
    val qualification: String? = null,
    @SerialName("faculty_type")
    val facultyType: String? = null,
    val specialization: String? = null,
    @SerialName("invited_at")
    val invitedAt: String? = null,
    @SerialName("last_password_reset_at")
    val lastPasswordResetAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
) {
    val effectiveUsername: String
        get() = username?.trim()?.takeIf { it.isNotEmpty() } ?: email

    val effectiveName: String
        get() = fullName.trim().takeIf { it.isNotEmpty() } ?: effectiveUsername
}

/**
 * Verified authenticated session after confirming both Supabase Auth and `public.profiles`.
 */
data class UserSession(
    val userId: String,
    val email: String,
    val fullName: String,
    val role: AppRole,
    val status: String,
    val username: String = email,
    val employeeId: String = "",
    val linkedFacultyId: String = "",
    val linkedStaffId: String = "",
    val linkedStudentRegNo: String = "",
    val department: String = "",
    val designation: String = "",
    val mobile: String = ""
) {
    val displayName: String
        get() = fullName.ifBlank { username.ifBlank { email } }

    val loginIdentifier: String
        get() = username.ifBlank { email }

    val initials: String
        get() = displayName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "U" }
}
