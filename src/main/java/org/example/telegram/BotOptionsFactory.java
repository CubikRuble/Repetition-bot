package org.example.telegram;

import java.net.Authenticator;
import java.net.PasswordAuthentication;
import java.util.Optional;
import org.example.Environment;
import org.telegram.telegrambots.bots.DefaultBotOptions;

/**
 * Создаёт настройки подключения бота к Telegram. Если сервер не может напрямую подключиться к
 * Telegram (он заблокирован у провайдера), бот ходит туда через прокси-сервер. Прокси
 * задаётся переменными окружения; если {@code TELEGRAM_PROXY_HOST} не задана, бот подключается напрямую.
 */
public class BotOptionsFactory {

    /** Название переменной окружения с адресом прокси-сервера. */
    private static final String PROXY_HOST_ENV_VAR = "TELEGRAM_PROXY_HOST";

    /** Название переменной окружения с портом прокси-сервера. */
    private static final String PROXY_PORT_ENV_VAR = "TELEGRAM_PROXY_PORT";

    /** Название переменной окружения с типом прокси: {@code SOCKS5}, {@code SOCKS4} или {@code HTTP}. */
    private static final String PROXY_TYPE_ENV_VAR = "TELEGRAM_PROXY_TYPE";

    /** Название переменной окружения с логином прокси; необязательная, если прокси работает по IP-доступу. */
    private static final String PROXY_USER_ENV_VAR = "TELEGRAM_PROXY_USER";

    /** Название переменной окружения с паролем прокси; нужна вместе с логином. */
    private static final String PROXY_PASSWORD_ENV_VAR = "TELEGRAM_PROXY_PASSWORD";

    /** Тип прокси, который используется, если {@code TELEGRAM_PROXY_TYPE} не задана. */
    private static final String DEFAULT_PROXY_TYPE = "SOCKS5";

    /**
     * Собирает настройки бота из переменных окружения.
     * @param environment доступ к переменным окружения
     * @return настройки с прокси, если задан {@code TELEGRAM_PROXY_HOST}, иначе настройки без прокси
     * @throws IllegalStateException если задан адрес прокси, но не задан порт, или задан логин без пароля
     * @throws IllegalArgumentException если порт не число или тип прокси неизвестен
     */
    public DefaultBotOptions create(Environment environment) {
        DefaultBotOptions options = new DefaultBotOptions();
        Optional<String> host = environment.find(PROXY_HOST_ENV_VAR);
        if (host.isEmpty()) {
            return options;
        }
        options.setProxyHost(host.get());
        options.setProxyPort(Integer.parseInt(environment.require(PROXY_PORT_ENV_VAR).trim()));
        String type = environment.find(PROXY_TYPE_ENV_VAR).orElse(DEFAULT_PROXY_TYPE);
        options.setProxyType(DefaultBotOptions.ProxyType.valueOf(type.trim().toUpperCase()));
        Optional<String> user = environment.find(PROXY_USER_ENV_VAR);
        if (user.isPresent()) {
            registerProxyLogin(user.get(), environment.require(PROXY_PASSWORD_ENV_VAR));
        }
        return options;
    }

    /**
     * Сообщает Java логин и пароль прокси. {@link Authenticator#setDefault(Authenticator)} задаёт
     * обработчик, который Java вызывает, когда прокси просит авторизацию: он возвращает логин и пароль.
     * @param user логин прокси
     * @param password пароль прокси
     */
    private void registerProxyLogin(String user, String password) {
        Authenticator.setDefault(new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(user, password.toCharArray());
            }
        });
    }
}
