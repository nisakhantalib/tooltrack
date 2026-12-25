<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="${w.reference}"/>
<c:set var="crumb" value="Operations / Work orders / ${w.reference}"/>
<%@ include file="header.jspf" %>
<div class="grid-side">
    <div class="stack">
        <section class="card">
            <div class="hero-head">
                <div class="title">
                    <span class="big-icon"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><rect x="8" y="2" width="8" height="4" rx="1"/><path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2"/><path d="m9 14 2 2 4-4"/></svg></span>
                    <div><h2><c:out value="${w.title}"/></h2>
                        <div class="muted"><c:out value="${w.reference} · ${w.type.label}"/></div></div>
                </div>
                <div class="chips">
                    <span class="tag s-${w.status}"><c:out value="${w.status.label}"/></span>
                    <span class="tag plain p-${w.priority}"><c:out value="${w.priority.label}"/> priority</span>
                    <c:if test="${w.overdue}"><span class="tag plain cert-expired">Overdue</span></c:if>
                </div>
            </div>
            <c:choose>
                <c:when test="${w.status == 'CANCELLED'}"><div class="steps"><div class="done">Open</div><div class="current">Cancelled</div></div></c:when>
                <c:otherwise>
                    <div class="steps">
                        <div class="${w.status == 'OPEN' ? 'current' : 'done'}">Open</div>
                        <div class="${w.status == 'IN_PROGRESS' ? 'current' : (w.status == 'DONE' ? 'done' : '')}">In progress</div>
                        <div class="${w.status == 'DONE' ? 'done' : ''}">Done</div>
                    </div>
                </c:otherwise>
            </c:choose>
            <dl class="facts">
                <div><dt>Tool</dt><dd><a class="mono" href="${ctx}/tools/view?id=${w.toolId}"><c:out value="${w.toolSerial}"/></a></dd></div>
                <div><dt>Base</dt><dd><c:out value="${w.baseName}"/></dd></div>
                <div><dt>Assignee</dt><dd><c:out value="${empty w.assignee ? 'Unassigned' : w.assignee}"/></dd></div>
                <div><dt>Due</dt><dd><c:out value="${w.dueText}"/></dd></div>
            </dl>
        </section>
        <section class="card">
            <div class="card-head"><h2>Description</h2></div>
            <div class="card-body">
                <p><c:out value="${empty w.description ? 'No description.' : w.description}"/></p>
                <dl class="kv">
                    <dt>Tool type</dt><dd><c:out value="${w.toolType}"/></dd>
                    <dt>Opened</dt><dd><c:out value="${w.createdText}"/></dd>
                    <dt>Completed</dt><dd><c:out value="${empty w.completedText ? '-' : w.completedText}"/></dd>
                </dl>
            </div>
        </section>
    </div>
    <section class="card">
        <div class="card-head"><h2>Next step</h2></div>
        <c:choose>
            <c:when test="${w.status.closed}">
                <div class="action"><h3>Closed</h3><p>This work order is <c:out value="${w.status.label}"/> and can't be changed.</p></div>
            </c:when>
            <c:otherwise>
                <div class="action">
                    <c:if test="${w.type == 'CERTIFICATION'}"><p class="alert info">Marking a certification as done renews the tool's certificate for 12 months.</p></c:if>
                    <p>When the last open work order on <c:out value="${w.toolSerial}"/> is closed, the tool goes back to available.</p>
                    <c:if test="${not me.canChange()}"><p class="muted">Viewer accounts can't change work orders.</p></c:if>
                    <c:if test="${me.canChange()}">
                    <c:forEach var="next" items="${w.status.nextAllowed()}">
                        <c:set var="why" value="${supervisorOnly[next.name()]}"/>
                        <c:choose>
                            <c:when test="${not empty why and not me.supervisor}">
                                <div class="blocked"><c:out value="${next.action}"/>: <c:out value="${why}"/>.</div>
                            </c:when>
                            <c:otherwise>
                                <form method="post" action="${ctx}/work-orders/status">
                                    <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${w.id}">
                                    <input type="hidden" name="status" value="${next}">
                                    <button class="btn ${next == 'CANCELLED' ? 'danger' : (next == 'DONE' ? 'green' : '')}" type="submit"><c:out value="${next.action}"/><c:if test="${not empty why}"> (supervisor sign-off)</c:if></button>
                                </form>
                            </c:otherwise>
                        </c:choose>
                    </c:forEach>
                    </c:if>
                </div>
            </c:otherwise>
        </c:choose>
    </section>
</div>
<%@ include file="footer.jspf" %>
