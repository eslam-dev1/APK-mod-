package com.example.apkgod.viewmodel

import com.example.apkgod.data.PromptTemplate
import com.example.apkgod.data.PromptTemplateCatalog
import com.example.apkgod.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Manages curated & custom prompt templates, bookmarks, and Chat composer handoff
 * independently from [MainViewModel].
 */
class PromptTemplateController(
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope,
    private val emitSnackbar: (String) -> Unit
) {
    private val _favoriteTemplateIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteTemplateIds: StateFlow<Set<String>> = _favoriteTemplateIds.asStateFlow()

    private val _customPromptTemplates = MutableStateFlow<List<PromptTemplate>>(emptyList())
    val customPromptTemplates: StateFlow<List<PromptTemplate>> = _customPromptTemplates.asStateFlow()

    private val _pendingChatDraft = MutableStateFlow<String?>(null)
    val pendingChatDraft: StateFlow<String?> = _pendingChatDraft.asStateFlow()

    suspend fun loadInitialState() {
        _favoriteTemplateIds.value = runCatching {
            settingsRepository.favoritePromptTemplateIdsFlow.first()
        }.getOrDefault(emptySet())
        _customPromptTemplates.value = runCatching {
            settingsRepository.customPromptTemplatesFlow.first()
        }.getOrDefault(emptyList())
    }

    fun toggleFavoriteTemplate(templateId: String) {
        val updated = _favoriteTemplateIds.value.toMutableSet().apply {
            if (!add(templateId)) remove(templateId)
        }.toSet()
        _favoriteTemplateIds.value = updated
        scope.launch(Dispatchers.IO) {
            settingsRepository.saveFavoritePromptTemplateIds(updated)
        }
    }

    fun saveCustomPromptTemplate(template: PromptTemplate) {
        val cleanTemplate = template.copy(isCustom = true, isFeatured = false)
        val current = _customPromptTemplates.value.toMutableList()
        val existingIdx = current.indexOfFirst { it.id == cleanTemplate.id }
        if (existingIdx >= 0) {
            current[existingIdx] = cleanTemplate
        } else {
            current.add(0, cleanTemplate)
        }
        val updated = current.toList()
        _customPromptTemplates.value = updated
        scope.launch(Dispatchers.IO) {
            settingsRepository.saveCustomPromptTemplates(updated)
        }
        emitSnackbar("Saved template \"${cleanTemplate.title}\"")
    }

    fun deleteCustomPromptTemplate(templateId: String) {
        val removedTitle = _customPromptTemplates.value.firstOrNull { it.id == templateId }?.title
        val updated = _customPromptTemplates.value.filterNot { it.id == templateId }
        _customPromptTemplates.value = updated
        val updatedFavs = _favoriteTemplateIds.value - templateId
        _favoriteTemplateIds.value = updatedFavs
        scope.launch(Dispatchers.IO) {
            settingsRepository.saveCustomPromptTemplates(updated)
            settingsRepository.saveFavoritePromptTemplateIds(updatedFavs)
        }
        if (removedTitle != null) {
            emitSnackbar("Deleted template \"$removedTitle\"")
        }
    }

    fun launchPromptTemplate(
        template: PromptTemplate,
        renderedPrompt: String = PromptTemplateCatalog.renderPrompt(template),
        autoSend: Boolean,
        ensureTargetType: (com.example.apkgod.data.ProjectTargetType) -> Unit,
        openChatTab: () -> Unit,
        sendChatMessage: (String) -> Unit
    ) {
        val cleanPrompt = renderedPrompt.trim()
        if (cleanPrompt.isEmpty()) return
        ensureTargetType(template.targetType)
        openChatTab()
        if (autoSend) {
            _pendingChatDraft.value = null
            sendChatMessage(cleanPrompt)
            emitSnackbar("Generating \"${template.title}\"...")
        } else {
            _pendingChatDraft.value = cleanPrompt
            emitSnackbar("Loaded \"${template.title}\" into Chat")
        }
    }

    fun consumePendingChatDraft() {
        _pendingChatDraft.value = null
    }
}
