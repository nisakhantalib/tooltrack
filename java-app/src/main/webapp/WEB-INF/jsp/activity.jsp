<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Activity log"/>
<c:set var="crumb" value="Insight / Who did what, when"/>
<%@ include file="header.jspf" %>
<section class="card">
    <form class="toolbar" method="get" action="${ctx}/activity">
        <div class="field"><label for="actor">Done by</label>
            <select id="actor" name="actor"><option value="">Everyone</option>
                <c:forEach var="a" items="${actors}"><option ${a == f.actor ? 'selected' : ''}><c:out value="${a}"/></option></c:forEach></select></div>
        <div class="field"><label for="type">Type</label>
            <select id="type" name="type"><option value="">All types</option>
                <c:forEach var="t" items="${types}"><option ${t == f.type ? 'selected' : ''}><c:out value="${t}"/></option></c:forEach></select></div>
        <div class="field"><label for="from">From</label><input id="from" type="date" name="from" value="<c:out value='${f.from}'/>"></div>
        <div class="field"><label for="to">To</label><input id="to" type="date" name="to" value="<c:out value='${f.to}'/>"></div>
        <button class="btn" type="submit">Filter</button>
        <a class="btn secondary" href="${ctx}/activity.csv?actor=<c:out value='${f.actor}'/>&amp;type=<c:out value='${f.type}'/>&amp;from=<c:out value='${f.from}'/>&amp;to=<c:out value='${f.to}'/>">Export CSV</a>
    </form>
    <c:if test="${not empty filterError}"><div class="card-body"><div class="alert error" role="alert"><c:out value="${filterError}"/></div></div></c:if>
    <div class="table-wrap">
        <table class="grid">
            <thead><tr><th>When</th><th>Tool</th><th>Type</th><th>What happened</th><th>Done by</th></tr></thead>
            <tbody>
            <c:forEach var="e" items="${events}">
                <tr>
                    <td class="nowrap"><c:out value="${e.when}"/></td>
                    <td><a class="mono" href="${ctx}/tools/view?id=${e.toolId}"><c:out value="${e.toolSerial}"/></a></td>
                    <td><span class="tag"><c:out value="${e.eventType}"/></span></td>
                    <td><c:out value="${e.description}"/></td>
                    <td class="nowrap"><c:out value="${e.actor}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <c:if test="${empty events}"><div class="empty">Nothing matches these filters.</div></c:if>
    </div>
    <div class="card-body muted">Showing up to ${limit} entries, newest first. The log is written in the same database transaction as each change, so it can't miss one.</div>
</section>
<%@ include file="footer.jspf" %>
