package org.hnau.ouroboros.ui.client.model.settings.llmconnection.provider

import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
enum class LLMProviderType { DeepSeek, Ollama }