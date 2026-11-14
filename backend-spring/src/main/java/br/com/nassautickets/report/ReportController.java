package br.com.nassautickets.report;

import br.com.nassautickets.security.Auth;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @Auth(roles = "ATENDENTE")
    @GetMapping("/summary")
    public Map<String, Object> summary(@RequestParam(defaultValue = "day") String period) {
        return reports.summary(period);
    }

    @Auth(roles = "ATENDENTE")
    @GetMapping("/tickets")
    public Map<String, Object> tickets() {
        return Map.of("tickets", reports.tickets());
    }

    @Auth(roles = "ATENDENTE")
    @GetMapping("/audit")
    public Map<String, Object> audit() {
        return Map.of("audit", reports.audit());
    }

    @Auth(roles = "ATENDENTE")
    @GetMapping("/clinic")
    public Map<String, Object> clinic(@RequestParam(defaultValue = "day") String period) {
        return reports.clinic(period);
    }
}
