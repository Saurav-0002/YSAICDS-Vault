package edu.shoolini.ysaicds.vault.core.util

import edu.shoolini.ysaicds.vault.core.model.DirectoryStatus
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyStaffProcessor
import edu.shoolini.ysaicds.vault.core.model.PhdScholarRecord
import edu.shoolini.ysaicds.vault.core.model.PhdScholarStatus
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.StudentCategory
import edu.shoolini.ysaicds.vault.core.model.StudentRecord
import edu.shoolini.ysaicds.vault.core.model.StudentStatus
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.w3c.dom.Element

/**
 * Pure Kotlin/JDK OpenXML (.xlsx) & CSV import/export engine preserving exact YSAICDS Vault
 * spreadsheet column headers and header-alias rules defined in `ysaicds-vault/js/excel.js`.
 */
object VaultExcelEngine {

    enum class ModuleSchema(
        val sheetName: String,
        val headers: List<String>,
        val titleRow: String? = null
    ) {
        UG_STUDENTS(
            sheetName = "UG Students",
            headers = listOf(
                "Registration Number",
                "Roll Number",
                "Student Name",
                "Programme",
                "Semester",
                "Batch",
                "Mobile Number",
                "Email",
                "Admission Date"
            )
        ),
        PG_STUDENTS(
            sheetName = "PG Students",
            headers = listOf(
                "Registration Number",
                "Student Name",
                "Programme",
                "Semester",
                "Batch",
                "Mobile Number",
                "Email",
                "Admission Date"
            )
        ),
        PHD_STUDENTS(
            sheetName = "PhD Scholars",
            headers = listOf(
                "Sr. No.",
                "Student Name",
                "Registration No.",
                "Designation",
                "Specialization",
                "Course",
                "Type",
                "Date of Guide Allocation",
                "Year",
                "Research Supervisor",
                "Co-Supervisor"
            )
        ),
        FACULTY(
            sheetName = "Faculty Members",
            headers = listOf(
                "T. NO",
                "Sr. No.",
                "Name of the Faculty",
                "Designation",
                "Qualification",
                "SU Code",
                "Contact No.",
                "Date of Joining",
                "Faculty Type"
            )
        ),
        STAFF(
            sheetName = "Staff Directory",
            headers = listOf("Sr. No.", "Name", "Designation", "SU Code", "Contact", "Date of Joining"),
            titleRow = "Yogananda School of AI, Computer and Data Sciences Staff"
        )
    }

    // --- Export Builders ---

    fun exportStudentsXlsx(category: StudentCategory, students: List<StudentRecord>): ByteArray {
        val schema = if (category == StudentCategory.UG) ModuleSchema.UG_STUDENTS else ModuleSchema.PG_STUDENTS
        val rows = students.map { s ->
            if (category == StudentCategory.UG) {
                listOf(s.regNo, s.rollNo, s.name, s.programme, s.semester, s.batch, s.mobile, s.email, s.admissionDate)
            } else {
                listOf(s.regNo, s.name, s.programme, s.semester, s.batch, s.mobile, s.email, s.admissionDate)
            }
        }
        return buildXlsxWorkbook(schema.sheetName, schema.headers, rows, schema.titleRow)
    }

    fun exportPhdScholarsXlsx(scholars: List<PhdScholarRecord>): ByteArray {
        val rows = scholars.mapIndexed { idx, p ->
            val srVal = p.rawProfileData["srNo"]
                ?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                .orEmpty()
                .ifBlank { (idx + 1).toString() }
            listOf(
                srVal,
                p.name,
                p.regNo,
                p.designation,
                p.specialization,
                p.courseName,
                p.phdType,
                p.guideAllocationDate,
                p.admissionYear,
                p.effectiveSupervisor,
                p.coSupervisor.ifBlank { "None" }
            )
        }
        return buildXlsxWorkbook(ModuleSchema.PHD_STUDENTS.sheetName, ModuleSchema.PHD_STUDENTS.headers, rows)
    }

    fun exportFacultyXlsx(faculty: List<FacultyRecord>): ByteArray {
        val ordered = FacultyStaffProcessor.sortFacultyBySeniority(faculty)
        val rows = ordered.mapIndexed { idx, f ->
            listOf(
                f.tNo.ifBlank { f.seniorityOrder?.takeIf { it > 0 }?.toString() ?: (idx + 1).toString() },
                f.srNo.ifBlank { (idx + 1).toString() },
                f.name,
                f.designation,
                f.qualification,
                f.facultyId,
                f.mobile,
                f.joiningDate,
                f.facultyType.ifBlank { "CSE" }
            )
        }
        return buildXlsxWorkbook(ModuleSchema.FACULTY.sheetName, ModuleSchema.FACULTY.headers, rows)
    }

    fun exportStaffXlsx(staff: List<StaffRecord>): ByteArray {
        val rows = staff.mapIndexed { idx, s ->
            listOf(
                s.srNo.ifBlank { (idx + 1).toString() },
                s.name,
                s.designation,
                s.staffId,
                s.mobile,
                s.joiningDate
            )
        }
        return buildXlsxWorkbook(
            ModuleSchema.STAFF.sheetName,
            ModuleSchema.STAFF.headers,
            rows,
            ModuleSchema.STAFF.titleRow
        )
    }

    fun buildSampleTemplateXlsx(schema: ModuleSchema): ByteArray {
        val sampleRows = when (schema) {
            ModuleSchema.UG_STUDENTS -> listOf(
                listOf("UG2026001", "SU-UG-2601", "Aarav Mehta", "B.Tech AI & ML", "1", "2026-2030", "9876543201", "aarav@shooliniuniversity.com", "2026-08-01")
            )
            ModuleSchema.PG_STUDENTS -> listOf(
                listOf("PG2026001", "Isha Sharma", "M.Tech Data Science", "1", "2026-2028", "9876543202", "isha@shooliniuniversity.com", "2026-08-01")
            )
            ModuleSchema.PHD_STUDENTS -> listOf(
                listOf("1", "Anitya Gupta", "DF20234085", "Scholar Ramanujan", "PhD CSE", "PhD CSE", "Regular", "", "2023", "Dr. Pankaj Vaidya", "None")
            )
            ModuleSchema.FACULTY -> listOf(
                listOf("1", "1", "Prof (Dr) Pankaj Vaidya", "Professor (HOS)", "PhD", "SU120", "70185-04231", "13.08.2010", "CSE")
            )
            ModuleSchema.STAFF -> listOf(
                listOf("1", "Er. Raj Kumar", "Lab Technician", "SU251", "98164-81695", "01.11.2011")
            )
        }
        return buildXlsxWorkbook(schema.sheetName, schema.headers, sampleRows, schema.titleRow)
    }

    // --- Import Parsers ---

    fun parseStudents(bytes: ByteArray, fileName: String, category: StudentCategory): List<StudentRecord> {
        val grid = readSpreadsheetRows(bytes, fileName)
        val (headerRowIdx, mappedCols) = locateHeaderRow(grid) { norm ->
            STUDENT_ALIASES[norm]
        } ?: error("Missing required header columns (Registration Number / Student Name).")

        val regCol = mappedCols["regNo"] ?: error("Spreadsheet is missing 'Registration Number'.")
        val nameCol = mappedCols["name"] ?: error("Spreadsheet is missing 'Student Name'.")

        return grid.drop(headerRowIdx + 1).mapNotNull { row ->
            val regNo = row.cell(regCol)
            val name = row.cell(nameCol)
            if (regNo.isEmpty() || name.isEmpty()) return@mapNotNull null
            StudentRecord(
                regNo = regNo,
                rollNo = mappedCols["rollNo"]?.let { row.cell(it) }.orEmpty(),
                name = name,
                type = category,
                programme = mappedCols["programme"]?.let { row.cell(it) }.orEmpty(),
                semester = mappedCols["semester"]?.let { row.cell(it) }.orEmpty(),
                batch = mappedCols["batch"]?.let { row.cell(it) }.orEmpty(),
                mobile = mappedCols["mobile"]?.let { row.cell(it) }.orEmpty(),
                email = mappedCols["email"]?.let { row.cell(it) }.orEmpty(),
                admissionDate = mappedCols["admissionDate"]?.let { row.cell(it) }.orEmpty(),
                status = StudentStatus.ACTIVE
            )
        }
    }

    fun parsePhdScholars(bytes: ByteArray, fileName: String): List<PhdScholarRecord> {
        val grid = readSpreadsheetRows(bytes, fileName)
        val (headerRowIdx, mappedCols) = locateHeaderRow(grid) { norm ->
            PHD_ALIASES[norm]
        } ?: error("Missing required PhD header columns (Registration No. / Student Name).")

        val regCol = mappedCols["regNo"] ?: error("Spreadsheet is missing 'Registration No.'.")
        val nameCol = mappedCols["name"] ?: error("Spreadsheet is missing 'Student Name'.")

        return grid.drop(headerRowIdx + 1).mapNotNull { row ->
            val regNo = row.cell(regCol)
            val name = row.cell(nameCol)
            if (regNo.isEmpty() || name.isEmpty()) return@mapNotNull null
            val srNoVal = mappedCols["srNo"]?.let { row.cell(it) }.orEmpty()
            PhdScholarRecord(
                regNo = regNo,
                name = name,
                designation = mappedCols["designation"]?.let { row.cell(it) }.orEmpty(),
                specialization = mappedCols["specialization"]?.let { row.cell(it) }.orEmpty(),
                courseName = mappedCols["courseName"]?.let { row.cell(it) }.orEmpty(),
                phdType = mappedCols["phdType"]?.let { row.cell(it) }.orEmpty(),
                guideAllocationDate = mappedCols["guideAllocationDate"]?.let { row.cell(it) }.orEmpty(),
                admissionYear = mappedCols["admissionYear"]?.let { row.cell(it) }.orEmpty(),
                supervisor = mappedCols["supervisor"]?.let { row.cell(it) }.orEmpty(),
                coSupervisor = mappedCols["coSupervisor"]?.let { row.cell(it) }.orEmpty(),
                status = PhdScholarStatus.ACTIVE,
                rawProfileData = if (srNoVal.isNotBlank()) buildJsonObject { put("srNo", JsonPrimitive(srNoVal)) } else JsonObject(emptyMap())
            )
        }
    }

    fun parseFaculty(bytes: ByteArray, fileName: String): List<FacultyRecord> {
        val grid = readSpreadsheetRows(bytes, fileName)
        val (headerRowIdx, mappedCols) = locateHeaderRow(grid) { norm ->
            FACULTY_ALIASES[norm]
        } ?: error("Missing required Faculty header columns (SU Code / Name of the Faculty).")

        val idCol = mappedCols["facultyId"] ?: error("Spreadsheet is missing 'SU Code / Faculty ID'.")
        val nameCol = mappedCols["name"] ?: error("Spreadsheet is missing 'Name of the Faculty'.")

        var excelSeq = 0
        return grid.drop(headerRowIdx + 1).mapNotNull { row ->
            val facultyId = row.cell(idCol)
            val name = row.cell(nameCol)
            if (facultyId.isEmpty() || name.isEmpty()) return@mapNotNull null
            excelSeq++
            val spec = mappedCols["specialization"]?.let { row.cell(it) }.orEmpty()
            val rawType = mappedCols["faculty_type"]?.let { row.cell(it) }.orEmpty()
            val resolvedType = when {
                rawType.contains("math", ignoreCase = true) -> "Mathematics"
                rawType.isNotBlank() -> "CSE"
                spec.contains("math", ignoreCase = true) -> "Mathematics"
                else -> "CSE"
            }
            FacultyRecord(
                facultyId = facultyId,
                tNo = mappedCols["tNo"]?.let { row.cell(it) }.orEmpty(),
                srNo = mappedCols["srNo"]?.let { row.cell(it) }.orEmpty(),
                name = name,
                designation = mappedCols["designation"]?.let { row.cell(it) }.orEmpty(),
                qualification = mappedCols["qualification"]?.let { row.cell(it) }.orEmpty(),
                specialization = spec,
                department = resolvedType,
                facultyType = resolvedType,
                mobile = mappedCols["mobile"]?.let { row.cell(it) }.orEmpty(),
                email = mappedCols["email"]?.let { row.cell(it) }.orEmpty(),
                joiningDate = mappedCols["joiningDate"]?.let { row.cell(it) }.orEmpty(),
                status = DirectoryStatus.ACTIVE,
                seniorityOrder = excelSeq
            )
        }
    }

    // --- OpenXML (.xlsx) & CSV Internals ---

    internal fun buildXlsxWorkbook(
        sheetName: String,
        headers: List<String>,
        dataRows: List<List<String>>,
        titleRow: String? = null
    ): ByteArray {
        val safeSheet = sheetName.replace(Regex("[:\\\\/?*\\[\\]]"), " ").take(31).ifBlank { "Sheet1" }
        val allRows = buildList {
            if (!titleRow.isNullOrBlank()) add(listOf(titleRow))
            add(headers)
            addAll(dataRows)
        }

        val worksheetXml = buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
            append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
            append("<sheetData>")
            allRows.forEachIndexed { rIdx, cols ->
                val rowNum = rIdx + 1
                append("<row r=\"").append(rowNum).append("\">")
                cols.forEachIndexed { cIdx, raw ->
                    val cellRef = "${colIndexToLetters(cIdx)}$rowNum"
                    append("<c r=\"").append(cellRef).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                    append(xmlEscape(raw))
                    append("</t></is></c>")
                }
                append("</row>")
            }
            append("</sheetData>")
            append("</worksheet>")
        }

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

        val relsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val workbookRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

        val workbookXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${xmlEscape(safeSheet)}" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""

        val stylesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="1"><font><sz val="11"/><name val="Calibri"/></font></fonts>
  <fills count="1"><fill><patternFill patternType="none"/></fill></fills>
  <borders count="1"><border/></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/></cellXfs>
</styleSheet>"""

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            fun putEntry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(StandardCharsets.UTF_8))
                zip.closeEntry()
            }
            putEntry("[Content_Types].xml", contentTypesXml)
            putEntry("_rels/.rels", relsXml)
            putEntry("xl/_rels/workbook.xml.rels", workbookRelsXml)
            putEntry("xl/workbook.xml", workbookXml)
            putEntry("xl/styles.xml", stylesXml)
            putEntry("xl/worksheets/sheet1.xml", worksheetXml)
        }
        return baos.toByteArray()
    }

    internal fun readSpreadsheetRows(bytes: ByteArray, fileName: String): List<List<String>> {
        val isZip = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        if (!isZip && fileName.lowercase().endsWith(".csv")) {
            return parseCsv(String(bytes, StandardCharsets.UTF_8))
        }
        if (!isZip) {
            error("Please choose a valid .xlsx Excel spreadsheet (or .csv file).")
        }

        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let(::parseSharedStrings).orEmpty()
        val sheetEntryName = entries.keys
            .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
            .sorted()
            .firstOrNull()
            ?: error("No worksheet found inside Excel file.")

        val sheetBytes = entries.getValue(sheetEntryName)
        return parseWorksheetXml(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
            .newDocumentBuilder()
            .parse(ByteArrayInputStream(xmlBytes))
        val siNodes = doc.getElementsByTagName("si")
        val list = mutableListOf<String>()
        for (i in 0 until siNodes.length) {
            val si = siNodes.item(i) as? Element ?: continue
            val tNodes = si.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) {
                sb.append(tNodes.item(j).textContent.orEmpty())
            }
            list.add(sb.toString())
        }
        return list
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
            .newDocumentBuilder()
            .parse(ByteArrayInputStream(xmlBytes))
        val rowNodes = doc.getElementsByTagName("row")
        val grid = mutableListOf<List<String>>()
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val cellNodes = rowEl.getElementsByTagName("c")
            val rowMap = mutableMapOf<Int, String>()
            var maxCol = -1
            var sequentialIdx = 0
            for (j in 0 until cellNodes.length) {
                val cEl = cellNodes.item(j) as? Element ?: continue
                val ref = cEl.getAttribute("r")
                val colIdx = if (ref.isNotBlank()) cellRefToColIndex(ref) else sequentialIdx
                sequentialIdx = colIdx + 1
                if (colIdx > maxCol) maxCol = colIdx

                val type = cEl.getAttribute("t")
                val value = when (type) {
                    "s" -> {
                        val idxStr = firstChildText(cEl, "v").orEmpty().trim()
                        val idx = idxStr.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> {
                        val tNodes = cEl.getElementsByTagName("t")
                        val sb = StringBuilder()
                        for (k in 0 until tNodes.length) sb.append(tNodes.item(k).textContent.orEmpty())
                        sb.toString()
                    }
                    else -> firstChildText(cEl, "v").orEmpty()
                }
                rowMap[colIdx] = value.trim()
            }
            if (maxCol >= 0) {
                val rowList = (0..maxCol).map { rowMap[it].orEmpty() }
                if (rowList.any { it.isNotEmpty() }) {
                    grid.add(rowList)
                }
            }
        }
        return grid
    }

    private fun parseCsv(text: String): List<List<String>> {
        return text.lineSequence()
            .filter { it.isNotBlank() }
            .map { line ->
                val result = mutableListOf<String>()
                val sb = StringBuilder()
                var inQuotes = false
                var idx = 0
                while (idx < line.length) {
                    val ch = line[idx]
                    if (ch == '"') {
                        if (inQuotes && idx + 1 < line.length && line[idx + 1] == '"') {
                            sb.append('"')
                            idx++
                        } else {
                            inQuotes = !inQuotes
                        }
                    } else if (ch == ',' && !inQuotes) {
                        result.add(sb.toString().trim())
                        sb.clear()
                    } else {
                        sb.append(ch)
                    }
                    idx++
                }
                result.add(sb.toString().trim())
                result
            }
            .toList()
    }

    private fun locateHeaderRow(
        grid: List<List<String>>,
        aliasLookup: (String) -> String?
    ): Pair<Int, Map<String, Int>>? {
        for ((rowIdx, row) in grid.take(10).withIndex()) {
            val mapping = mutableMapOf<String, Int>()
            row.forEachIndexed { colIdx, raw ->
                val norm = normalizeHeader(raw)
                val key = aliasLookup(norm)
                if (key != null && !mapping.containsKey(key)) {
                    mapping[key] = colIdx
                }
            }
            if (mapping.containsKey("name") && (mapping.containsKey("regNo") || mapping.containsKey("facultyId"))) {
                return rowIdx to mapping
            }
        }
        return null
    }

    private fun normalizeHeader(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun List<String>.cell(index: Int): String =
        if (index in indices) this[index].trim() else ""

    private fun firstChildText(parent: Element, tagName: String): String? {
        val list = parent.getElementsByTagName(tagName)
        return if (list.length > 0) list.item(0).textContent else null
    }

    private fun cellRefToColIndex(ref: String): Int {
        var col = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                col = col * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (col - 1).coerceAtLeast(0)
    }

    private fun colIndexToLetters(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    private fun xmlEscape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private val STUDENT_ALIASES = mapOf(
        "registrationnumber" to "regNo",
        "registrationno" to "regNo",
        "regno" to "regNo",
        "rollnumber" to "rollNo",
        "rollno" to "rollNo",
        "studentname" to "name",
        "name" to "name",
        "programme" to "programme",
        "program" to "programme",
        "course" to "programme",
        "semester" to "semester",
        "sem" to "semester",
        "batch" to "batch",
        "mobilenumber" to "mobile",
        "mobile" to "mobile",
        "contactno" to "mobile",
        "contact" to "mobile",
        "email" to "email",
        "emailid" to "email",
        "admissiondate" to "admissionDate"
    )

    private val PHD_ALIASES = mapOf(
        "srno" to "srNo",
        "studentname" to "name",
        "name" to "name",
        "registrationno" to "regNo",
        "registrationnumber" to "regNo",
        "regno" to "regNo",
        "designation" to "designation",
        "specialization" to "specialization",
        "specialisation" to "specialization",
        "course" to "courseName",
        "coursename" to "courseName",
        "type" to "phdType",
        "phdtype" to "phdType",
        "dateofguideallocation" to "guideAllocationDate",
        "guideallocationdate" to "guideAllocationDate",
        "year" to "admissionYear",
        "admissionyear" to "admissionYear",
        "researchsupervisor" to "supervisor",
        "supervisor" to "supervisor",
        "cosupervisor" to "coSupervisor"
    )

    private val FACULTY_ALIASES = mapOf(
        "tno" to "tNo",
        "srno" to "srNo",
        "nameofthefaculty" to "name",
        "facultyname" to "name",
        "name" to "name",
        "designation" to "designation",
        "qualification" to "qualification",
        "specialization" to "specialization",
        "sucode" to "facultyId",
        "facultyid" to "facultyId",
        "contactno" to "mobile",
        "mobile" to "mobile",
        "email" to "email",
        "dateofjoining" to "joiningDate",
        "joiningdate" to "joiningDate",
        "facultytype" to "faculty_type"
    )
}
