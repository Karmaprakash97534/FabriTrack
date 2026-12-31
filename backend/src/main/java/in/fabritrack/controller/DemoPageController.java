package in.fabritrack.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Serves the React single-page application for the interactive demo route. */
@Controller
public class DemoPageController {
    @GetMapping({"/demo", "/catalogue"})
    public String spaRoute() {
        return "forward:/index.html";
    }
}
