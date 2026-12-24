<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="pageTitle" value="New work order"/>
<c:set var="crumb" value="Operations / Work orders / New"/>
<%@ include file="header.jspf" %>
<c:if test="${not empty ruleError}"><div class="alert error" role="alert"><c:out value="${ruleError}"/></div></c:if>
<c:if test="${not empty errors}"><div class="alert error" role="alert">Please fix the fields marked below.</div></c:if>
<form class="card" method="post" action="${ctx}/work-orders/new" novalidate>
    <input type="hidden" name="_csrf" value="${csrf}">
    <div class="card-head"><h2>Work order details</h2><span class="sub">Tools on a job or in transit can't take a work order until they are back at a base.</span></div>
    <div class="card-body form-grid">
        <div class="field">
            <label for="toolId">Tool</label>
            <select id="toolId" name="toolId" class="${not empty errors.toolId ? 'invalid' : ''}">
                <option value="">Choose a tool</option>
                <c:forEach var="t" items="${tools}"><option value="${t.id}" ${(''+=t.id) == input.toolId() ? 'selected' : ''}><c:out value="${t.serialNo} · ${t.toolType} · ${t.baseCode}"/></option></c:forEach>
            </select>
            <c:if test="${not empty errors.toolId}"><span class="field-error"><c:out value="${errors.toolId}"/></span></c:if>
        </div>
        <div class="field">
            <label for="type">Type</label>
            <select id="type" name="type" class="${not empty errors.type ? 'invalid' : ''}">
                <c:forEach var="ty" items="${types}"><option value="${ty}" ${ty.name() == input.type() ? 'selected' : ''}><c:out value="${ty.label}"/></option></c:forEach>
            </select>
            <c:if test="${not empty errors.type}"><span class="field-error"><c:out value="${errors.type}"/></span></c:if>
        </div>
        <div class="field full">
            <label for="title">Title</label>
            <input id="title" name="title" maxlength="120" value="<c:out value='${input.title()}'/>" placeholder="For example: Replace worn seal on lower housing" class="${not empty errors.title ? 'invalid' : ''}">
            <c:if test="${not empty errors.title}"><span class="field-error"><c:out value="${errors.title}"/></span></c:if>
        </div>
        <div class="field full">
            <label for="description">Description</label>
            <textarea id="description" name="description" rows="4" maxlength="1000" class="${not empty errors.description ? 'invalid' : ''}"><c:out value="${input.description()}"/></textarea>
            <span class="hint">What was found and what needs to be done.</span>
            <c:if test="${not empty errors.description}"><span class="field-error"><c:out value="${errors.description}"/></span></c:if>
        </div>
        <div class="field">
            <label for="priority">Priority</label>
            <select id="priority" name="priority" class="${not empty errors.priority ? 'invalid' : ''}">
                <c:forEach var="pr" items="${priorities}"><option value="${pr}" ${pr.name() == input.priority() ? 'selected' : ''}><c:out value="${pr.label}"/></option></c:forEach>
            </select>
            <c:if test="${not empty errors.priority}"><span class="field-error"><c:out value="${errors.priority}"/></span></c:if>
        </div>
        <div class="field">
            <label for="assignee">Assign to</label>
            <select id="assignee" name="assignee" class="${not empty errors.assignee ? 'invalid' : ''}">
                <option value="">Choose a technician</option>
                <c:forEach var="p" items="${technicians}"><option ${p == input.assignee() ? 'selected' : ''}><c:out value="${p}"/></option></c:forEach>
            </select>
            <c:if test="${not empty errors.assignee}"><span class="field-error"><c:out value="${errors.assignee}"/></span></c:if>
        </div>
        <div class="field">
            <label for="dueDate">Due date</label>
            <input id="dueDate" type="date" name="dueDate" min="${minDate}" value="<c:out value='${input.dueDate()}'/>" class="${not empty errors.dueDate ? 'invalid' : ''}">
            <c:if test="${not empty errors.dueDate}"><span class="field-error"><c:out value="${errors.dueDate}"/></span></c:if>
        </div>
    </div>
    <div class="form-actions">
        <a class="btn secondary" href="${ctx}/work-orders">Cancel</a>
        <button class="btn green" type="submit">Open work order</button>
    </div>
</form>
<%@ include file="footer.jspf" %>
