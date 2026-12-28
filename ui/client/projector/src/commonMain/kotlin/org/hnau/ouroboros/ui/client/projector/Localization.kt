package org.hnau.ouroboros.ui.client.projector

import androidx.compose.runtime.Immutable
import org.hnau.remotestate.utils.ui.ConnectionStateLocalization

@Immutable
data class Localization(
    internal val appName: String = "Ouroboros",
    internal val initializing: String = "Загрузка настроек…",
    internal val protocol: String = "Протокол",
    internal val serverAddress: String = "Адрес",
    internal val serverAddressShouldNotBeEmpty: String = "Введите адрес",
    internal val serverAddressIncorrect: String = "Некорректный адрес",
    internal val port: String = "Порт",
    internal val portShouldNotBeEmpty: String = "Введите порт",
    internal val portIncorrect: String = "Некорректный порт",
    internal val connect: String = "Подключиться",
    internal val connecting: String = "Подключение…",
    internal val connectionState: ConnectionStateLocalization = ConnectionStateLocalization(
        connecting = connecting,
        disconnected = "Нет связи с сервером",
        nextAttemptIn = "Повторная попытка через",
        reconnectNow = "Подключиться сейчас",
    ),
    internal val login: String = "Логин",
    internal val password: String = "Пароль",
    internal val loginShouldNotBeEmpty: String = "Введите логин",
    internal val passwordShouldNotBeEmpty: String = "Введите пароль",
    internal val signIn: String = "Войти",
    internal val unknownCredentials: String = "Неверный логин или пароль",
    internal val connectionError: String = "Не удалось связаться с сервером",
    internal val logout: String = "Выйти",
    internal val settings: String = "Настройки",
    internal val llmConnectionConfig: String = "Подключение к LLM",
    internal val mainCircleUserPrompt: String = "Промпт главного цикла",
    internal val llmProvider: String = "Провайдер",
    internal val chooseProvider: String = "Выберите провайдера",
    internal val deepSeek: String = "DeepSeek",
    internal val ollama: String = "Ollama",
    internal val apiKey: String = "API-ключ",
    internal val apiKeyShouldNotBeEmpty: String = "Введите API-ключ",
    internal val ollamaUrl: String = "URL сервера Ollama",
    internal val ollamaUrlIncorrect: String = "Некорректный URL",
    internal val configureProvider: String = "Настроить провайдера",
    internal val changeProvider: String = "Изменить провайдера",
    internal val save: String = "Сохранить",
    internal val notConfigured: String = "Не настроено",
    internal val models: String = "Модели",
    internal val modelsLoading: String = "Загрузка моделей…",
    internal val modelsLoadError: String = "Не удалось загрузить модели",
    internal val modelsEmpty: String = "Модели не найдены",
    internal val retry: String = "Повторить",
    internal val messageForAgent: String = "Сообщение агенту",
    internal val messages: String = "Сообщения",
    internal val memory: String = "Память",
    internal val status: String = "Статус",
    internal val attentions: String = "Требуется решение",
    internal val attentionsEmpty: String = "Нет объектов, требующих решения",
    internal val llmConnectionIsNotConfigured: String = "Подключение к LLM не настроено",
    internal val memoryEmpty: String = "Записи отсутствуют",
    internal val memoryRecordOld: String = "Старая запись",
    internal val memoryRecordNew: String = "Новая запись",
    internal val mainCircleState: String = "Статус главного цикла",
    internal val mainCircleStateIterationError: (error: String) -> String = { error -> "Ошибка итерации: $error"},
    internal val mainCircleStateWorking: String = "Работает",
    internal val mainCircleStateWaitingForLLMConfig: String = "Ожидание настройки подключения к поставщику LLM",
    internal val mainCircleStateWaitingForNewMemoryRecords: String = "Ожидание новых событий",
) {

    companion object {

        val default: Localization = Localization()
    }
}
