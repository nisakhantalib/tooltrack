<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="${x.reference}"/>
<c:set var="crumb" value="Operations / Transfers / ${x.reference}"/>
<%@ include file="header.jspf" %>
<div class="grid-side">
    <div class="stack">
        <section class="card">
            <div class="hero-head">
                <div class="title">
                    <span class="big-icon"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M10 17h4V5H2v12h3"/><path d="M20 17h2v-3.34a4 4 0 0 0-1.17-2.83L19 9h-5v8h1"/><circle cx="7.5" cy="17.5" r="2.5"/><circle cx="17.5" cy="17.5" r="2.5"/></svg></span>
                    <div><h2 class="mono"><c:out value="${x.reference}"/></h2>
                        <div class="muted"><a class="mono" href="${ctx}/tools/view?id=${x.toolId}"><c:out value="${x.toolSerial}"/></a> · <c:out value="${x.toolType}"/></div></div>
                </div>
                <div class="chips">
                    <span class="tag s-${x.status}"><c:out value="${x.status.label}"/></span>
                    <c:if test="${x.late}"><span class="tag plain cert-expired">Past ETA</span></c:if>
                </div>
            </div>
            <c:choose>
                <c:when test="${x.status == 'CANCELLED'}"><div class="steps"><div class="done">Requested</div><div class="current">Cancelled</div></div></c:when>
                <c:otherwise>
                    <div class="steps">
                        <div class="${x.status == 'REQUESTED' ? 'current' : 'done'}">Requested</div>
                        <div class="${x.status == 'APPROVED' ? 'current' : (x.status == 'REQUESTED' ? '' : 'done')}">Approved</div>
                        <div class="${x.status == 'SHIPPED' ? 'current' : (x.status == 'RECEIVED' ? 'done' : '')}">Shipped</div>
                        <div class="${x.status == 'RECEIVED' ? 'done' : ''}">Received</div>
                    </div>
                </c:otherwise>
            </c:choose>
            <div class="route">
                <div class="end"><small>From</small><b><c:out value="${x.fromBaseName}"/></b></div>
                <span class="arrow"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M5 12h14M13 5l7 7-7 7"/></svg></span>
                <div class="end"><small>To</small><b><c:out value="${x.toBaseName}"/></b></div>
            </div>
        </section>
        <section class="card">
            <div class="card-head"><h2>Details</h2></div>
            <div class="card-body">
                <dl class="kv">
                    <dt>Requested</dt><dd><c:out value="${x.requestedText}"/> by <c:out value="${x.requestedBy}"/></dd>
                    <dt>Approved</dt><dd><c:choose><c:when test="${not empty x.approvedBy}"><c:out value="${x.approvedText}"/> by <c:out value="${x.approvedBy}"/></c:when><c:otherwise>Not yet</c:otherwise></c:choose></dd>
                    <dt>Expected arrival</dt><dd><c:out value="${x.etaText}"/></dd>
                    <dt>Shipped</dt><dd><c:out value="${empty x.shippedText ? '-' : x.shippedText}"/></dd>
                    <dt>Received</dt><dd><c:out value="${empty x.receivedText ? '-' : x.receivedText}"/></dd>
                    <dt>Note</dt><dd><c:out value="${empty x.note ? '-' : x.note}"/></dd>
                </dl>
            </div>
        </section>
    </div>
    <section class="card">
        <div class="card-head"><h2>Actions</h2></div>
        <div class="action">
            <h3>Transfer note</h3>
            <p>Printable PDF with the route, tool details and sign-off boxes for the sender and receiver.</p>
            <a class="btn secondary" href="${ctx}/transfers/note.pdf?id=${x.id}"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4M7 10l5 5 5-5M12 15V3"/></svg>Open transfer note (PDF)</a>
        </div>
        <c:if test="${x.status.open and not me.canChange()}">
            <div class="action"><h3>Read-only</h3><p>Viewer accounts can't move transfers.</p></div>
        </c:if>
        <c:if test="${x.status == 'REQUESTED' and me.canChange()}">
            <div class="action">
                <h3>Supervisor approval</h3>
                <c:choose>
                    <c:when test="${not me.supervisor}">
                        <p>Waiting for a base supervisor to approve it. It can ship once approved.</p>
                    </c:when>
                    <c:when test="${me.fullName == x.requestedBy}">
                        <div class="blocked">You requested this transfer, so another supervisor has to approve it (separation of duties).</div>
                    </c:when>
                    <c:otherwise>
                        <p>Check the route and the tool's certificate (valid until <c:out value="${x.toolCertDueText}"/>), then approve. Your name is recorded.</p>
                        <form method="post" action="${ctx}/transfers/approve">
                            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${x.id}">
                            <button class="btn green" type="submit">Approve transfer</button>
                        </form>
                    </c:otherwise>
                </c:choose>
            </div>
        </c:if>
        <c:if test="${(x.status == 'APPROVED' or x.status == 'SHIPPED') and me.canChange()}">
            <div class="action">
                <h3><c:out value="${x.status == 'APPROVED' ? 'Ship the tool' : 'Confirm arrival'}"/></h3>
                <p><c:out value="${x.status == 'APPROVED' ? 'The tool is marked in transit and leaves the sending base.' : 'The tool joins the receiving base and becomes available there.'}"/></p>
                <form method="post" action="${ctx}/transfers/${x.status == 'APPROVED' ? 'ship' : 'receive'}">
                    <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${x.id}">
                    <button class="btn" type="submit"><c:out value="${x.status == 'APPROVED' ? 'Mark as shipped' : 'Mark as received'}"/></button>
                </form>
            </div>
        </c:if>
        <c:if test="${x.status.pending and me.supervisor}">
            <div class="action">
                <h3>Cancel transfer</h3>
                <p>The tool stays at <c:out value="${x.fromBaseName}"/>. Once shipped, a transfer can only be received.</p>
                <form method="post" action="${ctx}/transfers/cancel">
                    <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${x.id}">
                    <button class="btn danger" type="submit">Cancel transfer</button>
                </form>
            </div>
        </c:if>
    </section>
</div>
<%@ include file="footer.jspf" %>
