package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.NotificationDto;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    @PostMapping
    public ResponseEntity<NotificationDto> creerNotification(@Valid @RequestBody NotificationDto dto) {
        // À implémenter
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @GetMapping("/destinataire/{destinataireId}")
    public ResponseEntity<List<NotificationDto>> listerParDestinataire(@PathVariable String destinataireId) {
        // À implémenter
        return ResponseEntity.ok(null);
    }

    @GetMapping("/{id}")
    public ResponseEntity<NotificationDto> getNotification(@PathVariable UUID id) {
        // À implémenter
        return ResponseEntity.ok(null);
    }

    @PutMapping("/{id}/lue")
    public ResponseEntity<NotificationDto> marquerCommeLue(@PathVariable UUID id) {
        // À implémenter
        return ResponseEntity.ok(null);
    }
}