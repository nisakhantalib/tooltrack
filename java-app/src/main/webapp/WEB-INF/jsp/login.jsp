<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Sign in · ToolTrack</title>
    <link rel="stylesheet" href="${ctx}/css/app.css">
</head>
<body>
<div class="login-page">
<div class="login-wrap">
    <section class="card">
        <div class="login-brand">
            <span class="brand-mark"><svg class="icon" viewBox="0 0 24 24" aria-hidden="true"><path d="M14.7 6.3a1 1 0 0 0 0 1.4l1.6 1.6a1 1 0 0 0 1.4 0l3.77-3.77a6 6 0 0 1-7.94 7.94l-6.91 6.91a2.12 2.12 0 0 1-3-3l6.91-6.91a6 6 0 0 1 7.94-7.94l-3.76 3.76z"/></svg></span>
            <span><b>ToolTrack</b><small>Oilfield tool readiness</small></span>
        </div>
        <h1>Sign in</h1>
        <p class="muted">Your role decides what you can change. Every change is recorded with your name.</p>
        <c:if test="${param.signedOut != null}"><div class="alert ok" role="status">You're signed out.</div></c:if>
        <c:if test="${not empty error}"><div class="alert error" role="alert"><c:out value="${error}"/></div></c:if>
        <form method="post" action="${ctx}/login">
            <input type="hidden" name="_csrf" value="${csrf}">
            <input type="hidden" name="next" value="<c:out value='${next}'/>">
            <div class="field"><label for="username">Username</label>
                <input id="username" name="username" autocomplete="username" required maxlength="30" value="<c:out value='${username}'/>"></div>
            <div class="field"><label for="password">Password</label>
                <input id="password" name="password" type="password" autocomplete="current-password" required></div>
            <button class="btn" type="submit" id="sign-in">Sign in</button>
        </form>
    </section>
    <section class="card">
        <h1>Demo accounts</h1>
        <p class="muted">This is a portfolio demo with fictional data. <b>Click a username</b> to fill in the form, then press Sign in. Every password is <code>demo1234</code>, and the data resets every day.</p>
        <table class="demo-accounts">
            <thead><tr><th>Username</th><th>Role</th><th>Try this</th></tr></thead>
            <tbody>
            <tr><td><button type="button" class="demo-user" data-demo-user="farah" title="Fill in the form as farah">farah</button></td><td>Base supervisor</td><td>Approve transfer TRF-00007 (requested by Jonathan)</td></tr>
            <tr><td><button type="button" class="demo-user" data-demo-user="jonathan" title="Fill in the form as jonathan">jonathan</button></td><td>Base supervisor</td><td>Try to approve his own request: refused</td></tr>
            <tr><td><button type="button" class="demo-user" data-demo-user="aiman" title="Fill in the form as aiman">aiman</button></td><td>Technician</td><td>Send a tool to a rig, start a work order</td></tr>
            <tr><td><button type="button" class="demo-user" data-demo-user="viewer" title="Fill in the form as viewer">viewer</button></td><td>Viewer</td><td>Read-only: every button to change data is hidden</td></tr>
            </tbody>
        </table>
        <ul class="role-list">
            <c:forEach var="r" items="${roles}"><li><b><c:out value="${r.label}"/>:</b> <c:out value="${r.description}"/></li></c:forEach>
        </ul>
    </section>
</div>
</div>
<script src="${ctx}/js/login.js"></script>
</body>
</html>
