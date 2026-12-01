package cn.edu.bjfu.senzhi.teaching.servlet;
import java.io.IOException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
/** Running form/Session/Cookie demo, not the business login endpoint. */
@WebServlet("/teaching/servlet/echo")
public class EchoServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("text/plain;charset=UTF-8");
        resp.getWriter().write("SERVLET_OK");
    }
    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.setCharacterEncoding("UTF-8");
        String note = req.getParameter("note");
        if (note == null || note.isBlank() || note.length() > 200) {
            resp.sendError(400, "请输入 1 到 200 个字符");
            return;
        }
        req.getSession().setAttribute("teachingNote", note);
        Cookie preference = new Cookie("teachingView", "list");
        preference.setHttpOnly(true);
        preference.setPath(req.getContextPath() + "/teaching");
        preference.setMaxAge(3600);
        resp.addCookie(preference);
        resp.sendRedirect(req.getContextPath() + "/teaching/jsp");
    }
}
