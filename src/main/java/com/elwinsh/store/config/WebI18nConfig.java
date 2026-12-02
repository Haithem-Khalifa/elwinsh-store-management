package com.elwinsh.store.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import org.springframework.web.servlet.i18n.SessionLocaleResolver;

import java.util.Locale;

/**
 * Configures Spring MVC Internationalization (i18n) for live English (LTR) <-> Arabic (RTL)
 * switching.
 *
 * <p>HOW IT WORKS: 1. `SessionLocaleResolver` remembers the user's chosen language inside their
 * HTTP session (defaulting to English on first visit). 2. `LocaleChangeInterceptor` watches EVERY
 * incoming request for `?lang=en` or `?lang=ar` and updates the session locale automatically before
 * the controller & Thymeleaf render. 3. Inside Thymeleaf, `#{key}` reads from `messages.properties`
 * (EN) or `messages_ar.properties` (AR), and `#locale.language == 'ar'` switches HTML `dir="rtl"` +
 * selects MariaDB Arabic fields (`nameAr`, `addressAr`).
 */
@Configuration
public class WebI18nConfig implements WebMvcConfigurer {

    /**
     * Bean name MUST be `localeResolver` because Spring's DispatcherServlet looks up the
     * LocaleResolver specifically by this exact bean name.
     */
    @Bean
    public LocaleResolver localeResolver() {
        SessionLocaleResolver resolver = new SessionLocaleResolver();
        resolver.setDefaultLocale(Locale.ENGLISH);
        return resolver;
    }

    /**
     * Intercepts any URL containing `?lang=ar` or `?lang=en` (e.g., `/store?lang=ar`) and persists
     * the new locale via the `localeResolver()` bean above.
     */
    @Bean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName("lang");
        return interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(localeChangeInterceptor());
    }
}
