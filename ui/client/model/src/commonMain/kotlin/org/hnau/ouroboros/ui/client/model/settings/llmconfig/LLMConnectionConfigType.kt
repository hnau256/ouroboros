package org.hnau.ouroboros.ui.client.model.settings.llmconfig

import kotlinx.serialization.Serializable
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@Serializable
enum class LLMConnectionConfigType { Deepseek, Ollama }