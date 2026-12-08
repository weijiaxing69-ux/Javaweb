package cn.edu.bjfu.senzhi.teaching.servlet;
import java.io.IOException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
/**
 * 原生 Servlet 课程示例，访问路径 /teaching/servlet/echo。
 *
 * <p>这个类不经过 Spring MVC，直接继承 HttpServlet，由 @WebServlet 注册。
 * 用于演示 GET/POST、请求参数、Session、Cookie 和重定向，
 * 注意它不是业务登录接口。</p>
 */
@WebServlet("/teaching/servlet/echo")
public class EchoServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        // GET 只返回一个探活字符串，方便浏览器直接验证 Servlet 是否注册成功。
        resp.setContentType("text/plain;charset=UTF-8");
        resp.getWriter().write("SERVLET_OK");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        // POST 表单默认使用 ISO-8859-1，必须先声明 UTF-8 再读参数，否则中文乱码。
        req.setCharacterEncoding("UTF-8");
        String note = req.getParameter("note");
        if (note == null || note.isBlank() || note.length() > 200) {
            resp.sendError(400, "请输入 1 到 200 个字符");
            return;
        }
        // session 作用域：同一个浏览器会话内共享；application 作用域则由整个应用共享。
        req.getSession().setAttribute("teachingNote", note);
        // Cookie 存在浏览器端，这里演示 HttpOnly、Path 和过期时间三个属性。
        Cookie preference = new Cookie("teachingView", "list");
        preference.setHttpOnly(true);
        preference.setPath(req.getContextPath() + "/teaching");
        preference.setMaxAge(3600);
        resp.addCookie(preference);
        // 重定向让浏览器重新发起 GET，避免刷新页面时重复提交表单。
        resp.sendRedirect(req.getContextPath() + "/teaching/jsp");
    }
}
