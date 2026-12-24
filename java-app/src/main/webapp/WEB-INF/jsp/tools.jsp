<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Tools"/>
<c:set var="crumb" value="Operations / Tools"/>
<%@ include file="header.jspf" %>
<section class="card">
    <form class="toolbar" method="get" action="${ctx}/tools">
        <div class="field grow">
            <label for="q">Search</label>
            <input id="q" type="search" name="q" value="<c:out value='${f.q()}'/>" placeholder="Serial number or tool type, for example MWD">
        </div>
        <div class="field">
            <label for="status">Status</label>
            <select id="status" name="status">
                <option value="">All statuses</option>
                <c:forEach var="st" items="${statuses}"><option value="${st}" ${st.name() == f.status() ? 'selected' : ''}><c:out value="${st.label}"/></option></c:forEach>
            </select>
        </div>
        <div class="field">
            <label for="base">Base</label>
            <select id="base" name="base">
                <option value="">All bases</option>
                <c:forEach var="b" items="${bases}"><option value="${b.id}" ${(''+=b.id) == f.base() ? 'selected' : ''}><c:out value="${b.name}"/></option></c:forEach>
            </select>
        </div>
        <div class="field">
            <label for="category">Category</label>
            <select id="category" name="category">
                <option value="">All categories</option>
                <c:forEach var="cat" items="${categories}"><option value="<c:out value='${cat}'/>" ${cat == f.category() ? 'selected' : ''}><c:out value="${cat}"/></option></c:forEach>
            </select>
        </div>
        <button class="btn" type="submit"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M22 3H2l8 9.46V19l4 2v-8.54L22 3z"/></svg>Apply</button>
        <a class="btn secondary" href="${ctx}/tools">Clear</a>
    </form>
    <div class="card-head">
        <h2><c:out value="${tools.size()}"/> tools</h2>
        <a class="btn secondary small" href="${ctx}/reports/readiness.pdf"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3"/></svg>Readiness report (PDF)</a>
    </div>
    <div class="table-wrap">
        <table class="grid">
            <thead><tr><th>Tool</th><th>Base</th><th>Status</th><th>Certificate</th><th>Open work</th><th>Ready</th></tr></thead>
            <tbody>
            <c:forEach var="t" items="${tools}">
                <tr class="${t.certExpired ? 'flag' : ''}">
                    <td><a class="strong mono" href="${ctx}/tools/view?id=${t.id}"><c:out value="${t.serialNo}"/></a><span class="sub"><c:out value="${t.toolType}"/></span></td>
                    <td><c:out value="${t.baseName}"/><span class="sub"><c:out value="${t.baseCode}"/></span></td>
                    <td><span class="tag s-${t.status}"><c:out value="${t.status.label}"/></span><c:if test="${not empty t.location}"><span class="sub"><c:out value="${t.location}"/></span></c:if></td>
                    <td><c:out value="${t.certDueText}"/>
                        <c:choose>
                            <c:when test="${t.certExpired}"><span class="tag plain cert-expired">Expired</span></c:when>
                            <c:when test="${t.certExpiringSoon}"><span class="tag plain cert-soon"><c:out value="${t.certDaysLeft}"/> days</span></c:when>
                        </c:choose>
                    </td>
                    <td><c:out value="${t.openWorkOrders == 0 ? '-' : t.openWorkOrders}"/><c:if test="${t.pendingTransfer}"><span class="sub">transfer pending</span></c:if></td>
                    <td><c:if test="${t.ready}"><span class="ok-text">Ready</span></c:if></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <c:if test="${empty tools}"><div class="empty">No tools match these filters.</div></c:if>
    </div>
</section>
<%@ include file="footer.jspf" %>
