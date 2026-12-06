package cn.edu.bjfu.senzhi.teaching.jsp;

import cn.edu.bjfu.senzhi.teaching.aop.TeachingAudited;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** JSP 动态列表与编辑示例：request、session、application 三种作用域。 */
@Controller
public class TeachingController {
    private static final String TOKEN_ATTR = "teachingFormToken";
    private static final int MAX_TITLE = 80;
    private static final int MAX_CONTENT = 2000;
    private static final int MAX_AUTHOR = 40;

    private final TeachingNoteStore store;

    public TeachingController(TeachingNoteStore store) {
        this.store = store;
    }

    @TeachingAudited("JSP 动态列表")
    @GetMapping("/teaching/jsp")
    public String page(@RequestParam(required = false) String result,
                       Model model, HttpSession session, HttpServletRequest request) {
        renderList(model, session, request);
        model.addAttribute("message", messageFor(result));
        return "teaching/index";
    }

    @TeachingAudited("JSP 新建备注")
    @PostMapping("/teaching/jsp/notes")
    public String create(@RequestParam(defaultValue = "") String title,
                         @RequestParam(defaultValue = "") String content,
                         @RequestParam(defaultValue = "") String author,
                         @RequestParam(defaultValue = "") String formToken,
                         HttpServletRequest request, HttpSession session,
                         HttpServletResponse response, Model model) {
        if (!validToken(session, formToken)) {
            return forbidden(response, model);
        }
        List<String> errors = validate(title, content, author);
        if (!errors.isEmpty()) {
            renderList(model, session, request);
            model.addAttribute("errors", errors);
            model.addAttribute("formTitle", title);
            model.addAttribute("formContent", content);
            model.addAttribute("formAuthor", author);
            return "teaching/index";
        }
        if (store.create(request.getServletContext(), title.trim(), content.trim(), author.trim()).isEmpty()) {
            renderList(model, session, request);
            model.addAttribute("errors", List.of("演示备注最多 " + TeachingNoteStore.MAX_NOTES + " 条，请删除后再创建"));
            model.addAttribute("formTitle", title);
            model.addAttribute("formContent", content);
            model.addAttribute("formAuthor", author);
            return "teaching/index";
        }
        return "redirect:/teaching/jsp?result=created";
    }

    @TeachingAudited("JSP 编辑页面")
    @GetMapping("/teaching/jsp/notes/{id}/edit")
    public String edit(@PathVariable long id, Model model, HttpSession session, HttpServletRequest request) {
        return store.find(request.getServletContext(), id)
                .map(note -> {
                    model.addAttribute("note", note);
                    model.addAttribute("formToken", formToken(session));
                    return "teaching/edit";
                })
                .orElse("redirect:/teaching/jsp?result=missing");
    }

    @TeachingAudited("JSP 更新备注")
    @PostMapping("/teaching/jsp/notes/{id}")
    public String update(@PathVariable long id,
                         @RequestParam(defaultValue = "") String title,
                         @RequestParam(defaultValue = "") String content,
                         @RequestParam(defaultValue = "") String author,
                         @RequestParam(defaultValue = "") String formToken,
                         HttpServletRequest request, HttpSession session,
                         HttpServletResponse response, Model model) {
        if (!validToken(session, formToken)) {
            return forbidden(response, model);
        }
        List<String> errors = validate(title, content, author);
        if (!errors.isEmpty()) {
            model.addAttribute("note", store.find(request.getServletContext(), id).orElse(null));
            model.addAttribute("formToken", formToken(session));
            model.addAttribute("errors", errors);
            model.addAttribute("formTitle", title);
            model.addAttribute("formContent", content);
            model.addAttribute("formAuthor", author);
            return "teaching/edit";
        }
        return store.update(request.getServletContext(), id, title.trim(), content.trim(), author.trim())
                .map(note -> "redirect:/teaching/jsp?result=updated")
                .orElse("redirect:/teaching/jsp?result=missing");
    }

    @TeachingAudited("JSP 删除备注")
    @PostMapping("/teaching/jsp/notes/{id}/delete")
    public String delete(@PathVariable long id, @RequestParam(defaultValue = "") String formToken,
                         HttpSession session, HttpServletRequest request,
                         HttpServletResponse response, Model model) {
        if (!validToken(session, formToken)) {
            return forbidden(response, model);
        }
        boolean removed = store.delete(request.getServletContext(), id);
        return removed ? "redirect:/teaching/jsp?result=deleted" : "redirect:/teaching/jsp?result=missing";
    }

    private void renderList(Model model, HttpSession session, HttpServletRequest request) {
        model.addAttribute("notes", store.list(request.getServletContext()));
        model.addAttribute("formToken", formToken(session));
    }

    private String forbidden(HttpServletResponse response, Model model) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        model.addAttribute("message", "表单令牌无效，请刷新页面后重试");
        return "teaching/error";
    }

    private List<String> validate(String title, String content, String author) {
        List<String> errors = new ArrayList<>();
        if (title == null || title.isBlank() || title.trim().length() > MAX_TITLE) {
            errors.add("标题需为 1 到 " + MAX_TITLE + " 个字符");
        }
        if (content == null || content.isBlank() || content.trim().length() > MAX_CONTENT) {
            errors.add("内容需为 1 到 " + MAX_CONTENT + " 个字符");
        }
        if (author != null && author.trim().length() > MAX_AUTHOR) {
            errors.add("作者不能超过 " + MAX_AUTHOR + " 个字符");
        }
        return errors;
    }

    private String formToken(HttpSession session) {
        Object existing = session.getAttribute(TOKEN_ATTR);
        if (existing instanceof String token && !token.isBlank()) {
            return token;
        }
        String token = UUID.randomUUID().toString();
        session.setAttribute(TOKEN_ATTR, token);
        return token;
    }

    private boolean validToken(HttpSession session, String token) {
        Object expected = session.getAttribute(TOKEN_ATTR);
        return expected instanceof String value && token != null && !token.isBlank()
                && MessageDigest.isEqual(value.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8));
    }

    private String messageFor(String result) {
        if (result == null) {
            return "";
        }
        return switch (result) {
            case "created" -> "演示备注已创建";
            case "updated" -> "演示备注已更新";
            case "deleted" -> "演示备注已删除";
            case "missing" -> "演示备注不存在或已被删除";
            default -> "";
        };
    }
}
