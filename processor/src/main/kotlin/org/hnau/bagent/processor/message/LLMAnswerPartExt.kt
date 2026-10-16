package org.hnau.bagent.processor.message

import org.hnau.bagent.processor.message.TaskMessage.ResponsePart

fun LLMAnswerPart.toResponsePart(): ResponsePart = foldRaw(
    ifText = { ResponsePart.Text(it.message) },
    ifToolCallPart = { ResponsePart.ToolRequestRecord.createInitial(it.request) },
)
