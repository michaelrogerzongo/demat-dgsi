package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.NotificationAdminDto;
import bf.gov.dgsi.demat.notification.Notification;
import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import bf.gov.dgsi.demat.service.NotificationEnvoiService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/notifications")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class NotificationAdminController {

    private final NotificationRepository repository;

    private final NotificationEnvoiService notificationEnvoiService;

    public NotificationAdminController(NotificationRepository repository,
                                        NotificationEnvoiService notificationEnvoiService) {
        this.repository = repository;
        this.notificationEnvoiService = notificationEnvoiService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationAdminDto>> lister(
            @RequestParam(required = false) String statut,
            @RequestParam(required = false) String type) {
        List<Notification> list;
        if (statut != null && !statut.isBlank()) {
            list = repository.findByStatut(statut);
        } else if (type != null && !type.isBlank()) {
            list = repository.findByTypeNotificationAndCanal(type, "EMAIL");
        } else {
            list = repository.findAll();
        }
        return ResponseEntity.ok(list.stream().map(NotificationAdminController::toDto).toList());
    }

    @PostMapping("/envoyer")
    public ResponseEntity<Map<String, Object>> envoyer() {
        int n = notificationEnvoiService.envoiEnAttente();
        return ResponseEntity.ok(Map.of("notificationsEnvoyees", n));
    }

    private static NotificationAdminDto toDto(Notification n) {
        NotificationAdminDto d = new NotificationAdminDto();
        d.setId(n.getId());
        d.setDestinataireId(n.getDestinataireId());
        d.setDestinataireEmail(n.getDestinataireEmail());
        d.setTypeNotification(n.getTypeNotification());
        d.setCanal(n.getCanal());
        d.setSujet(n.getSujet());
        d.setCorps(n.getCorps());
        d.setMetadonneesJson(n.getMetadonneesJson());
        d.setPriorite(n.getPriorite());
        d.setStatut(n.getStatut());
        d.setTentatives(n.getTentatives());
        d.setMaxTentatives(n.getMaxTentatives());
        d.setDernierEssai(n.getDernierEssai());
        d.setDateEnvoi(n.getDateEnvoi());
        d.setErreurMessage(n.getErreurMessage());
        d.setDateCreation(n.getDateCreation());
        return d;
    }
}
