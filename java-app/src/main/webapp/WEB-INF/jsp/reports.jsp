<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Reports"/>
<c:set var="crumb" value="Insight / Printable reports"/>
<%@ include file="header.jspf" %>
<div class="grid-2 even">
    <section class="card report-card">
        <span class="big-icon tone-green"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/><path d="m9 12 2 2 4-4"/></svg></span>
        <div>
            <h3>Fleet readiness report</h3>
            <p>Every tool grouped by base, with status, location, certificate date and flags for expired or soon-due certificates. Built with JasperReports from live data.</p>
            <a class="btn" href="${ctx}/reports/readiness.pdf"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3"/></svg>Open PDF</a>
        </div>
    </section>
    <section class="card report-card">
        <span class="big-icon tone-purple"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M10 17h4V5H2v12h3"/><path d="M20 17h2v-3.34a4 4 0 0 0-1.17-2.83L19 9h-5v8h1"/><circle cx="7.5" cy="17.5" r="2.5"/><circle cx="17.5" cy="17.5" r="2.5"/></svg></span>
        <div>
            <h3>Transfer note</h3>
            <p>One page per transfer, with the route, tool details and sign-off boxes for the sending and receiving base. Open it from any transfer.</p>
            <a class="btn secondary" href="${ctx}/transfers">Go to transfers</a>
        </div>
    </section>
    <c:if test="${not empty analyticsUrl}">
    <section class="card report-card">
        <span class="big-icon tone-blue"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M3 3v18h18"/><path d="M18 17V9M13 17V5M8 17v-3"/></svg></span>
        <div>
            <h3>Certificate expiry analytics (PHP)</h3>
            <p>A separate PHP module reads the same REST API and shows certificate expiry by month and base, with a printable expiry list.</p>
            <a class="btn secondary" href="<c:out value='${analyticsUrl}'/>">Open analytics</a>
        </div>
    </section>
    </c:if>
    <section class="card report-card">
        <span class="big-icon tone-amber"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M8 4H6a2 2 0 0 0-2 2v4l-2 2 2 2v4a2 2 0 0 0 2 2h2M16 4h2a2 2 0 0 1 2 2v4l2 2-2 2v4a2 2 0 0 1-2 2h-2"/></svg></span>
        <div>
            <h3>REST API</h3>
            <p>JSON endpoints for tools, transfers, work orders and the summary. Read endpoints are open in the demo; changes need the <code>X-API-Key</code> header.</p>
            <a class="btn secondary" href="${ctx}/api/summary">Open /api/summary</a>
        </div>
    </section>
</div>
<%@ include file="footer.jspf" %>
