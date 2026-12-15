package org.hnau.bagent.dto.memory

import org.hnau.commons.gen.enumvalues.annotations.EnumValues
import org.hnau.commons.gen.fold.annotations.Fold

@Fold
@EnumValues(
    serializable = true,
)
enum class MemoryRecordAge { Old, New }