package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.service.EscaladeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/admin/escalades")
public class EscaladeController {

    private final EscaladeService escaladeService;

    public EscaladeController(EscaladeService escaladeService) {
        this.escaladeService = escaladeService;
    }

    @PostMapping("/declencher")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Map<String, Object>> declencher() {
        int n = escaladeService.declencher();
        return ResponseEntity.ok(Map.of("notificationsCreees", n));
    }
}
