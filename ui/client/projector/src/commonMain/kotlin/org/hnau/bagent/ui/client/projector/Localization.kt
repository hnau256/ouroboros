package org.hnau.bagent.ui.client.projector

import androidx.compose.runtime.Immutable

@Immutable
data class Localization(
    val appName: String = "BAgent",
    val connecting: String = "Подключение…",
    val disconnected: String = "Нет связи с сервером",
    val nextAttemptAt: String = "Повторная попытка в",
    val signInTitle: String = "Вход",
    val login: String = "Логин",
    val password: String = "Пароль",
    val loginShouldNotBeEmpty: String = "Введите логин",
    val passwordShouldNotBeEmpty: String = "Введите пароль",
    val signIn: String = "Войти",
    val unknownCredentials: String = "Неверный логин или пароль",
    val connectionError: String = "Не удалось связаться с сервером",
    val logout: String = "Выйти",
) {

    companion object {

        val default: Localization = Localization()
    }
}
