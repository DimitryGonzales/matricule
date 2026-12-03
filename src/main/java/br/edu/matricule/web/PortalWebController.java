package br.edu.matricule.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class PortalWebController {

    @GetMapping({"/", "/login", "/cadastro", "/aluno", "/professor", "/secretaria"})
    public String portal() {
        return "forward:/index.html";
    }

    @GetMapping("/health")
    @ResponseBody
    public String saude() {
        return "ok";
    }
}
