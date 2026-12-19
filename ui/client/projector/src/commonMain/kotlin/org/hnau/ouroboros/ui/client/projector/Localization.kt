package org.hnau.ouroboros.ui.client.projector

import androidx.compose.runtime.Immutable
import org.hnau.remotestate.utils.ui.ConnectionStateLocalization

@Immutable
data class Localization(
    val appName: String = "Ouroboros",
    val connecting: String = "Подключение…",
    val connectionState: ConnectionStateLocalization = ConnectionStateLocalization(
        connecting = connecting,
        disconnected = "Нет связи с сервером",
        nextAttemptIn = "Повторная попытка через",
        reconnectNow = "Подключиться сейчас",
    ),
    val login: String = "Логин",
    val password: String = "Пароль",
    val loginShouldNotBeEmpty: String = "Введите логин",
    val passwordShouldNotBeEmpty: String = "Введите пароль",
    val signIn: String = "Войти",
    val unknownCredentials: String = "Неверный логин или пароль",
    val connectionError: String = "Не удалось связаться с сервером",
    val logout: String = "Выйти",
    val settings: String = "Настройки",
    val llmConnectionConfig: String = "Подключение к LLM",
    val notConfigured: String = "Не настроено",
) {

    companion object {

        val default: Localization = Localization()
    }
}
