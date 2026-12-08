package com.missngoc.mobile.data.repository

import com.missngoc.mobile.data.remote.AiSettingsDto
import com.missngoc.mobile.data.remote.AiSettingsRequest
import com.missngoc.mobile.data.remote.AiTestResultDto
import com.missngoc.mobile.data.remote.AiUsageDto
import com.missngoc.mobile.data.remote.AuditLogDto
import com.missngoc.mobile.data.remote.AuditPageDto
import com.missngoc.mobile.data.remote.CategoryDto
import com.missngoc.mobile.data.remote.GradebookTemplateDto
import com.missngoc.mobile.data.remote.GradebookTemplateRequest
import com.missngoc.mobile.data.remote.MissNgocApi
import com.missngoc.mobile.data.remote.Paged
import com.missngoc.mobile.data.remote.ReportTemplateDto
import com.missngoc.mobile.data.remote.ReportTemplateRequest
import com.missngoc.mobile.data.remote.apiData
import com.missngoc.mobile.data.remote.jsonBody
import com.missngoc.mobile.data.remote.requireData

/** Trợ lý AI (quản trị), web: AiAssistantPage.tsx. SYS.AD. */
interface AiAdminSource {
    /** Null: this month. */
    suspend fun usage(month: String?): AiUsageDto
    suspend fun settings(): AiSettingsDto
    /** Then reads assistant/status again, so the AI button and the paused state follow at once. */
    suspend fun saveSettings(enabled: Boolean, monthlyBudgetUsd: Double): AiSettingsDto
    suspend fun test(): AiTestResultDto
}

/** Mẫu bảng điểm, web: ReportTemplatePage.tsx. SYS.AD. */
interface ReportTemplateSource {
    suspend fun reportTemplate(): ReportTemplateDto
    suspend fun saveReportTemplate(config: ReportTemplateDto)
}

/** Sổ điểm và hệ số, web: GradebookSettingsPage.tsx. SYS.AD. */
interface GradebookSettingsSource {
    suspend fun categories(): List<CategoryDto>
    suspend fun createCategory(name: String, weight: Double, sortOrder: Int)
    /** Only the fields given change: name, weight, headerFill, headerFont, sortOrder. */
    suspend fun updateCategory(id: String, fields: Map<String, Any?>)
    suspend fun deleteCategory(id: String)
    suspend fun gradebookTemplate(): GradebookTemplateDto
    suspend fun saveGradebookTemplate(config: GradebookTemplateDto)
}

/** Nhật ký thao tác, web: AuditLogsPage.tsx. SYS.AD. */
interface AuditSource {
    suspend fun auditLogs(keyword: String, page: Int): Paged<AuditLogDto>
}

class AdminSettingsRepository(
    private val api: MissNgocApi,
    private val assistant: AssistantRepository,
    private val classroom: ClassroomRepository,
) : AiAdminSource, ReportTemplateSource, GradebookSettingsSource, AuditSource {

    override suspend fun usage(month: String?): AiUsageDto = api.aiUsage(month).requireData()

    override suspend fun settings(): AiSettingsDto = api.aiSettings().requireData()

    override suspend fun saveSettings(enabled: Boolean, monthlyBudgetUsd: Double): AiSettingsDto {
        val saved = api.putAiSettings(AiSettingsRequest(enabled, monthlyBudgetUsd)).requireData()
        runCatching { assistant.refreshStatus() }
        return saved
    }

    override suspend fun test(): AiTestResultDto = api.aiTest().requireData()

    override suspend fun reportTemplate(): ReportTemplateDto = api.reportTemplate().requireData()

    override suspend fun saveReportTemplate(config: ReportTemplateDto) {
        api.putReportTemplate(ReportTemplateRequest(config)).close()
    }

    override suspend fun categories(): List<CategoryDto> = api.categories().requireData()

    override suspend fun createCategory(name: String, weight: Double, sortOrder: Int) {
        api.createCategory(jsonBody(mapOf("name" to name.trim(), "weight" to weight, "sortOrder" to sortOrder))).close()
        classroom.changed()
    }

    override suspend fun updateCategory(id: String, fields: Map<String, Any?>) {
        api.updateCategory(id, jsonBody(fields)).close()
        classroom.changed() // Loại bài shows on classes and exams
    }

    override suspend fun deleteCategory(id: String) {
        api.deleteCategory(id).orFail()
        classroom.changed()
    }

    override suspend fun gradebookTemplate(): GradebookTemplateDto = api.gradebookTemplate().requireData()

    override suspend fun saveGradebookTemplate(config: GradebookTemplateDto) {
        api.putGradebookTemplate(GradebookTemplateRequest(config)).close()
        classroom.changed()
    }

    override suspend fun auditLogs(keyword: String, page: Int): Paged<AuditLogDto> {
        val data = api.auditLogs(page, keyword = keyword.trim().ifEmpty { null }).apiData(AuditPageDto.serializer())
        return Paged(data.items, data.total, data.page, data.pageSize)
    }
}
