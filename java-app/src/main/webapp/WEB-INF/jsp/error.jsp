<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" isErrorPage="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="code" value="${requestScope['jakarta.servlet.error.status_code']}"/>
<c:set var="pageTitle" value="${code == 404 ? 'Page not found' : (code == 409 ? 'That change isn’t allowed' : (code == 400 ? 'Check your input' : (code == 403 ? 'Not allowed' : 'Something went wrong')))}"/>
<c:set var="crumb" value="Error ${code}"/>
<%@ include file="header.jspf" %>
<section class="card">
    <div class="card-body">
        <%-- Only 4xx messages come from our own code; for 500s nothing internal is shown. --%>
        <p><c:out value="${code lt 500 and not empty requestScope['jakarta.servlet.error.message'] ? requestScope['jakarta.servlet.error.message'] : 'Please try again. If it keeps happening, the server log has the details.'}"/></p>
        <p><a class="btn" href="${ctx}/">Back to the dashboard</a></p>
    </div>
</section>
<%@ include file="footer.jspf" %>
