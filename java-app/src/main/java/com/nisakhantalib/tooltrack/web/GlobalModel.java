package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.config.AppConfig;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Values every page needs, such as the link to the PHP analytics module in the sidebar. */
@ControllerAdvice(assignableTypes = {DashboardController.class, ToolController.class, TransferController.class,
    WorkOrderController.class, ReportController.class, ActivityController.class, AuthController.class})
public class GlobalModel {
    @ModelAttribute("analyticsUrl")
    public String analyticsUrl() {
        return AppConfig.env("ANALYTICS_URL", "");
    }
}
