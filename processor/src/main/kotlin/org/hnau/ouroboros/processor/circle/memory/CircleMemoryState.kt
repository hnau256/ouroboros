package org.hnau.ouroboros.processor.circle.memory

import org.hnau.commons.kotlin.KeyValue
import org.hnau.ouroboros.dto.memory.MemoryRecord
import org.hnau.ouroboros.processor.memory.dto.MemoryRecordId

typealias CircleMemoryState = List<KeyValue<MemoryRecordId, Aged<MemoryRecord>>>