package com.amaranto.feature.templates

import com.amaranto.data.documents.UserTemplate
import com.amaranto.data.model.TemplateCategory
import com.amaranto.data.model.TemplateKind

data class TemplatesUiState(
    val category: TemplateCategory? = null,
    val query: String = "",
    val searching: Boolean = false,
    val templates: List<TemplateKind> = TemplateKind.entries,
    val documentToOpen: String? = null,
    val own: List<UserTemplate> = emptyList(),
)
