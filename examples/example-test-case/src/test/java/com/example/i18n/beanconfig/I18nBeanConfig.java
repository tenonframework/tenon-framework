package com.example.i18n.beanconfig;

import org.tenonframework.ioc.mark.Bean;
import org.tenonframework.ioc.mark.Config;
import org.tenonframework.web.i18n.I18nConfiguration;

import java.util.Locale;

/**
 * Provides an i18n configuration through a {@code @Bean} factory method.
 *
 * @author Tang
 */
@Config
public class I18nBeanConfig {

    /**
     * Creates a configuration that must take precedence over config.yml.
     * @return the configuration
     */
    @Bean
    public I18nConfiguration i18nConfiguration() {
        return new I18nConfiguration()
                .setDefaultLocale("en-US")
                .setSupportedLocales("en-US", "zh-CN")
                .addMessage(Locale.forLanguageTag("en-US"), "greeting", "Bean greeting, {0}")
                .addMessage(Locale.forLanguageTag("en-US"), "welcome", "Bean welcome")
                .addMessage(Locale.forLanguageTag("zh-CN"), "greeting", "Bean 你好，{0}");
    }
}
