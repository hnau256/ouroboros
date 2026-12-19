package org.hnau.ouroboros.processor.circle.memory

import org.hnau.ouroboros.dto.memory.MemoryRecord
import org.hnau.ouroboros.processor.memory.dto.MemoryRecordId
import org.hnau.commons.kotlin.KeyValue

typealias CircleMemoryState = List<KeyValue<MemoryRecordId, Aged<MemoryRecord>>>