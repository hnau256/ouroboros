package org.hnau.ouroboros.ui.client.projector

import androidx.compose.runtime.Immutable
import org.hnau.remotestate.utils.ui.ConnectionStateLocalization

@Immutable
data class Localization(
    val appName: String = "Ouroboros",
    val initializing: String = "Загрузка настроек…",
    val protocol: String = "Протокол",
    val serverAddress: String = "Адрес",
    val serverAddressShouldNotBeEmpty: String = "Введите адрес",
    val serverAddressIncorrect: String = "Некорректный адрес",
    val port: String = "Порт",
    val portShouldNotBeEmpty: String = "Введите порт",
    val portIncorrect: String = "Некорректный порт",
    val connect: String = "Подключиться",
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
    val mainCircleUserPrompt: String = "Промпт главного цикла",
    val llmProvider: String = "Провайдер",
    val chooseProvider: String = "Выберите провайдера",
    val deepSeek: String = "DeepSeek",
    val ollama: String = "Ollama",
    val apiKey: String = "API-ключ",
    val apiKeyShouldNotBeEmpty: String = "Введите API-ключ",
    val ollamaUrl: String = "URL сервера Ollama",
    val ollamaUrlIncorrect: String = "Некорректный URL",
    val configureProvider: String = "Настроить провайдера",
    val changeProvider: String = "Изменить провайдера",
    val save: String = "Сохранить",
    val notConfigured: String = "Не настроено",
    val models: String = "Модели",
    val modelsLoading: String = "Загрузка моделей…",
    val modelsLoadError: String = "Не удалось загрузить модели",
    val modelsEmpty: String = "Модели не найдены",
    val retry: String = "Повторить",
    val messageForAgent: String = "Сообщение агенту",
    val messages: String = "Сообщения",
    val memory: String = "Память",
    val memoryEmpty: String = "Записи отсутствуют",
    val memoryRecordOld: String = "Старая запись",
    val memoryRecordNew: String = "Новая запись",
    val mainCircleState: String = "Статус главного цикла",
    val mainCircleStateIterationError: (error: String) -> String = { error -> "Ошибка итерации: $error"},
    val mainCircleStateWorking: String = "Работает",
    val mainCircleStateWaitingForLLMConfig: String = "Ожидание настройки подключения к поставщику LLM",
    val mainCircleStateWaitingForNewMemoryRecords: String = "Ожидание новых событий",
) {

    companion object {

        val default: Localization = Localization()
    }
}
