<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="${t.serialNo}"/>
<c:set var="crumb" value="Operations / Tools / ${t.serialNo}"/>
<%@ include file="header.jspf" %>
<section class="card">
    <div class="hero-head">
        <div class="title">
            <span class="big-icon"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/></svg></span>
            <div>
                <h2 class="mono"><c:out value="${t.serialNo}"/></h2>
                <div class="muted"><c:out value="${t.toolType} · ${t.category}"/></div>
            </div>
        </div>
        <div class="chips">
            <span class="tag s-${t.status}"><c:out value="${t.status.label}"/></span>
            <c:if test="${t.ready}"><span class="tag s-AVAILABLE">Ready to deploy</span></c:if>
            <c:if test="${t.certExpired}"><span class="tag plain cert-expired">Certificate expired</span></c:if>
            <c:if test="${t.certExpiringSoon}"><span class="tag plain cert-soon">Certificate due in <c:out value="${t.certDaysLeft}"/> days</span></c:if>
        </div>
    </div>
    <dl class="facts">
        <div><dt>Base</dt><dd><c:out value="${t.baseName}"/></dd></div>
        <div><dt>Location</dt><dd><c:out value="${empty t.location ? 'At base' : t.location}"/></dd></div>
        <div><dt>Certificate valid until</dt><dd><c:out value="${t.certDueText}"/></dd></div>
        <div><dt>Last service</dt><dd><c:out value="${empty t.lastServiceText ? '-' : t.lastServiceText}"/></dd></div>
    </dl>
</section>

<div class="grid-side">
    <div class="stack">
        <section class="card">
            <div class="card-head"><h2>Work orders</h2><a class="btn secondary small" href="${ctx}/work-orders/new?toolId=${t.id}">Raise work order</a></div>
            <div class="table-wrap">
                <table class="grid">
                    <thead><tr><th>Work order</th><th>Type</th><th>Status</th><th>Due</th><th>Done</th></tr></thead>
                    <tbody>
                    <c:forEach var="w" items="${workOrders}">
                        <tr class="${w.overdue ? 'flag' : ''}">
                            <td><a class="strong" href="${ctx}/work-orders/view?id=${w.id}"><c:out value="${w.reference}"/></a><span class="sub"><c:out value="${w.title}"/></span></td>
                            <td><c:out value="${w.type.label}"/></td>
                            <td><span class="tag s-${w.status}"><c:out value="${w.status.label}"/></span></td>
                            <td><c:out value="${w.dueText}"/><c:if test="${w.overdue}"><br><span class="late">Overdue</span></c:if></td>
                            <td class="muted"><c:out value="${w.completedText}"/></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
                <c:if test="${empty workOrders}"><div class="empty">No work orders yet.</div></c:if>
            </div>
        </section>
        <section class="card">
            <div class="card-head"><h2>Transfers</h2></div>
            <div class="table-wrap">
                <table class="grid">
                    <thead><tr><th>Reference</th><th>Route</th><th>Status</th><th>ETA</th></tr></thead>
                    <tbody>
                    <c:forEach var="x" items="${transfers}">
                        <tr>
                            <td><a class="strong mono" href="${ctx}/transfers/view?id=${x.id}"><c:out value="${x.reference}"/></a></td>
                            <td><c:out value="${x.fromBaseName}"/> → <c:out value="${x.toBaseName}"/></td>
                            <td><span class="tag s-${x.status}"><c:out value="${x.status.label}"/></span></td>
                            <td><c:out value="${x.etaText}"/><c:if test="${x.late}"><br><span class="late">Late</span></c:if></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
                <c:if test="${empty transfers}"><div class="empty">No transfers yet.</div></c:if>
            </div>
        </section>
        <section class="card">
            <div class="card-head"><h2>History</h2><span class="sub">every change is recorded with who did it</span></div>
            <ul class="timeline">
                <c:forEach var="e" items="${history}">
                    <li class="t-${e.eventType}"><div class="desc"><c:out value="${e.description}"/></div><div class="meta"><c:out value="${e.when} · ${e.actor}"/></div></li>
                </c:forEach>
            </ul>
            <c:if test="${empty history}"><div class="empty">No history yet.</div></c:if>
        </section>
    </div>

    <section class="card">
        <div class="card-head"><h2>Actions</h2></div>
        <c:choose>
            <c:when test="${t.status == 'AVAILABLE'}">
                <div class="action">
                    <h3>Send to a rig</h3>
                    <c:choose>
                        <c:when test="${t.certExpired}"><div class="blocked">Certificate expired on <c:out value="${t.certDueText}"/>. Raise a certification work order first.</div>
                            <p></p><a class="btn small" href="${ctx}/work-orders/new?toolId=${t.id}&amp;type=CERTIFICATION">Raise certification work order</a></c:when>
                        <c:when test="${t.pendingTransfer}"><div class="blocked">A transfer is waiting to ship. Ship or cancel it first.</div></c:when>
                        <c:when test="${t.openWorkOrders > 0}"><div class="blocked">Close the open work orders first.</div></c:when>
                        <c:otherwise>
                            <p>The tool leaves the base and is marked on job.</p>
                            <form method="post" action="${ctx}/tools/dispatch">
                                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${t.id}">
                                <div class="row">
                                    <div class="field"><label for="rig">Rig or platform</label>
                                        <select id="rig" name="rig"><c:forEach var="r" items="${rigs}"><option><c:out value="${r}"/></option></c:forEach></select></div>
                                    <div class="field"><label for="actor1">Done by</label>
                                        <select id="actor1" name="actor"><c:forEach var="p" items="${coordinators}"><option><c:out value="${p}"/></option></c:forEach></select></div>
                                </div>
                                <button class="btn" type="submit">Send to rig</button>
                            </form>
                        </c:otherwise>
                    </c:choose>
                </div>
                <c:if test="${not t.pendingTransfer}">
                <div class="action">
                    <h3>Transfer to another base</h3>
                    <p>Creates a transfer request with a printable transfer note.</p>
                    <form method="post" action="${ctx}/transfers/new">
                        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="toolId" value="${t.id}">
                        <div class="row">
                            <div class="field"><label for="toBaseId">To base</label>
                                <select id="toBaseId" name="toBaseId"><c:forEach var="b" items="${bases}"><c:if test="${b.id != t.baseId}"><option value="${b.id}"><c:out value="${b.name}"/></option></c:if></c:forEach></select></div>
                            <div class="field"><label for="eta">Expected arrival</label><input id="eta" type="date" name="eta" min="${minDate}" value="${minDate.plusDays(5)}"></div>
                        </div>
                        <div class="field"><label for="requestedBy">Requested by</label>
                            <select id="requestedBy" name="requestedBy"><c:forEach var="p" items="${coordinators}"><option><c:out value="${p}"/></option></c:forEach></select></div>
                        <div class="field"><label for="note">Note (optional)</label><input id="note" name="note" maxlength="255" placeholder="For example: for the Kenari-A campaign"></div>
                        <button class="btn secondary" type="submit">Request transfer</button>
                    </form>
                </div>
                </c:if>
            </c:when>
            <c:when test="${t.status == 'ON_JOB'}">
                <div class="action">
                    <h3>Return from <c:out value="${t.location}"/></h3>
                    <p>The tool comes back into maintenance and a post-job inspection is opened automatically, due in 3 days.</p>
                    <form method="post" action="${ctx}/tools/return">
                        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${t.id}">
                        <div class="field"><label for="actor2">Done by</label>
                            <select id="actor2" name="actor"><c:forEach var="p" items="${coordinators}"><option><c:out value="${p}"/></option></c:forEach></select></div>
                        <button class="btn" type="submit">Return to base</button>
                    </form>
                </div>
            </c:when>
            <c:when test="${t.status == 'IN_MAINTENANCE'}">
                <div class="action"><h3>In maintenance</h3><p>The tool goes back into service automatically when its last open work order is closed.</p>
                    <a class="btn secondary small" href="${ctx}/work-orders/new?toolId=${t.id}">Raise another work order</a></div>
            </c:when>
            <c:otherwise>
                <div class="action"><h3>In transit</h3><p><c:out value="${t.location}"/>. Mark it received from the transfer page when it arrives.</p></div>
            </c:otherwise>
        </c:choose>
    </section>
</div>
<%@ include file="footer.jspf" %>
