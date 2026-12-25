package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.service.NotFoundException;
import com.nisakhantalib.tooltrack.service.RuleException;
import com.nisakhantalib.tooltrack.service.ValidationException;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

/** For the HTML pages: shows Tomcat's error page (WEB-INF/jsp/error.jsp) with the right status code. */
@ControllerAdvice(assignableTypes = {DashboardController.class, ToolController.class, TransferController.class,
    WorkOrderController.class, ReportController.class, ActivityController.class, AuthController.class})
public class PageErrorHandler {

    @ExceptionHandler(NotFoundException.class)
    public void notFound(NotFoundException e, HttpServletResponse res) throws IOException {
        res.sendError(HttpServletResponse.SC_NOT_FOUND, e.getMessage());
    }

    @ExceptionHandler(ValidationException.class)
    public void invalid(ValidationException e, HttpServletResponse res) throws IOException {
        res.sendError(HttpServletResponse.SC_BAD_REQUEST, String.join(" ", e.getFieldErrors().values()));
    }

    @ExceptionHandler(RuleException.class)
    public void conflict(RuleException e, HttpServletResponse res) throws IOException {
        res.sendError(HttpServletResponse.SC_CONFLICT, e.getMessage());
    }
}
