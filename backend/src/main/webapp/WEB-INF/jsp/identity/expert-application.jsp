<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="zh-CN">
<head>
    <meta charset="UTF-8">
    <title>专家认证申请</title>
</head>
<body>
    <h1>专家认证申请</h1>
    <p><a href="${pageContext.request.contextPath}/account/profile">返回个人信息</a></p>
    <p role="alert"><c:out value="${error}" /></p>

    <%-- 申请状态来自数据库，不从 URL 或前端角色参数决定。 --%>
    <c:choose>
        <c:when test="${empty application}"><p>尚未申请专家认证。</p></c:when>
        <c:otherwise>
            <p>申请批次：<c:out value="${application.applicationNo}" /></p>
            <p>专业方向：<c:out value="${application.direction}" /></p>
            <p>状态：
                <c:choose>
                    <c:when test="${application.status == 'PENDING'}">待审核</c:when>
                    <c:when test="${application.status == 'APPROVED'}">审核通过</c:when>
                    <c:when test="${application.status == 'RETURNED'}">退回修改</c:when>
                    <c:when test="${application.status == 'REJECTED'}">审核拒绝</c:when>
                    <c:otherwise>状态暂不可用</c:otherwise>
                </c:choose>
            </p>
            <p>审核意见：<c:out value="${application.reviewNote}" default="暂无" /></p>
        </c:otherwise>
    </c:choose>

    <%-- 待审核时不能重复提交；审核通过不代表此页面自行授予权限。 --%>
    <c:if test="${empty application or application.status == 'RETURNED' or application.status == 'REJECTED'}">
        <form action="${pageContext.request.contextPath}/account/expert-application" method="post">
            <p><label>专业方向：<input name="direction" required maxlength="160"
                    value="<c:out value='${form.direction}' />"></label></p>
            <p><label>个人简介：<textarea name="biography" maxlength="2000" rows="6" cols="50"><c:out value="${form.biography}" /></textarea></label></p>
            <button type="submit">提交认证申请</button>
        </form>
    </c:if>
</body>
</html>
