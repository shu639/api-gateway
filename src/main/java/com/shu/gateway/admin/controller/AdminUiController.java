package com.shu.gateway.admin.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminUiController {

    @GetMapping({"/admin", "/admin/"})
    public String adminUi() {
        return "forward:/admin/index.html";
    }

    @GetMapping("/")
    public String root() {
        return "redirect:/admin/";
    }
}
