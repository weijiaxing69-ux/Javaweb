package cn.edu.bjfu.senzhi.teaching.jsp;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
@Controller
public class TeachingController {
    @GetMapping("/teaching/jsp")
    public String page(Model model) {
        model.addAttribute("message", "JSP_OK");
        return "teaching/index";
    }
}
