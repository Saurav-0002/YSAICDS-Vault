package edu.shoolini.ysaicds.vault.ui

import androidx.compose.runtime.Composable
import edu.shoolini.ysaicds.vault.core.model.FacultyMappedStudent
import edu.shoolini.ysaicds.vault.core.model.StudentCategory
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.feature.documents.DocumentRepositoryScreen
import edu.shoolini.ysaicds.vault.feature.documents.DocumentRepositoryUiState
import edu.shoolini.ysaicds.vault.feature.documents.DocumentRepositoryViewModel
import edu.shoolini.ysaicds.vault.feature.faculty.FacultyManagementScreen
import edu.shoolini.ysaicds.vault.feature.faculty.FacultyManagementUiState
import edu.shoolini.ysaicds.vault.feature.faculty.FacultyManagementViewModel
import edu.shoolini.ysaicds.vault.feature.phd.PhdManagementScreen
import edu.shoolini.ysaicds.vault.feature.phd.PhdManagementUiState
import edu.shoolini.ysaicds.vault.feature.phd.PhdManagementViewModel
import edu.shoolini.ysaicds.vault.feature.staff.StaffManagementScreen
import edu.shoolini.ysaicds.vault.feature.staff.StaffManagementUiState
import edu.shoolini.ysaicds.vault.feature.staff.StaffManagementViewModel
import edu.shoolini.ysaicds.vault.feature.students.StudentManagementScreen
import edu.shoolini.ysaicds.vault.feature.students.StudentManagementUiState
import edu.shoolini.ysaicds.vault.feature.students.StudentManagementViewModel
import edu.shoolini.ysaicds.vault.feature.students.StudentPortalScreen
import edu.shoolini.ysaicds.vault.feature.students.StudentPortalUiState
import edu.shoolini.ysaicds.vault.feature.students.StudentPortalViewModel
import edu.shoolini.ysaicds.vault.feature.users.UserManagementScreen
import edu.shoolini.ysaicds.vault.feature.users.UserManagementUiState
import edu.shoolini.ysaicds.vault.feature.users.UserManagementViewModel
import edu.shoolini.ysaicds.vault.ui.navigation.VaultDestination

@Composable
internal fun StudentRoute(
    category: StudentCategory,
    session: UserSession,
    uiState: StudentManagementUiState,
    viewModel: StudentManagementViewModel,
    onUserInteraction: () -> Unit,
    onNavigate: (VaultDestination) -> Unit
) {
    StudentManagementScreen(
        category = category,
        session = session,
        uiState = uiState,
        onRefreshClick = { viewModel.refresh(category, session) },
        onNavigate = onNavigate,
        onSearchQueryChanged = { q -> onUserInteraction(); viewModel.onSearchQueryChanged(q) },
        onProgrammeSelected = { p -> onUserInteraction(); viewModel.onProgrammeFilterChanged(p) },
        onSemesterSelected = { s -> onUserInteraction(); viewModel.onSemesterFilterChanged(s) },
        onBatchSelected = { b -> onUserInteraction(); viewModel.onBatchFilterChanged(b) },
        onStatusSelected = { st -> onUserInteraction(); viewModel.onStatusFilterChanged(st) },
        onClearFilters = { onUserInteraction(); viewModel.clearFilters() },
        onPreviousPage = { onUserInteraction(); viewModel.previousPage() },
        onNextPage = { onUserInteraction(); viewModel.nextPage() },
        onStudentClick = { s -> onUserInteraction(); viewModel.openStudentDetail(s) },
        onCloseStudentDetail = viewModel::closeStudentDetail,
        onAddStudentClick = { onUserInteraction(); viewModel.openAddStudent(category, session) },
        onEditStudentClick = { s -> onUserInteraction(); viewModel.openEditStudent(s, session) },
        onCloseEditor = viewModel::closeEditor,
        onSaveStudent = { regNo, rollNo, name, programme, semester, batch, mobile, email, admissionDate, status ->
            onUserInteraction()
            viewModel.saveStudent(
                regNo = regNo,
                rollNo = rollNo,
                name = name,
                programme = programme,
                semester = semester,
                batch = batch,
                mobile = mobile,
                email = email,
                admissionDate = admissionDate,
                status = status,
                session = session
            )
        },
        onChangeStatus = { s, newStatus -> onUserInteraction(); viewModel.updateStudentStatus(s, newStatus, session) },
        onRequestDelete = { s -> onUserInteraction(); viewModel.requestDeleteStudent(s, session) },
        onConfirmDelete = { onUserInteraction(); viewModel.confirmDeleteStudent(session) },
        onCancelDelete = viewModel::cancelDeleteStudent,
        onClearActionMessage = viewModel::clearActionMessage,
        onImportExcel = { fName, bytes ->
            onUserInteraction()
            viewModel.importFromExcel(fName, bytes, category, session)
        }
    )
}

@Composable
internal fun PhdRoute(
    session: UserSession,
    uiState: PhdManagementUiState,
    viewModel: PhdManagementViewModel,
    onUserInteraction: () -> Unit
) {
    PhdManagementScreen(
        session = session,
        uiState = uiState,
        onRefreshClick = { viewModel.refresh(session) },
        onTabSelected = { tab -> onUserInteraction(); viewModel.onTabSelected(tab) },
        onSearchQueryChanged = { q -> onUserInteraction(); viewModel.onSearchQueryChanged(q) },
        onSupervisorFilterToggled = { sup -> onUserInteraction(); viewModel.onSupervisorFilterToggled(sup) },
        onPastStatusSelected = { st -> onUserInteraction(); viewModel.onPastStatusFilterChanged(st) },
        onAdmissionYearSelected = { yr -> onUserInteraction(); viewModel.onAdmissionYearFilterChanged(yr) },
        onExitYearSelected = { yr -> onUserInteraction(); viewModel.onExitYearFilterChanged(yr) },
        onClearFilters = { onUserInteraction(); viewModel.clearFilters() },
        onToggleFacultyBreakdown = { onUserInteraction(); viewModel.toggleFacultyBreakdown() },
        onOpenScholarDetail = { scholar -> onUserInteraction(); viewModel.openScholarDetail(scholar) },
        onSelectDetailTab = { tab -> onUserInteraction(); viewModel.selectDetailTab(tab) },
        onCloseScholarDetail = viewModel::closeScholarDetail,
        onAddScholarClick = { onUserInteraction(); viewModel.openAddScholar(session) },
        onEditScholarClick = { scholar -> onUserInteraction(); viewModel.openEditScholar(scholar, session) },
        onCloseEditor = viewModel::closeEditor,
        onSaveScholar = { regNo, name, email, mobile, spec, course, desig, phdType, sup, coSup, admYr, exitYr, st ->
            onUserInteraction()
            viewModel.saveScholar(
                regNo = regNo,
                name = name,
                email = email,
                mobile = mobile,
                specialization = spec,
                courseName = course,
                designation = desig,
                phdType = phdType,
                supervisor = sup,
                coSupervisor = coSup,
                admissionYear = admYr,
                exitYear = exitYr,
                status = st,
                session = session
            )
        },
        onRequestArchiveScholar = { scholar -> onUserInteraction(); viewModel.requestArchiveScholar(scholar, session) },
        onCancelArchiveScholar = viewModel::cancelArchiveScholar,
        onUpdateScholarStatus = { scholar, newStatus, reason, exitYear ->
            onUserInteraction()
            viewModel.updateScholarStatus(scholar, newStatus, reason, exitYear, session)
        },
        onToggleSemesterProgress = { scholar, sem, submitted, remarks ->
            onUserInteraction()
            viewModel.toggleSemesterProgress(scholar, sem, submitted, remarks, session)
        },
        onUploadVaultDocument = { scholar, cat, fileName, bytes, semNum ->
            onUserInteraction()
            viewModel.uploadVaultDocument(scholar, cat, fileName, bytes, semNum, session)
        },
        onOpenDocument = { fName, ref -> onUserInteraction(); viewModel.openDocument(fName, ref, forPrint = false, session = session) },
        onPrintDocument = { fName, ref -> onUserInteraction(); viewModel.openDocument(fName, ref, forPrint = true, session = session) },
        onConsumeOpenedDocument = viewModel::consumeOpenedDocument,
        onConsumePrintDocument = viewModel::consumePrintDocument,
        onImportExcel = { fName, bytes -> onUserInteraction(); viewModel.importFromExcel(fName, bytes, session) },
        onRequestDeleteScholar = { scholar -> onUserInteraction(); viewModel.requestDeleteScholar(scholar, session) },
        onConfirmDeleteScholar = { onUserInteraction(); viewModel.confirmDeleteScholar(session) },
        onCancelDeleteScholar = viewModel::cancelDeleteScholar,
        onClearActionMessage = viewModel::clearActionMessage
    )
}

@Composable
internal fun FacultyRoute(
    session: UserSession,
    uiState: FacultyManagementUiState,
    viewModel: FacultyManagementViewModel,
    onUserInteraction: () -> Unit,
    onOpenStudentProfile: (FacultyMappedStudent) -> Unit = {}
) {
    FacultyManagementScreen(
        session = session,
        uiState = uiState,
        onRefreshClick = { viewModel.refresh(session) },
        onSearchQueryChanged = { q -> onUserInteraction(); viewModel.onSearchQueryChanged(q) },
        onDesignationSelected = { d -> onUserInteraction(); viewModel.onDesignationFilterChanged(d) },
        onDepartmentSelected = { dept -> onUserInteraction(); viewModel.onDepartmentFilterChanged(dept) },
        onFacultyTypeSelected = { t -> onUserInteraction(); viewModel.onFacultyTypeFilterChanged(t) },
        onStatusSelected = { st -> onUserInteraction(); viewModel.onStatusFilterChanged(st) },
        onClearFilters = { onUserInteraction(); viewModel.clearFilters() },
        onOpenFacultyDetail = { f, tab -> onUserInteraction(); viewModel.openFacultyDetail(f, tab) },
        onSelectDetailTab = { tab -> onUserInteraction(); viewModel.selectDetailTab(tab) },
        onCloseFacultyDetail = viewModel::closeFacultyDetail,
        onAddFacultyClick = { onUserInteraction(); viewModel.openAddFaculty(session) },
        onEditFacultyClick = { f -> onUserInteraction(); viewModel.openEditFaculty(f, session) },
        onCloseEditor = viewModel::closeEditor,
        onSaveFaculty = { id, name, type, dept, des, qual, spec, email, mobile, office, join, tNo, srNo, seniorityOrder, st, photoName, photoBytes ->
            onUserInteraction()
            viewModel.saveFaculty(
                facultyId = id,
                name = name,
                facultyType = type,
                department = dept,
                designation = des,
                qualification = qual,
                specialization = spec,
                email = email,
                mobile = mobile,
                officeDetails = office,
                joiningDate = join,
                tNo = tNo,
                srNo = srNo,
                status = st,
                photoFileName = photoName,
                photoBytes = photoBytes,
                session = session,
                seniorityOrder = seniorityOrder
            )
        },
        onUpdateFacultyStatus = { f, st -> onUserInteraction(); viewModel.updateFacultyStatus(f, st, session) },
        onOpenAssignStudent = { f -> onUserInteraction(); viewModel.openAssignStudentDialog(f, session) },
        onCloseAssignStudent = viewModel::closeAssignStudentDialog,
        onSaveAssignment = { regNo, fac, assignType, emailOverride, notes ->
            onUserInteraction()
            viewModel.saveAssignment(regNo, fac, assignType, emailOverride, notes, session)
        },
        onRequestDeleteAssignment = { a -> onUserInteraction(); viewModel.requestDeleteAssignment(a, session) },
        onConfirmDeleteAssignment = { onUserInteraction(); viewModel.confirmDeleteAssignment(session) },
        onCancelDeleteAssignment = viewModel::cancelDeleteAssignment,
        onUploadDocument = { f, title, fName, bytes ->
            onUserInteraction()
            viewModel.uploadFacultyDocument(f, title, fName, bytes, session)
        },
        onOpenDocument = { fName, ref -> onUserInteraction(); viewModel.openDocument(fName, ref, session = session) },
        onConsumeOpenedFile = viewModel::consumeOpenedFile,
        onRequestDeleteFaculty = { f -> onUserInteraction(); viewModel.requestDeleteFaculty(f, session) },
        onConfirmDeleteFaculty = { onUserInteraction(); viewModel.confirmDeleteFaculty(session) },
        onCancelDeleteFaculty = viewModel::cancelDeleteFaculty,
        onImportExcel = { fName, bytes -> onUserInteraction(); viewModel.importFromExcel(fName, bytes, session) },
        onClearActionMessage = viewModel::clearActionMessage,
        onOpenStudentProfile = onOpenStudentProfile
    )
}

@Composable
internal fun StaffRoute(
    session: UserSession,
    uiState: StaffManagementUiState,
    viewModel: StaffManagementViewModel,
    onUserInteraction: () -> Unit
) {
    StaffManagementScreen(
        session = session,
        uiState = uiState,
        onRefreshClick = { viewModel.refresh(session) },
        onSearchQueryChanged = { q -> onUserInteraction(); viewModel.onSearchQueryChanged(q) },
        onStatusSelected = { st -> onUserInteraction(); viewModel.onStatusFilterChanged(st) },
        onClearFilters = { onUserInteraction(); viewModel.clearFilters() },
        onOpenStaffDetail = { s -> onUserInteraction(); viewModel.openStaffDetail(s) },
        onCloseStaffDetail = viewModel::closeStaffDetail,
        onAddStaffClick = { onUserInteraction(); viewModel.openAddStaff(session) },
        onEditStaffClick = { s -> onUserInteraction(); viewModel.openEditStaff(s, session) },
        onCloseEditor = viewModel::closeEditor,
        onSaveStaff = { id, name, des, dept, email, mobile, join, srNo, st ->
            onUserInteraction()
            viewModel.saveStaff(
                staffId = id,
                name = name,
                designation = des,
                department = dept,
                email = email,
                mobile = mobile,
                joiningDate = join,
                srNo = srNo,
                status = st,
                session = session
            )
        },
        onUpdateStaffStatus = { s, st -> onUserInteraction(); viewModel.updateStaffStatus(s, st, session) },
        onUploadDocument = { s, title, fName, bytes ->
            onUserInteraction()
            viewModel.uploadStaffDocument(s, title, fName, bytes, session)
        },
        onOpenDocument = { fName, ref -> onUserInteraction(); viewModel.openDocument(fName, ref, session = session) },
        onConsumeOpenedFile = viewModel::consumeOpenedFile,
        onRequestDeleteStaff = { s -> onUserInteraction(); viewModel.requestDeleteStaff(s, session) },
        onConfirmDeleteStaff = { onUserInteraction(); viewModel.confirmDeleteStaff(session) },
        onCancelDeleteStaff = viewModel::cancelDeleteStaff,
        onClearActionMessage = viewModel::clearActionMessage
    )
}

@Composable
internal fun DocumentRepositoryRoute(
    session: UserSession,
    uiState: DocumentRepositoryUiState,
    viewModel: DocumentRepositoryViewModel,
    onUserInteraction: () -> Unit
) {
    DocumentRepositoryScreen(
        session = session,
        uiState = uiState,
        onRefreshClick = { viewModel.refresh(session) },
        onSearchQueryChanged = { q -> onUserInteraction(); viewModel.onSearchQueryChanged(q) },
        onCategorySelected = { cat -> onUserInteraction(); viewModel.onCategorySelected(cat) },
        onScopeSelected = { scope -> onUserInteraction(); viewModel.onScopeSelected(scope) },
        onClearFilters = { onUserInteraction(); viewModel.clearFilters() },
        onOpenUploadDialog = { onUserInteraction(); viewModel.openUploadDialog(session) },
        onCloseUploadDialog = viewModel::closeUploadDialog,
        onUploadDocument = { title, cat, desc, scope, entityId, fName, mime, bytes ->
            onUserInteraction()
            viewModel.uploadDocument(title, cat, desc, scope, entityId, fName, mime, bytes, session)
        },
        onOpenDocument = { doc -> onUserInteraction(); viewModel.openDocument(doc, forPrint = false, session = session) },
        onPrintDocument = { doc -> onUserInteraction(); viewModel.openDocument(doc, forPrint = true, session = session) },
        onGenerateSignedUrl = { doc -> onUserInteraction(); viewModel.generateSignedUrl(doc, session = session) },
        onDismissSignedUrl = viewModel::dismissSignedUrl,
        onConsumeOpenedFile = viewModel::consumeOpenedFile,
        onConsumePrintPayload = viewModel::consumePrintPayload,
        onRequestDeleteDocument = { doc -> onUserInteraction(); viewModel.requestDeleteDocument(doc, session) },
        onConfirmDeleteDocument = { onUserInteraction(); viewModel.confirmDeleteDocument(session) },
        onCancelDeleteDocument = viewModel::cancelDeleteDocument,
        onClearActionMessage = viewModel::clearActionMessage
    )
}

@Composable
internal fun UserManagementRoute(
    session: UserSession,
    uiState: UserManagementUiState,
    viewModel: UserManagementViewModel,
    onUserInteraction: () -> Unit
) {
    UserManagementScreen(
        session = session,
        uiState = uiState,
        onRefreshClick = { viewModel.refresh(session) },
        onSearchQueryChanged = { q -> onUserInteraction(); viewModel.onSearchQueryChanged(q) },
        onRoleFilterSelected = { r -> onUserInteraction(); viewModel.onRoleFilterSelected(r) },
        onStatusFilterSelected = { st -> onUserInteraction(); viewModel.onStatusFilterSelected(st) },
        onOpenCreateDialog = { role -> onUserInteraction(); viewModel.openCreateDialog(role) },
        onCloseCreateDialog = viewModel::closeCreateDialog,
        onCreateUser = { req -> onUserInteraction(); viewModel.createUser(req, session) },
        onOpenViewDialog = { u -> onUserInteraction(); viewModel.openViewDialog(u) },
        onCloseViewDialog = viewModel::closeViewDialog,
        onOpenEditDialog = { u -> onUserInteraction(); viewModel.openEditDialog(u) },
        onCloseEditDialog = viewModel::closeEditDialog,
        onUpdateUser = { req -> onUserInteraction(); viewModel.updateUser(req, session) },
        onToggleStatus = { u -> onUserInteraction(); viewModel.toggleUserStatus(u, session) },
        onSendInvite = { u -> onUserInteraction(); viewModel.sendInvite(u, session) },
        onOpenPasswordDialog = { u -> onUserInteraction(); viewModel.openPasswordDialog(u) },
        onClosePasswordDialog = viewModel::closePasswordDialog,
        onSendPasswordReset = { u -> onUserInteraction(); viewModel.sendPasswordReset(u, session) },
        onSetUserPassword = { u, pwd -> onUserInteraction(); viewModel.setUserPassword(u, pwd, session) },
        onRequestDelete = { u -> onUserInteraction(); viewModel.requestDeleteUser(u) },
        onConfirmDelete = { onUserInteraction(); viewModel.confirmDeleteUser(session) },
        onCancelDelete = viewModel::cancelDeleteUser,
        onTabSelected = { tab -> onUserInteraction(); viewModel.onTabSelected(tab) },
        onPermissionFilterSelected = { pf -> onUserInteraction(); viewModel.onPermissionFilterSelected(pf) },
        onOpenConfigurePermissions = { u -> onUserInteraction(); viewModel.openConfigurePermissions(u) },
        onCloseConfigurePermissions = viewModel::closeConfigurePermissions,
        onSaveUserPermissions = { u, preset, perms -> onUserInteraction(); viewModel.saveUserPermissions(u, preset, perms, session) },
        onOpenCopyPermissions = { u -> onUserInteraction(); viewModel.openCopyPermissions(u) },
        onCloseCopyPermissions = viewModel::closeCopyPermissions,
        onConfirmCopyPermissions = { u, src -> onUserInteraction(); viewModel.copyUserPermissions(u, src, session) },
        onResetUserPermissions = { u -> onUserInteraction(); viewModel.resetUserPermissions(u, session) },
        onRequestRevokePermissions = { u -> onUserInteraction(); viewModel.requestRevokePermissions(u) },
        onCancelRevokePermissions = viewModel::cancelRevokePermissions,
        onConfirmRevokePermissions = { onUserInteraction(); viewModel.confirmRevokeUserPermissions(session) },
        onOpenPermissionHistory = { u -> onUserInteraction(); viewModel.openPermissionHistory(u) },
        onClosePermissionHistory = viewModel::closePermissionHistory,
        onClearActionMessage = viewModel::clearActionMessage,
        onClearDialogError = viewModel::clearDialogError
    )
}

@Composable
internal fun StudentPortalRoute(
    session: UserSession,
    uiState: StudentPortalUiState,
    viewModel: StudentPortalViewModel,
    onUserInteraction: () -> Unit
) {
    StudentPortalScreen(
        session = session,
        uiState = uiState,
        onRefreshClick = { viewModel.refresh(session) },
        onOpenDocument = { doc -> onUserInteraction(); viewModel.openDocument(doc) },
        onConsumeOpenedFile = viewModel::consumeOpenedFile,
        onClearActionMessage = viewModel::clearActionMessage
    )
}
