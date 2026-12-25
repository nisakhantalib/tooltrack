<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Work orders"/>
<c:set var="crumb" value="Operations / Maintenance work orders"/>
<%@ include file="header.jspf" %>
<section class="card">
    <form class="toolbar" method="get" action="${ctx}/work-orders">
        <div class="field grow"><label for="q">Search</label>
            <input id="q" type="search" name="q" value="<c:out value='${q}'/>" placeholder="Title, serial number or assignee"></div>
        <div class="field"><label for="status">Status</label>
            <select id="status" name="status">
                <option value="OPEN_ALL" ${selectedStatus == 'OPEN_ALL' ? 'selected' : ''}>Open and in progress</option>
                <option value="" ${empty selectedStatus ? 'selected' : ''}>All</option>
                <c:forEach var="st" items="${statuses}"><option value="${st}" ${selectedStatus == st.name() ? 'selected' : ''}><c:out value="${st.label}"/></option></c:forEach>
            </select></div>
        <div class="field"><label for="type">Type</label>
            <select id="type" name="type">
                <option value="">All types</option>
                <c:forEach var="ty" items="${types}"><option value="${ty}" ${selectedType == ty.name() ? 'selected' : ''}><c:out value="${ty.label}"/></option></c:forEach>
            </select></div>
        <button class="btn" type="submit">Apply</button>
        <c:if test="${me.canChange()}"><a class="btn green" href="${ctx}/work-orders/new"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14"/></svg>New work order</a></c:if>
    </form>
    <div class="table-wrap">
        <table class="grid">
            <thead><tr><th>Work order</th><th>Tool</th><th>Type</th><th>Priority</th><th>Status</th><th>Assignee</th><th>Due</th></tr></thead>
            <tbody>
            <c:forEach var="w" items="${p.items}">
                <tr class="${w.overdue ? 'flag' : ''}">
                    <td><a class="strong" href="${ctx}/work-orders/view?id=${w.id}"><c:out value="${w.reference}"/></a><span class="sub"><c:out value="${w.title}"/></span></td>
                    <td><a class="mono" href="${ctx}/tools/view?id=${w.toolId}"><c:out value="${w.toolSerial}"/></a><span class="sub"><c:out value="${w.baseName}"/></span></td>
                    <td><c:out value="${w.type.label}"/></td>
                    <td><span class="tag plain p-${w.priority}"><c:out value="${w.priority.label}"/></span></td>
                    <td><span class="tag s-${w.status}"><c:out value="${w.status.label}"/></span></td>
                    <td><c:out value="${empty w.assignee ? 'Unassigned' : w.assignee}"/></td>
                    <td><c:out value="${w.dueText}"/><c:if test="${w.overdue}"><br><span class="late">Overdue</span></c:if></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <c:if test="${empty p.items}"><div class="empty">No work orders match.</div></c:if>
    </div>
    <div class="pager">
        <span>Showing <c:out value="${p.from}"/>–<c:out value="${p.to}"/> of <c:out value="${p.total}"/></span>
        <c:url var="prevUrl" value="/work-orders"><c:param name="status" value="${selectedStatus}"/><c:param name="type" value="${selectedType}"/><c:param name="q" value="${q}"/><c:param name="page" value="${p.page - 1}"/></c:url>
        <c:url var="nextUrl" value="/work-orders"><c:param name="status" value="${selectedStatus}"/><c:param name="type" value="${selectedType}"/><c:param name="q" value="${q}"/><c:param name="page" value="${p.page + 1}"/></c:url>
        <span class="btns">
            <c:if test="${p.hasPrevious}"><a class="btn secondary small" href="${prevUrl}">Previous</a></c:if>
            <c:if test="${p.hasNext}"><a class="btn secondary small" href="${nextUrl}">Next</a></c:if>
        </span>
    </div>
</section>
<%@ include file="footer.jspf" %>
