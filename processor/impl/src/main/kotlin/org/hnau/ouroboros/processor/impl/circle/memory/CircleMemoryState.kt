package org.hnau.ouroboros.processor.impl.circle.memory

import org.hnau.commons.kotlin.KeyValue
import org.hnau.ouroboros.processor.api.memory.MemoryRecord
import org.hnau.ouroboros.processor.impl.asciikey.AsciiKey

internal typealias CircleMemoryState = List<KeyValue<AsciiKey, MemoryRecord>>