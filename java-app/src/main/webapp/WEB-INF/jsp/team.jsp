<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="Team and sign-ins"/>
<c:set var="crumb" value="Insight / Accounts and security (supervisors only)"/>
<%@ include file="header.jspf" %>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2>Accounts</h2><span class="sub">5 wrong passwords lock an account for 15 minutes</span></div>
    <div class="table-wrap">
        <table class="grid">
            <thead><tr><th>Name</th><th>Role</th><th>Last sign-in</th><th>Status</th></tr></thead>
            <tbody>
            <c:forEach var="u" items="${users}">
                <tr>
                    <td><b><c:out value="${u.fullName}"/></b><span class="sub mono"><c:out value="${u.username}"/></span></td>
                    <td><c:out value="${u.role.label}"/></td>
                    <td><c:out value="${u.lastLoginText}"/></td>
                    <td>
                        <c:choose>
                            <c:when test="${not empty u.lockedUntilText}">
                                <span class="outcome-bad">Locked until <c:out value="${u.lockedUntilText}"/></span>
                                <form method="post" action="${ctx}/team/unlock"><input type="hidden" name="_csrf" value="${csrf}">
                                    <input type="hidden" name="username" value="<c:out value='${u.username}'/>">
                                    <button class="btn secondary small" type="submit">Unlock</button></form>
                            </c:when>
                            <c:when test="${u.failedLogins > 0}"><span class="outcome-bad">${u.failedLogins} wrong password(s)</span></c:when>
                            <c:otherwise><span class="outcome-ok">Active</span></c:otherwise>
                        </c:choose>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>
</section>
<section class="card">
    <div class="card-head"><h2>Recent sign-in attempts</h2><span class="sub">Last 40</span></div>
    <div class="table-wrap">
        <table class="grid">
            <thead><tr><th>When</th><th>Username</th><th>Outcome</th><th>IP address</th></tr></thead>
            <tbody>
            <c:forEach var="s" items="${signIns}">
                <tr>
                    <td class="nowrap"><c:out value="${s.when}"/></td>
                    <td class="mono"><c:out value="${s.username}"/></td>
                    <td><span class="${s.success ? 'outcome-ok' : 'outcome-bad'}"><c:out value="${s.outcome}"/></span></td>
                    <td class="mono"><c:out value="${s.ipAddress}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <c:if test="${empty signIns}"><div class="empty">No sign-ins yet today.</div></c:if>
    </div>
</section>
</div>
<%@ include file="footer.jspf" %>
