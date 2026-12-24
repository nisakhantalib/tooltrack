package com.nisakhantalib.tooltrack.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.nisakhantalib.tooltrack.web.ApiKeyInterceptor;
import com.nisakhantalib.tooltrack.web.CookieFlashMapManager;
import com.nisakhantalib.tooltrack.web.CsrfInterceptor;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.ByteArrayHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewResolverRegistry;
import org.springframework.web.servlet.FlashMapManager;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurationSupport;

/** Spring MVC: JSP views, static files, JSON date format and the two interceptors. */
@Configuration
@ComponentScan(basePackages = "com.nisakhantalib.tooltrack.web")
public class WebConfig extends WebMvcConfigurationSupport {
    private static final Logger LOG = Logger.getLogger(WebConfig.class.getName());

    /** A view name such as "tools" becomes /WEB-INF/jsp/tools.jsp. */
    @Override
    protected void configureViewResolvers(ViewResolverRegistry registry) {
        registry.jsp("/WEB-INF/jsp/", ".jsp");
    }

    @Override
    protected void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/css/**").addResourceLocations("/css/");
    }

    @Override
    protected void addInterceptors(InterceptorRegistry registry) {
        String apiKey = AppConfig.env("API_KEY", "dev-key");
        if ("dev-key".equals(apiKey)) LOG.warning("API_KEY not set: using the development key 'dev-key'");
        registry.addInterceptor(new ApiKeyInterceptor(apiKey)).addPathPatterns("/api/**");
        registry.addInterceptor(new CsrfInterceptor()).addPathPatterns("/**").excludePathPatterns("/api/**", "/css/**");
    }

    /**
     * Only three converters: bytes (the PDFs), text, and JSON. Setting them explicitly matters because
     * JasperReports brings Jackson's XML module, and Spring would otherwise answer some requests in XML.
     * Dates in JSON are plain text, for example "2026-12-31".
     */
    @Override
    protected void configureMessageConverters(List<HttpMessageConverter<?>> converters) {
        ObjectMapper mapper = new ObjectMapper();
        SimpleModule dates = new SimpleModule("iso-dates");
        dates.addSerializer(LocalDate.class, ToStringSerializer.instance);
        dates.addSerializer(LocalDateTime.class, ToStringSerializer.instance);
        mapper.registerModule(dates);
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        converters.add(new ByteArrayHttpMessageConverter());
        converters.add(new StringHttpMessageConverter(StandardCharsets.UTF_8));
        converters.add(new MappingJackson2HttpMessageConverter(mapper));
    }

    /** Flash messages in a cookie, not the session, so they work when the app runs as several copies. */
    @Override
    @Bean
    public FlashMapManager flashMapManager() {
        return new CookieFlashMapManager();
    }
}
