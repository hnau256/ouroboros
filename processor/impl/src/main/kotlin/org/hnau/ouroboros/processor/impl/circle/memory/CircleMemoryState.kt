package org.hnau.ouroboros.processor.impl.circle.memory

import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.api.memory.MemoryRecordId

internal typealias CircleMemoryState = Map<MemoryRecordId, MemoryRecord>
