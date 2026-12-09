package org.hnau.bagent.db.settings

import java.sql.Connection
import java.sql.PreparedStatement

private object SettingsDBConstants {

    const val Table = "settings"
    const val OwnerColumn = "owner"
    const val NameColumn = "name"
    const val ValueColumn = "value"
}

internal fun Connection.readSettings(
    owner: String,
): Map<String, String> = prepareStatement(
    """
    SELECT ${SettingsDBConstants.NameColumn},
           ${SettingsDBConstants.ValueColumn}
    FROM ${SettingsDBConstants.Table}
    WHERE ${SettingsDBConstants.OwnerColumn} = ?
    """.trimIndent()
)
    .apply {
        setString(1, owner)
    }
    .use { statement ->
        statement
            .executeQuery()
            .use { resultSet ->
                buildList {
                    while (resultSet.next()) {
                        add(
                            resultSet.getString(SettingsDBConstants.NameColumn) to
                                resultSet.getString(SettingsDBConstants.ValueColumn)
                        )
                    }
                }
            }
    }
    .toMap()

internal fun Connection.upsertSetting(
    owner: String,
    key: String,
    value: String,
) {
    prepareStatement(
        """
        INSERT INTO ${SettingsDBConstants.Table} (
            ${SettingsDBConstants.OwnerColumn},
            ${SettingsDBConstants.NameColumn},
            ${SettingsDBConstants.ValueColumn}
        )
        VALUES (?, ?, ?)
        ON CONFLICT (${SettingsDBConstants.OwnerColumn}, ${SettingsDBConstants.NameColumn})
            DO UPDATE SET ${SettingsDBConstants.ValueColumn} = excluded.${SettingsDBConstants.ValueColumn}
        """.trimIndent()
    )
        .apply {
            setString(1, owner)
            setString(2, key)
            setString(3, value)
        }
        .use(PreparedStatement::executeUpdate)
}
