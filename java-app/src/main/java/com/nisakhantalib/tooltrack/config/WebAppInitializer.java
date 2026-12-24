package com.nisakhantalib.tooltrack.config;

import org.springframework.web.servlet.support.AbstractAnnotationConfigDispatcherServletInitializer;

/** Starts Spring when Tomcat loads the app. AppConfig is the root context; WebConfig is the DispatcherServlet's. */
public class WebAppInitializer extends AbstractAnnotationConfigDispatcherServletInitializer {
    @Override
    protected Class<?>[] getRootConfigClasses() { return new Class<?>[] {AppConfig.class}; }

    @Override
    protected Class<?>[] getServletConfigClasses() { return new Class<?>[] {WebConfig.class}; }

    @Override
    protected String[] getServletMappings() { return new String[] {"/"}; }
}
