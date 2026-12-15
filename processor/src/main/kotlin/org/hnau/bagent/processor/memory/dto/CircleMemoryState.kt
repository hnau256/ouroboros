package org.hnau.bagent.processor.memory.dto

import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.dto.memory.MemoryRecordAge
import org.hnau.bagent.processor.circle.memory.Aged
import org.hnau.commons.kotlin.KeyValue

typealias CircleMemoryState = List<KeyValue<MemoryRecordId, Aged<MemoryRecord>>>
