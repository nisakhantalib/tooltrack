<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Fleet readiness"/>
<c:set var="crumb" value="Dashboard · as of ${todayText}"/>
<%@ include file="header.jspf" %>
<div class="kpis">
    <div class="card kpi hero">
        <c:out value="${readinessRing}" escapeXml="false"/>
        <div>
            <div class="lbl">Ready to deploy</div>
            <div class="num"><c:out value="${s.ready}"/> <span class="muted">/ <c:out value="${s.atBase}"/></span></div>
            <div class="note">tools at base with a valid certificate and nothing open against them</div>
        </div>
    </div>
    <a class="card kpi" href="${ctx}/tools?status=ON_JOB">
        <div class="lbl"><i class="dot c-ON_JOB"></i>On job</div>
        <div class="num"><c:out value="${s.byStatus.ON_JOB}"/></div>
        <div class="note">out on rigs and platforms</div>
    </a>
    <a class="card kpi" href="${ctx}/tools?status=IN_MAINTENANCE">
        <div class="lbl"><i class="dot c-IN_MAINTENANCE"></i>In maintenance</div>
        <div class="num"><c:out value="${s.byStatus.IN_MAINTENANCE}"/></div>
        <div class="note"><c:out value="${s.openWorkOrders}"/> open work orders, <c:out value="${s.overdueWorkOrders}"/> overdue</div>
    </a>
    <a class="card kpi" href="${ctx}/transfers?status=SHIPPED">
        <div class="lbl"><i class="dot c-IN_TRANSIT"></i>In transit</div>
        <div class="num"><c:out value="${s.byStatus.IN_TRANSIT}"/></div>
        <div class="note"><c:out value="${s.transfersInFlight}"/> transfers open<c:if test="${s.lateTransfers > 0}">, <span class="late"><c:out value="${s.lateTransfers}"/> late</span></c:if></div>
    </a>
    <a class="card kpi ${s.expiredCount > 0 ? 'warn' : ''}" href="${ctx}/tools">
        <div class="lbl"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>Certificates</div>
        <div class="num"><c:out value="${s.expiredCount}"/> <span class="muted">expired</span></div>
        <div class="note"><c:out value="${s.expiringCount}"/> more due in the next 30 days</div>
    </a>
</div>

<div class="grid-2">
    <div class="stack">
    <section class="card">
        <div class="card-head">
            <h2>Tools by base</h2>
            <span class="sub"><c:out value="${s.totalTools}"/> serialised tools across 5 bases</span>
        </div>
        <div class="card-body">
            <c:out value="${baseChart}" escapeXml="false"/>
            <div class="legend">
                <span><i class="c-AVAILABLE"></i>Available</span><span><i class="c-ON_JOB"></i>On job</span>
                <span><i class="c-IN_MAINTENANCE"></i>In maintenance</span><span><i class="c-IN_TRANSIT"></i>In transit</span>
            </div>
        </div>
    </section>
    <section class="card">
        <div class="card-head">
            <h2>Maintenance completed</h2>
            <span class="sub">last 6 months · average <c:out value="${s.avgTurnaroundDays}"/> days from opening to done</span>
        </div>
        <div class="card-body"><c:out value="${monthChart}" escapeXml="false"/></div>
    </section>
    </div>
    <section class="card">
        <div class="card-head"><h2>Needs attention</h2><span class="sub">act on these first</span></div>
        <ul class="attention">
            <c:forEach var="t" items="${s.expired}">
                <li><span class="badge-icon tone-red"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0zM12 9v4M12 17h.01"/></svg></span>
                    <div><a class="what" href="${ctx}/tools/view?id=${t.id}"><c:out value="${t.serialNo}"/></a> certificate expired
                    <div class="why"><c:out value="${t.toolType} · ${t.baseName} · expired ${t.certDueText}"/>. It can't go to a rig until recertified.</div></div></li>
            </c:forEach>
            <c:forEach var="w" items="${s.overdue}">
                <li><span class="badge-icon tone-amber"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="10"/><path d="M12 6v6l4 2"/></svg></span>
                    <div><a class="what" href="${ctx}/work-orders/view?id=${w.id}"><c:out value="${w.reference}"/></a> overdue
                    <div class="why"><c:out value="${w.title} · ${w.toolSerial} · due ${w.dueText}"/></div></div></li>
            </c:forEach>
            <c:forEach var="x" items="${s.late}">
                <li><span class="badge-icon tone-purple"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M10 17h4V5H2v12h3"/><path d="M20 17h2v-3.34a4 4 0 0 0-1.17-2.83L19 9h-5v8h1"/><circle cx="7.5" cy="17.5" r="2.5"/><circle cx="17.5" cy="17.5" r="2.5"/></svg></span>
                    <div><a class="what" href="${ctx}/transfers/view?id=${x.id}"><c:out value="${x.reference}"/></a> past its ETA
                    <div class="why"><c:out value="${x.toolSerial} · ${x.fromBaseName} to ${x.toBaseName} · ETA ${x.etaText}"/></div></div></li>
            </c:forEach>
            <c:forEach var="t" items="${s.expiring}" end="3">
                <li><span class="badge-icon tone-blue"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="4" width="18" height="18" rx="2"/><path d="M16 2v4M8 2v4M3 10h18"/></svg></span>
                    <div><a class="what" href="${ctx}/tools/view?id=${t.id}"><c:out value="${t.serialNo}"/></a> certificate due in <c:out value="${t.certDaysLeft}"/> days
                    <div class="why"><c:out value="${t.toolType} · ${t.baseName} · due ${t.certDueText}"/></div></div></li>
            </c:forEach>
            <c:if test="${empty s.expired and empty s.overdue and empty s.late and empty s.expiring}"><li class="empty">Nothing needs attention.</li></c:if>
        </ul>
    </section>
</div>

    <section class="card">
        <div class="card-head"><h2>Recent activity</h2><a class="sub" href="${ctx}/tools">all tools</a></div>
        <ul class="timeline two-col">
            <c:forEach var="e" items="${events}">
                <li class="t-${e.eventType}">
                    <div class="desc"><a href="${ctx}/tools/view?id=${e.toolId}"><c:out value="${e.toolSerial}"/></a> · <c:out value="${e.description}"/></div>
                    <div class="meta"><c:out value="${e.when} · ${e.actor}"/></div>
                </li>
            </c:forEach>
        </ul>
    </section>

<%@ include file="footer.jspf" %>
