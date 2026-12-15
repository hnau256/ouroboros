package org.hnau.bagent.processor.circle.memory

import org.hnau.bagent.dto.memory.MemoryRecord
import org.hnau.bagent.processor.memory.dto.MemoryRecordId
import org.hnau.commons.kotlin.KeyValue

typealias CircleMemoryState = List<KeyValue<MemoryRecordId, Aged<MemoryRecord>>>