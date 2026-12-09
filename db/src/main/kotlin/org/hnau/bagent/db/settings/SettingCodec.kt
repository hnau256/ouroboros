package org.hnau.bagent.db.settings

internal class SettingCodec<T>(
    val decode: (String?) -> T,
    val encode: (T) -> String?,
)
