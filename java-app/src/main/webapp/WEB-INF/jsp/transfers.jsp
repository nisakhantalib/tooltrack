<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Transfers"/>
<c:set var="crumb" value="Operations / Transfers between bases"/>
<%@ include file="header.jspf" %>
<section class="card">
    <div class="card-head">
        <div class="chips">
            <a class="chip ${empty selectedStatus ? 'active' : ''}" href="${ctx}/transfers">All</a>
            <c:forEach var="st" items="${statuses}">
                <a class="chip ${selectedStatus == st.name() ? 'active' : ''}" href="${ctx}/transfers?status=${st}"><c:out value="${st.label}"/></a>
            </c:forEach>
        </div>
        <span class="sub">Request a transfer from a tool's page. Only available tools can move.</span>
    </div>
    <div class="table-wrap">
        <table class="grid">
            <thead><tr><th>Reference</th><th>Tool</th><th>Route</th><th>Status</th><th>Requested</th><th>ETA</th><th></th></tr></thead>
            <tbody>
            <c:forEach var="x" items="${transfers}">
                <tr class="${x.late ? 'flag' : ''}">
                    <td><a class="strong mono" href="${ctx}/transfers/view?id=${x.id}"><c:out value="${x.reference}"/></a></td>
                    <td><a class="mono" href="${ctx}/tools/view?id=${x.toolId}"><c:out value="${x.toolSerial}"/></a><span class="sub"><c:out value="${x.toolType}"/></span></td>
                    <td><c:out value="${x.fromBaseName}"/> → <c:out value="${x.toBaseName}"/></td>
                    <td><span class="tag s-${x.status}"><c:out value="${x.status.label}"/></span></td>
                    <td><c:out value="${x.requestedText}"/><span class="sub"><c:out value="${x.requestedBy}"/></span></td>
                    <td><c:out value="${x.etaText}"/><c:if test="${x.late}"><br><span class="late">Past ETA</span></c:if></td>
                    <td><a class="btn secondary small" href="${ctx}/transfers/note.pdf?id=${x.id}">Note (PDF)</a></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <c:if test="${empty transfers}"><div class="empty">No transfers with this status.</div></c:if>
    </div>
</section>
<%@ include file="footer.jspf" %>
