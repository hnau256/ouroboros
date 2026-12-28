package org.hnau.ouroboros.processor.impl.circle.memory

import org.hnau.commons.kotlin.KeyValue
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.impl.memory.dto.MemoryRecordId

internal typealias CircleMemoryState = List<KeyValue<MemoryRecordId, Aged<MemoryRecord>>>